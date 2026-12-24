package neoforge_carpet.rules;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class EntityHeightGuard {
    private static final String LAST_KILL = "neoforge_carpet:last_void_kill";

    private EntityHeightGuard() {}

    public static void register() {
        // Both ServerLevel.tickNonPassenger and Entity.rideTick dispatch this event.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, EntityHeightGuard::beforeTick);
    }

    private static void beforeTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        double y = entity.getY();
        if (!(y > 10_000_000 || y < -2_000) || !(entity.level() instanceof ServerLevel level)
                || entity.isRemoved() || !CarpetSettings.entityHeightGuard.value()) return;
        if (y > 10_000_000) {
            double x = entity.getX(), z = entity.getZ();
            // Otherwise rideTick can immediately snap the passenger back above the ceiling.
            if (entity.isPassenger()) entity.stopRiding();
            entity.teleportTo(x, 9_990_000, z);
        } else if (entity instanceof LivingEntity living) {
            if (!living.isAlive() || living.isDeadOrDying()) return;
            // A mod can cancel lethal void damage. Retry on this instance only while it is below
            // the cutoff. Never schedule a deferred kill by player UUID.
            var data = living.getPersistentData();
            long now = level.getGameTime();
            long elapsed = now - data.getLong(LAST_KILL);
            if (elapsed >= 0 && elapsed < 20 && data.contains(LAST_KILL)) return;
            data.putLong(LAST_KILL, now);
            living.hurt(living.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            if (!living.isAlive()) {
                data.remove(LAST_KILL);
                LifetimeTracker.markRemoval(living, LifetimeTracker.Removal.OUT_OF_WORLD);
            }
        } else {
            entity.discard();
        }
        if (entity.isRemoved()) event.setCanceled(true);
    }
}
