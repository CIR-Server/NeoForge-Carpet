package neoforge_carpet.rules.ai;

import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.boss.BossTypes;
import neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning;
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
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Dolphin;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Transient, server-only decisions. No entity flags or world rules are changed. */
public final class MobActivity {
    public enum Mode { PASSIVE, HOSTILE, SEAT, ANCHOR, ANCHOR_VILLAGER }
    public interface Wakeable {
        default void carpet$wake(boolean attack) {
            carpet$wake(attack, false);
        }
        void carpet$wake(boolean attack, boolean damaged);
        boolean carpet$approachingPlayer();
        boolean carpet$scheduledWalk();
    }

    private final Mode mode;
    private int awakeUntil;
    private int nextScan;
    private boolean foundTarget;
    private boolean resting;
    private boolean anchorAwake;
    private BlockPos tradeDestination;
    private QuietVillager schedule;
    private AnchorVillager anchorSchedule;

    public MobActivity(Mode mode) {
        this.mode = mode;
    }

    public Mode mode() {
        return mode;
    }

    public static Mode mode(Mob mob) {
        boolean hostile = mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER;
        Mode mode;
        if (CarpetSettings.ae2SpatialAnchorNoSpawning.value() && mob.level() instanceof ServerLevel level
                && Ae2AnchorSpawning.blocked(level, mob.chunkPosition().toLong())) {
            if (mob instanceof Villager || mob instanceof Piglin) {
                if (AnchorChunk.trading(mob, level)) return null;
            }
            if (mob instanceof Villager) mode = Mode.ANCHOR_VILLAGER;
            else if (hostile || neutral(mob)) mode = Mode.ANCHOR;
            else {
                if (passive(mob)) AnchorChunk.stopOldPath(mob, level);
                // Preserve normal goals, feeding, reproduction and other non-navigation work.
                return null;
            }
        } else if (mob.isPassenger()) {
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

    static boolean passive(Mob mob) {
        return !(mob instanceof Enemy) && mob.getType().getCategory() != MobCategory.MONSTER && !neutral(mob)
                && (mob.getType().getCategory() != MobCategory.MISC || mob instanceof Animal
                || mob instanceof AbstractVillager || mob instanceof AbstractGolem) && !BossTypes.isBoss(mob);
    }

    public boolean scheduledWalk() {
        return anchorSchedule != null && anchorSchedule.quiet();
    }

    // NeutralMob covers persistent anger. Several retaliating animals use ordinary goals instead.
    private static boolean neutral(Mob mob) {
        return mob instanceof NeutralMob || mob instanceof Llama || mob instanceof Panda
                || mob instanceof Dolphin || mob instanceof Goat;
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
                || source.getDirectEntity() instanceof Projectile || source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION), true);
    }

    public boolean approachingPlayer() {
        return tradeDestination != null;
    }

    public void release(Mob mob) {
        if (schedule != null) schedule.resume(mob);
        if (anchorSchedule != null) anchorSchedule.resume((Villager) mob);
    }

    public void wake(int tick) {
        if (mode == Mode.ANCHOR) {
            // This state is discarded when the chunk ceases to be anchor-only or the mob reloads.
            anchorAwake = true;
            resting = false;
            return;
        }
        awakeUntil = tick + (mode == Mode.SEAT ? 200 : 100);
    }

    public boolean skip(Mob mob, ServerLevel level, boolean loaded) {
        if (mode == Mode.ANCHOR_VILLAGER) {
            if (anchorSchedule == null) anchorSchedule = new AnchorVillager();
            return anchorSchedule.tick((Villager) mob, level);
        }
        if (mode == Mode.ANCHOR) {
            if (anchorAwake) return false;
            if (mob instanceof Piglin piglin && !piglin.isBaby() && barterInProgress(piglin, level)) {
                resting = false;
                return false;
            }
            if (!resting) mob.getNavigation().stop();
            resting = true;
            clearInputs(mob);
            mob.setZza(0);
            mob.setDeltaMovement(Vec3.ZERO);
            return true;
        }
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

    private boolean barterInProgress(Piglin piglin, ServerLevel level) {
        // Admiration of other gold items must also be allowed to expire before
        // vanilla will accept an ingot in the same hand.
        if (piglin.getOffhandItem().isPiglinCurrency() || piglin.tickCount < awakeUntil
                || piglin.getBrain().hasMemoryValue(MemoryModuleType.ADMIRING_ITEM)) return true;
        // Run vanilla sensors long enough to pick up thrown currency. A failed pickup
        // never grants the whole chunk an exemption.
        if (Math.floorMod(piglin.tickCount + piglin.getId(), 20) != 0 || !piglin.canPickUpLoot()) return false;
        var items = new java.util.ArrayList<ItemEntity>(1);
        level.getEntities(EntityType.ITEM, piglin.getBoundingBox().inflate(9),
                item -> item.isAlive() && item.getItem().isPiglinCurrency() && piglin.closerThan(item, 9)
                        && piglin.wantsToPickUp(item.getItem()) && piglin.hasLineOfSight(item), items, 1);
        if (items.isEmpty()) return false;
        awakeUntil = piglin.tickCount + 40;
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
