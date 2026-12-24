package neoforge_carpet_test;

import neoforge_carpet.rules.ProjectileSources;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@EventBusSubscriber(modid = "neoforge_carpet_test", bus = EventBusSubscriber.Bus.MOD)
@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class ProjectileLifetimeGameTests {
    private static final String AGE = "neoforge_carpet:projectile_flight_ticks";

    private static final TicketController CONTROLLER = new TicketController(
            ResourceLocation.fromNamespaceAndPath("neoforge_carpet_test", "shot"));

    @SubscribeEvent
    public static void tickets(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    private static <T extends Entity> T round(GameTestHelper test, EntityType<T> type) {
        T entity = type.create(test.getLevel());
        test.assertTrue(entity != null, "Could not create " + type);
        entity.setPos(test.absolutePos(new BlockPos(2, 16, 2)).getCenter());
        entity.setDeltaMovement(0, 0.1, 0);
        return entity;
    }

    private static void tick(Entity entity) {
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(entity));
    }

    @GameTest(template = "hopper_counter", batch = "projectile_lifetime")
    public static void flightLimit(GameTestHelper test) {
        var setting = CarpetSettings.projectileLifetimeLimit;
        String old = setting.value();
        test.assertTrue("infinite".equals(setting.defaultValue) && !setting.accepts("1s"), "Bad default or options");
        try {
            setting.applyForSession("infinite");
            var beam = round(test, EntityType.FIREBALL);
            tick(beam);
            test.assertTrue(!beam.getPersistentData().contains(AGE), "Unlimited mode tracked flight");
            for (int seconds : new int[]{30, 60, 120}) {
                setting.setFromString(seconds + "s", false);
                var skull = round(test, EntityType.WITHER_SKULL);
                skull.setDangerous(true);
                for (int i = 1; i < seconds * 20; i++) tick(skull);
                test.assertTrue(!skull.isRemoved() && skull.getPersistentData().getInt(AGE) == seconds * 20 - 1,
                        "Wrong tick count at " + seconds);
                var restored = round(test, EntityType.WITHER_SKULL);
                restored.load(skull.saveWithoutId(new CompoundTag()));
                // Exercise NeoForge's real post-tick dispatch as well as isolated boundary checks.
                test.getLevel().tickNonPassenger(restored);
                test.assertTrue(restored.isRemoved(), "Limit lost on reload at " + seconds);
            }
            setting.applyForSession("30s");
            for (EntityType<?> type : List.of(EntityType.FIREBALL, EntityType.SMALL_FIREBALL,
                    EntityType.DRAGON_FIREBALL, EntityType.WITHER_SKULL, EntityType.WIND_CHARGE)) {
                var projectile = round(test, type);
                projectile.getPersistentData().putInt(AGE, 599);
                tick(projectile);
                test.assertTrue(projectile.isRemoved(), "Missed " + type);
            }
            for (String id : List.of("laser_beam", "wither_missile", "lightning_spear")) {
                BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("cataclysm", id))
                        .ifPresent(type -> {
                            var projectile = round(test, type);
                            projectile.getPersistentData().putInt(AGE, 599);
                            tick(projectile);
                            test.assertTrue(projectile.isRemoved(), "Missed " + id);
                        });
            }
            for (EntityType<?> type : List.of(EntityType.ARROW, EntityType.SPECTRAL_ARROW,
                    EntityType.TRIDENT, EntityType.ENDER_PEARL, EntityType.SNOWBALL, EntityType.ARMOR_STAND)) {
                var entity = round(test, type);
                tick(entity);
                test.assertTrue(!entity.getPersistentData().contains(AGE), "Counted " + type);
            }
            var arrow = round(test, EntityType.ARROW);
            arrow.setNoGravity(true);
            tick(arrow);
            test.assertTrue(arrow.getPersistentData().getInt(AGE) == 1, "Missed gravity-free arrow");
            CompoundTag tag = arrow.saveWithoutId(new CompoundTag());
            tag.putBoolean("inGround", true);
            arrow.load(tag);
            tick(arrow);
            test.assertTrue(arrow.getPersistentData().getInt(AGE) == 1, "Counted embedded arrow");

            var pos = test.absolutePos(new BlockPos(2, 2, 2));
            var level = test.getLevel();
            var previous = level.getBlockState(pos);
            try {
                level.setBlock(pos, Blocks.BUBBLE_COLUMN.defaultBlockState(), 2);
                beam.getPersistentData().putInt(AGE, 599);
                beam.setPos(pos.getCenter());
                tick(beam);
                beam.setPos(pos.above().getCenter());
                tick(beam);
                test.assertTrue(!beam.isRemoved() && beam.getPersistentData().getInt(AGE) == 599,
                        "Bubble column did not pause the counter");
                beam.setPos(pos.above(3).getCenter());
                tick(beam);
                test.assertTrue(beam.isRemoved(), "Leaving the column did not resume flight");
            } finally {
                level.setBlock(pos, previous, 2);
            }
        } finally {
            setting.applyForSession(old);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "projectile_lifetime")
    public static void launcherExemptions(GameTestHelper test) {
        var setting = CarpetSettings.projectileLifetimeLimit;
        String old = setting.value();
        var level = test.getLevel();
        var chunks = level.getChunkSource();
        var loader = round(test, EntityType.FIREBALL);
        var launch = round(test, EntityType.SMALL_FIREBALL);
        var mounted = round(test, EntityType.SMALL_FIREBALL);
        var normal = round(test, EntityType.SMALL_FIREBALL);
        var uuid = loader.getUUID();
        var here = loader.chunkPosition();
        var nearby = new ChunkPos(here.x + 1, here.z);
        TicketType<UUID> type = TicketType.create("carpet_test_ammo", UUID::compareTo);
        try {
            setting.applyForSession("30s");
            test.assertTrue(level.addFreshEntity(loader), "Cannot spawn loader");
            chunks.addRegionTicket(type, nearby, 1, uuid, true);
            chunks.addRegionTicket(type, nearby, 1, uuid, true);
            chunks.addRegionTicket(type, here, 1, uuid, true);
            chunks.removeRegionTicket(type, here, 1, uuid, true);
            loader.getPersistentData().putInt(AGE, 599);
            tick(loader);
            test.assertTrue(!loader.isRemoved(), "Missed a ticket on an adjacent chunk");

            // A non-projectile launcher is exempt by ticket ownership alone.
            var shooter = round(test, EntityType.PIG);
            test.assertTrue(CONTROLLER.forceChunk(level, shooter, here.x, here.z, true, true),
                    "Could not register entity-owned NeoForge ticket");
            try {
                launch.setOwner(shooter);
                test.assertTrue(level.addFreshEntity(launch), "Cannot spawn round");
            } finally {
                CONTROLLER.forceChunk(level, shooter, here.x, here.z, false, true);
            }
            launch.setOwner(null);
            chunks.removeRegionTicket(type, nearby, 1, uuid, true);
            var tickets = (ProjectileSources.TicketOwners) chunks.chunkMap.getDistanceManager();
            test.assertTrue(!tickets.carpet$ownsTicket(uuid) && !tickets.carpet$ownsTicket(shooter.getUUID()),
                    "Duplicate or released ticket leaked");
            setting.applyForSession("infinite");
            ProjectileSources.mountedDispense(() -> ProjectileSources.mountedDispense(() -> level.addFreshEntity(mounted)));
            test.assertTrue(level.addFreshEntity(normal), "Cannot spawn control round");
            setting.applyForSession("30s");
            var projected = round(test, EntityType.WITHER_SKULL);
            ProjectileSources.projected(projected);
            for (var shot : List.<Entity>of(launch, loader, mounted, projected)) {
                var restored = round(test, shot.getType());
                restored.load(shot.saveWithoutId(new CompoundTag()));
                restored.getPersistentData().putInt(AGE, 599);
                tick(restored);
                test.assertTrue(!restored.isRemoved() && restored.getPersistentData().getInt(AGE) == 599,
                        "Lost exemption for " + shot);
            }
            chunks.addRegionTicket(type, here, 1, uuid);
            normal.getPersistentData().putInt(AGE, 599);
            tick(normal);
            test.assertTrue(normal.isRemoved(), "Unrelated ticket or mounted context protected a normal shot");
        } finally {
            chunks.removeRegionTicket(type, here, 1, uuid);
            chunks.removeRegionTicket(type, here, 1, uuid, true);
            chunks.removeRegionTicket(type, nearby, 1, uuid, true);
            for (Entity shot : List.of(loader, launch, mounted, normal)) shot.discard();
            setting.applyForSession(old);
        }
        test.succeed();
    }
}
