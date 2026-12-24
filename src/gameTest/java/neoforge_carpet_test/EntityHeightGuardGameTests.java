package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class EntityHeightGuardGameTests {
    @GameTest(template = "hopper_counter", batch = "entity_height_guard")
    public static void heightBoundaries(GameTestHelper test) {
        var level = test.getLevel();
        var setting = CarpetSettings.entityHeightGuard;
        boolean old = setting.value();
        var pos = test.absolutePos(new BlockPos(2, 2, 2)).getCenter();
        var marker = EntityType.MARKER.create(level);
        test.assertTrue(!setting.defaultValue, "Height guard must be opt-in");
        try {
            setting.applyForSession(false);
            marker.setPos(pos.x, 10_000_001, pos.z);
            level.tickNonPassenger(marker);
            test.assertTrue(marker.getY() == 10_000_001, "Disabled guard moved an entity");
            setting.setFromString("true", false);
            for (double y : new double[]{10_000_000, -2_000}) {
                marker.setPos(pos.x, y, pos.z);
                level.tickNonPassenger(marker);
                test.assertTrue(marker.getY() == y && !marker.isRemoved(), "Changed boundary at " + y);
            }
            marker.setPos(pos.x, 10_000_000.01, pos.z);
            level.tickNonPassenger(marker);
            test.assertTrue(marker.getX() == pos.x && marker.getY() == 9_990_000 && marker.getZ() == pos.z,
                    "Wrong teleport destination");
            marker.setPos(pos.x, -2_000.01, pos.z);
            level.tickNonPassenger(marker);
            test.assertTrue(marker.isRemoved(), "Void entity was not discarded");
            var rider = EntityType.PIG.create(level);
            var vehicle = EntityType.BOAT.create(level);
            vehicle.setPos(pos);
            rider.setNoAi(true);
            rider.setNoGravity(true);
            test.assertTrue(rider.startRiding(vehicle, true), "Could not mount test passenger");
            rider.setPos(pos.x, 10_000_001, pos.z);
            rider.rideTick();
            test.assertTrue(!rider.isPassenger() && rider.getY() == 9_990_000 && vehicle.getY() == pos.y,
                    "Passenger snapped back to vehicle or moved an in-bounds vehicle");
        } finally {
            setting.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "entity_height_death")
    public static void voidAttribution(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var setting = CarpetSettings.entityHeightGuard;
        boolean old = setting.value();
        var pos = test.absolutePos(new BlockPos(2, 2, 2)).getCenter();
        var pig = EntityType.PIG.create(level);
        var death = new AtomicReference<DamageSource>();
        Consumer<LivingDeathEvent> recorder = event -> {
            if (event.getEntity() == pig) death.set(event.getSource());
        };
        var report = new StringBuilder();
        var console = server.createCommandSourceStack().withLevel(level).withSource(new CommandSource() {
            public boolean acceptsSuccess() { return true; }
            public boolean acceptsFailure() { return true; }
            public boolean shouldInformAdmins() { return false; }
            public void sendSystemMessage(Component msg) { report.append(msg.getString()); }
        });
        NeoForge.EVENT_BUS.addListener(recorder);
        try {
            setting.applyForSession(true);
            server.getCommands().performPrefixedCommand(console, "lifetime tracking restart");
            pig.setPos(pos);
            test.assertTrue(level.addFreshEntity(pig), "Could not spawn tracked pig");
            pig.setPos(pos.x, -2_001, pos.z);
            level.tickNonPassenger(pig);
            var damage = death.get();
            test.assertTrue(pig.isDeadOrDying() && damage != null && damage.is(DamageTypes.FELL_OUT_OF_WORLD)
                    && "outOfWorld".equals(damage.getMsgId()) && damage.getEntity() == null
                    && damage.getDirectEntity() == null, "Wrong environmental damage source");
            pig.remove(Entity.RemovalReason.KILLED);
            report.setLength(0);
            server.getCommands().performPrefixedCommand(console, "lifetime minecraft:pig removal");
            test.assertTrue(report.toString().contains("outOfWorld"), "Wrong lifetime report: " + report);
        } finally {
            NeoForge.EVENT_BUS.unregister(recorder);
            pig.discard();
            server.getCommands().performPrefixedCommand(console, "lifetime tracking stop");
            setting.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "entity_height_retry")
    public static void retriesOnlyWhileAliveInVoid(GameTestHelper test) {
        var world = test.getLevel();
        var setting = CarpetSettings.entityHeightGuard;
        class Probe extends Pig {
            int attempts;
            Probe() {
                super(EntityType.PIG, world);
                setPos(test.absolutePos(BlockPos.ZERO).getCenter().add(0, -3_000, 0));
            }
            @Override public void tick() {}
            @Override public boolean hurt(DamageSource source, float amount) {
                test.assertTrue(source.is(DamageTypes.FELL_OUT_OF_WORLD) && source.getEntity() == null,
                        "Retry changed void attribution");
                return ++attempts >= 2 && super.hurt(source, amount);
            }
        }
        Probe stuck = new Probe(), rescued = new Probe();
        boolean old = setting.value();
        long start = world.getGameTime();
        try {
            setting.applyForSession(true);
            world.tickNonPassenger(stuck);
            world.tickNonPassenger(rescued);
            test.assertTrue(stuck.attempts == 1 && rescued.attempts == 1, "First void hit must be immediate");
            rescued.setPos(rescued.getX(), 100, rescued.getZ());
        } finally {
            setting.applyForSession(old);
        }
        test.onEachTick(() -> {
            long elapsed = world.getGameTime() - start;
            try {
                setting.applyForSession(true);
                world.tickNonPassenger(stuck);
                world.tickNonPassenger(rescued);
                test.assertTrue(stuck.attempts == (elapsed < 20 ? 1 : 2), "Wrong kill cadence at " + elapsed);
                test.assertTrue(rescued.attempts == 1, "Killed a rescued entity");
            } finally {
                setting.applyForSession(old);
            }
            if (elapsed >= 42) test.succeed();
        });
    }
}
