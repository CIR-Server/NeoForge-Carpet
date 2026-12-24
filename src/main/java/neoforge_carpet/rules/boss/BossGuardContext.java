package neoforge_carpet.rules.boss;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Targeting;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;

/** Decide once for each incoming hit, before retargeting or applying any berserk effects. */
final class BossGuardContext {
    private BossGuardContext() {}

    static boolean bypass(LivingEntity boss, DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity cause = source.getEntity();
        // TNT can have a living igniter even if the damage source only records the
        // primed entity. The same is true for some modded projectiles.
        if (!(cause instanceof LivingEntity) && direct instanceof TraceableEntity shot) cause = shot.getOwner();

        if (boss instanceof EnderDragon && boss.getHealth() >= boss.getMaxHealth()
                && cause instanceof Player && direct != null && !(direct instanceof ThrownTrident)
                && (direct.getType().is(EntityTypeTags.ARROWS)
                    || (direct instanceof AbstractArrow && source.is(DamageTypes.ARROW)))) return true;

        return !(cause instanceof LivingEntity) && !(direct instanceof LivingEntity) && !hasTarget(boss);
    }

    private static boolean hasTarget(LivingEntity boss) {
        if (boss instanceof Targeting targeting && live(boss, targeting.getTarget())) return true;
        var brain = boss.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && live(boss, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null))) return true;

        if (boss instanceof WitherBoss wither) {
            for (int head = 0; head < 3; head++) {
                if (liveId(boss, wither.getAlternativeTarget(head))) return true;
            }
            return false;
        }
        if (boss instanceof EnderDragon dragon) {
            var phase = dragon.getPhaseManager().getCurrentPhase().getPhase();
            return phase == EnderDragonPhase.STRAFE_PLAYER || phase == EnderDragonPhase.CHARGING_PLAYER;
        }
        try {
            return EXTRA_TARGETS.get(boss.getClass()).any(boss);
        } catch (ReflectiveOperationException ignored) {
            // If an optional mod changes its target API, keep the normal target checks.
            return false;
        }
    }

    private static boolean live(LivingEntity boss, Entity target) {
        return target instanceof LivingEntity && target != boss && target.level() == boss.level()
                && target.isAlive() && !target.isSpectator();
    }

    private static boolean liveId(LivingEntity boss, int id) {
        return id > 0 && live(boss, boss.level().getEntity(id));
    }

    @FunctionalInterface
    private interface ExtraTargets {
        boolean any(LivingEntity boss) throws ReflectiveOperationException;
    }

    // Only look up optional head APIs once per class. Never load a chunk or scan nearby mobs.
    private static final ClassValue<ExtraTargets> EXTRA_TARGETS = new ClassValue<>() {
        @Override
        protected ExtraTargets computeValue(Class<?> type) {
            try {
                for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                    if (c.getName().equals("com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.The_Harbinger_Entity")) {
                        var target = c.getMethod("getAlternativeTarget", int.class);
                        return boss -> {
                            for (int head = 0; head < 3; head++) {
                                if (liveId(boss, (int) target.invoke(boss, head))) return true;
                            }
                            return false;
                        };
                    }
                    if (c.getName().equals("twilightforest.entity.boss.Hydra")) {
                        var heads = c.getField("hc");
                        var headType = heads.getType().getComponentType();
                        var active = headType.getMethod("isActive");
                        var attacking = headType.getMethod("isAttacking");
                        var target = headType.getField("targetEntity");
                        return boss -> {
                            Object[] parts = (Object[]) heads.get(boss);
                            if (parts == null) return false;
                            for (Object part : parts) {
                                if (part != null && (boolean) active.invoke(part) && (boolean) attacking.invoke(part)
                                        && live(boss, (Entity) target.get(part))) return true;
                            }
                            return false;
                        };
                    }
                }
            } catch (ReflectiveOperationException ex) {
                NeoForgeCarpet.LOGGER.warn("Boss Guard could not read secondary targets of {}", type.getName(), ex);
            }
            return boss -> false;
        }
    };
}
