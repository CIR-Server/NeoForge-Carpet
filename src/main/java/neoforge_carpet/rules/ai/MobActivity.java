package neoforge_carpet.rules.ai;

import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.boss.BossTypes;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Transient, server-only decisions. No entity flags or world rules are changed. */
public final class MobActivity {
    public enum Mode { PASSIVE, HOSTILE, SEAT }
    public interface Wakeable {
        void carpet$wake(boolean attack);
        boolean carpet$approachingPlayer();
    }

    private final Mode mode;
    private int awakeUntil;
    private int nextScan;
    private boolean foundTarget;
    private boolean resting;
    private BlockPos tradeDestination;
    private QuietVillager schedule;

    public MobActivity(Mode mode) {
        this.mode = mode;
    }

    public Mode mode() {
        return mode;
    }

    public static Mode mode(Mob mob) {
        boolean hostile = mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER;
        Mode mode;
        if (mob.isPassenger()) {
            if (!CarpetSettings.createSeatMobOptimization.value() || !CreateSeats.isSeat(mob)) return null;
            mode = Mode.SEAT;
        } else if (hostile) {
            if (!CarpetSettings.hostileMobOptimization.value()) return null;
            mode = Mode.HOSTILE;
        } else {
            if (!CarpetSettings.passiveMobOptimization.value()) return null;
            if (mob.getType().getCategory() == MobCategory.MISC && !(mob instanceof AbstractVillager)
                    && !(mob instanceof AbstractGolem) && !(mob instanceof Animal)) return null;
            mode = Mode.PASSIVE;
        }
        // World-generation mobs can outlive the structure or be moved to another
        // dimension. Never poll the world for a structure from a mob tick.
        if (hostile && (mob.getSpawnType() == MobSpawnType.STRUCTURE
                || mob.getType() == EntityType.ELDER_GUARDIAN || mob.getType() == EntityType.PIGLIN_BRUTE
                || mob.getType() == EntityType.SHULKER && !CarpetSettings.shulkerSpawningInEndCities.value())) return null;
        if (mob.isVehicle() || mob.isNoAi() || mob instanceof Warden || BossTypes.isBoss(mob)
                || mob instanceof Raider raider && raider.hasActiveRaid()) return null;
        return mode;
    }

    public static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!event.getEntity().level().isClientSide() && event.getNewAboutToBeSetTarget() instanceof Wakeable target) {
            target.carpet$wake(true);
        }
    }

    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || event.getEntity().level().isClientSide()
                || !(event.getEntity() instanceof Wakeable target)) return;
        var source = event.getSource();
        target.carpet$wake(source.getEntity() instanceof LivingEntity
                || source.getDirectEntity() instanceof Projectile || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION));
    }

    public boolean approachingPlayer() {
        return tradeDestination != null;
    }

    public void release(Mob mob) {
        if (schedule != null) schedule.resume(mob);
    }

    public void wake(int tick) {
        awakeUntil = tick + (mode == Mode.SEAT ? 200 : 100);
    }

    public boolean skip(Mob mob, ServerLevel level, boolean loaded) {
        int tick = mob.tickCount;
        if (mode == Mode.PASSIVE && !loaded && traderApproach(mob, level)) return active(mob);
        if (mob instanceof AbstractVillager merchant && merchant.isTrading()) {
            wake(tick);
            return active(mob);
        }
        if (mode == Mode.HOSTILE && ((!loaded && tick <= 100) || playerInRange(mob, level))
                || mode == Mode.PASSIVE && playerInChunks(level, mob.chunkPosition(), true)) {
            return active(mob);
        }
        if (mode != Mode.SEAT && tick < awakeUntil) return active(mob);
        // An idle pulse can launch a jump. Finish landing, feeding and spawning at full speed
        // even if the next target scan is still several ticks away.
        if (mob instanceof Frog frog && (frog.getPose() == Pose.USING_TONGUE
                || frog.getBrain().hasMemoryValue(MemoryModuleType.LONG_JUMP_MID_JUMP)
                || frog.getBrain().hasMemoryValue(MemoryModuleType.IS_PREGNANT))) return active(mob);
        if (tick >= nextScan) {
            // Stagger the non-seat searches, even for a batch of mobs spawned together.
            nextScan = mode == Mode.SEAT ? tick + 10 : tick + 10 - Math.floorMod(tick + mob.getId(), 10);
            foundTarget = MobOpportunities.present(mob, level, mode == Mode.SEAT);
            if (foundTarget && mode == Mode.SEAT) wake(tick);
        }
        if (foundTarget || tick < awakeUntil) {
            resting = false;
            if (schedule != null) schedule.resume(mob);
            return false;
        }

        if (mode == Mode.PASSIVE && mob instanceof Villager villager) {
            if (schedule == null) schedule = new QuietVillager();
            schedule.tick(villager, level);
            return true;
        }
        // Five is odd, so both full selector updates and running-goal ticks still occur.
        if (mode == Mode.PASSIVE && Math.floorMod(tick + mob.getId(), 5) == 0) return false;
        if (!resting && mode != Mode.PASSIVE) mob.getNavigation().stop();
        resting = true;
        clearInputs(mob);
        return true;
    }

    private boolean active(Mob mob) {
        if (schedule != null) schedule.resume(mob);
        nextScan = 0;
        resting = false;
        return false;
    }

    static void clearInputs(Mob mob) {
        mob.setXxa(0);
        mob.setYya(0);
        mob.setSpeed(0);
        mob.setJumping(false);
    }

    public static boolean playerInChunks(ServerLevel level, ChunkPos center, boolean realOnly) {
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || (realOnly && !realPlayer(player))) continue;
            ChunkPos pos = player.chunkPosition();
            if (Math.abs(pos.x - center.x) <= 1 && Math.abs(pos.z - center.z) <= 1) return true;
        }
        return false;
    }

    private static boolean realPlayer(ServerPlayer player) {
        return !(player instanceof CarpetPlayer) && !player.isFakePlayer();
    }

    private static boolean playerInRange(Mob mob, ServerLevel level) {
        double range = Math.max(64, mob.getAttributeValue(Attributes.FOLLOW_RANGE));
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator() && mob.distanceToSqr(player) <= range * range) return true;
        }
        return false;
    }

    private boolean traderApproach(Mob mob, ServerLevel level) {
        if (mob instanceof TraderLlama llama) {
            return llama.getLeashHolder() instanceof WanderingTrader leader && leader.tickCount <= 600
                    && (leader.tickCount == 0 || ((Wakeable) leader).carpet$approachingPlayer());
        }
        if (!(mob instanceof WanderingTrader trader)) return false;
        if (mob.tickCount == 1 && tradeDestination == null) {
            ServerPlayer closest = null;
            for (ServerPlayer player : level.players()) {
                if (realPlayer(player) && player.isAlive() && !player.isSpectator()
                        && (closest == null || mob.distanceToSqr(player) < mob.distanceToSqr(closest))) closest = player;
            }
            tradeDestination = closest == null ? null : closest.blockPosition();
            trader.setWanderTarget(tradeDestination);
            // The wandering trader spawner also installs a second goal pulling the trader back to the meeting point.
            if (trader.getRestrictRadius() == 16) trader.clearRestriction();
        }
        if (tradeDestination == null) return false;
        if (mob.tickCount <= 600 && !tradeDestination.closerToCenterThan(mob.position(), 3.0)) {
            boolean arrived = false;
            for (ServerPlayer player : level.players()) {
                if (realPlayer(player) && player.isAlive() && !player.isSpectator() && player.distanceToSqr(mob) <= 9) {
                    arrived = true;
                    break;
                }
            }
            if (!arrived) return true;
        }
        trader.setWanderTarget(null);
        trader.getNavigation().stop();
        tradeDestination = null;
        return false;
    }

    private static final class CreateSeats {
        private static final boolean LOADED = ModList.get().isLoaded("create");

        static boolean isSeat(Mob mob) {
            return LOADED && matches(mob, mob.getVehicle());
        }

        private static boolean matches(Mob mob, Entity vehicle) {
            return vehicle instanceof com.simibubi.create.content.contraptions.actors.seat.SeatEntity
                    || vehicle instanceof com.simibubi.create.content.contraptions.AbstractContraptionEntity carrier
                    && carrier.getContraption() != null && carrier.getContraption().getSeatOf(mob.getUUID()) != null;
        }
    }
}
