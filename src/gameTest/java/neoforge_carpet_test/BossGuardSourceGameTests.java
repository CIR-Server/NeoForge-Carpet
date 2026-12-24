package neoforge_carpet_test;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import neoforge_carpet.rules.boss.BossCombatHandler;
import neoforge_carpet.rules.boss.BossGuardConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class BossGuardSourceGameTests {
    private static final String HALF = "cir_boss_guard_half_used";

    // Exercise the real event and mixin paths even in a minimal test server without
    // Apotheosis. Install a temporary snapshot without changing any config files.
    private static void withGuard(Runnable check) throws ReflectiveOperationException {
        var active = BossCombatHandler.class.getDeclaredField("enabled");
        var current = BossGuardConfig.class.getDeclaredField("current");
        active.setAccessible(true);
        current.setAccessible(true);
        var saved = BossGuardConfig.current();
        boolean enabled = BossCombatHandler.isEnabled();
        var group = new BossGuardConfig.Group();
        var registry = BuiltInRegistries.ENTITY_TYPE;
        var snapshot = new BossGuardConfig.Snapshot(new BossGuardConfig.Global(), Map.of(
                registry.getKey(EntityType.PIG), group, registry.getKey(EntityType.PIGLIN), group,
                registry.getKey(EntityType.WITHER), group, registry.getKey(EntityType.ENDER_DRAGON), group));
        BossCombatHandler temporary = null;
        if (!BossCombatHandler.available()) {
            var ctor = BossCombatHandler.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            temporary = ctor.newInstance();
            NeoForge.EVENT_BUS.register(temporary);
        }
        try {
            current.set(null, snapshot);
            active.setBoolean(null, true);
            check.run();
        } finally {
            active.setBoolean(null, enabled);
            current.set(null, saved);
            if (temporary != null) NeoForge.EVENT_BUS.unregister(temporary);
        }
    }

    private static void checkHit(GameTestHelper test, LivingEntity boss, DamageSource source, boolean guarded) {
        boss.hurt(source, 500);
        test.assertTrue(boss.isAlive() == guarded && boss.getPersistentData().getBoolean(HALF) == guarded,
                "Wrong protection for " + boss.getType() + " from " + source + ", guarded=" + guarded);
    }

    @GameTest(template = "hopper_counter", batch = "boss_guard_sources")
    public static void attribution(GameTestHelper test) throws ReflectiveOperationException {
        withGuard(() -> {
            var world = test.getLevel();
            var damage = world.damageSources();
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            var mob = EntityType.SKELETON.create(world);
            var tnt = new PrimedTnt(world, 0, 0, 0, player);
            var arrow = EntityType.ARROW.create(world);
            arrow.setOwner(mob);
            for (var source : List.of(damage.inWall(), damage.fall(), damage.badRespawnPointExplosion(player.position()),
                    damage.explosion(EntityType.TNT.create(world), null),
                    damage.arrow(EntityType.ARROW.create(world), null))) {
                checkHit(test, EntityType.PIG.create(world), source, false);
            }
            for (var source : List.of(damage.playerAttack(player), damage.mobAttack(mob),
                    damage.explosion(tnt, player), damage.explosion(tnt, null), damage.arrow(arrow, null),
                    damage.explosion(EntityType.CREEPER.create(world), null),
                    damage.explosion(EntityType.FIREBALL.create(world), mob))) {
                checkHit(test, EntityType.PIG.create(world), source, true);
            }
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "boss_guard_sources")
    public static void targetsAndImmunity(GameTestHelper test) throws ReflectiveOperationException {
        withGuard(() -> {
            var world = test.getLevel();
            var target = EntityType.COW.create(world);
            target.setPos(test.absolutePos(new BlockPos(2, 2, 2)).getCenter());
            test.assertTrue(world.addFreshEntity(target), "Could not spawn target");
            try {
                var blast = world.damageSources().badRespawnPointExplosion(target.position());
                var boss = EntityType.PIG.create(world);
                boss.setTarget(target);
                checkHit(test, boss, blast, true);
                boss.setTarget(null);
                boss.invulnerableTime = 0;
                boss.hurt(blast, 500);
                test.assertTrue(!boss.isAlive(), "Existing berserk immunity blocked idle environmental damage");

                var piglin = EntityType.PIGLIN.create(world);
                piglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, target);
                checkHit(test, piglin, blast, true);
                var wither = EntityType.WITHER.create(world);
                wither.setAlternativeTarget(1, target.getId());
                checkHit(test, wither, blast, true);

                var provoked = EntityType.PIG.create(world);
                Consumer<LivingDamageEvent.Pre> retaliate = e -> {
                    if (e.getEntity() == provoked) provoked.setTarget(target);
                };
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, retaliate);
                try {
                    checkHit(test, provoked, blast, false);
                } finally {
                    NeoForge.EVENT_BUS.unregister(retaliate);
                }
            } finally {
                target.discard();
            }
        });
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "boss_guard_sources")
    public static void fullHealthDragonArrow(GameTestHelper test) throws ReflectiveOperationException {
        withGuard(() -> {
            var world = test.getLevel();
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            var damage = world.damageSources();
            var arrow = EntityType.ARROW.create(world);
            arrow.setOwner(player);
            for (var shot : List.of(damage.arrow(arrow, player),
                    damage.arrow(EntityType.SPECTRAL_ARROW.create(world), player))) {
                var dragon = EntityType.ENDER_DRAGON.create(world);
                dragon.getPhaseManager().setPhase(EnderDragonPhase.STRAFE_PLAYER);
                float max = dragon.getMaxHealth();
                dragon.hurt(dragon.head, shot, max * 0.75F);
                test.assertTrue(dragon.getHealth() == max * 0.25F && !dragon.getPersistentData().getBoolean(HALF),
                        "Full-health dragon arrow capped or triggered a phase: " + dragon.getHealth());
                dragon.invulnerableTime = 0;
                dragon.hurt(dragon.head, shot, max * 0.75F);
                test.assertTrue(dragon.getHealth() > 0, "Subsequent shot bypassed protection while wounded");
            }
            for (var source : List.of(damage.trident(EntityType.TRIDENT.create(world), player),
                    damage.explosion(new PrimedTnt(world, 0, 0, 0, player), player), damage.playerAttack(player))) {
                var dragon = EntityType.ENDER_DRAGON.create(world);
                dragon.hurt(dragon.head, source, 150);
                test.assertTrue(dragon.getPersistentData().getBoolean(HALF), "Non-arrow bypassed: " + source);
            }
        });
        test.succeed();
    }
}
