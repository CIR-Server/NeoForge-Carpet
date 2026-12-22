package neoforge_carpet.rules.ai;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.WorkAtPoi;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.entity.EntityTypeTest;

/** One attempt at an existing POI for each schedule phase. Failure lasts until this mode ends. */
final class AnchorVillager {
    private Activity phase;
    private Activity scheduled;
    private BlockPos walkingTo;
    private long previousTime = Long.MIN_VALUE;
    private int walkUntil;
    private int breedUntil;
    private boolean failed;
    private boolean quiet;

    boolean quiet() {
        return quiet;
    }

    boolean tick(Villager v, ServerLevel level) {
        long time = level.getDayTime();
        int dayTick = Math.floorMod(time, 24000);
        boolean work = time != previousTime && (dayTick == 2500 || dayTick == 5500 || dayTick == 8500);
        boolean update = time != previousTime && (previousTime + 1 != time || dayTick % 40 == 0 || dayTick == 10 || work);
        previousTime = time;

        if (update || scheduled == null) scheduled = v.getBrain().getSchedule().getActivityAt(dayTick);
        if (v.isTrading() || breeding(v, level, scheduled)) {
            resume(v);
            return false;
        }
        if (!quiet) {
            v.stopInPlace();
            quiet = true;
            update = true;
        }
        if (update) {
            if (scheduled != phase) {
                phase = scheduled;
                walkingTo = null;
                v.stopInPlace();
                if (v.isSleeping() && phase != Activity.REST) v.stopSleeping();
                if (!failed && !v.isSleeping()) begin(v, level);
            }
            if (work && phase == Activity.WORK && walkingTo == null) {
                var job = QuietVillager.destination(v, phase);
                if (job != null && job.dimension().equals(level.dimension()) && nearby(v, job.pos())
                        && level.isLoaded(job.pos()) && validJob(v, level, job.pos())) {
                    QuietVillager.arrive(v, level, job.pos(), phase, true, true);
                }
            }
        }
        if (walkingTo != null) {
            if (nearby(v, walkingTo)) {
                QuietVillager.arrive(v, level, walkingTo, phase, false, true);
                walkingTo = null;
            } else if (v.getNavigation().isDone() || v.tickCount >= walkUntil || !level.isLoaded(walkingTo)) {
                v.stopInPlace();
                walkingTo = null;
                failed = true;
            } else {
                v.getNavigation().tick();
                v.getMoveControl().tick();
                v.getLookControl().tick();
                v.getJumpControl().tick();
                return true;
            }
        }
        MobActivity.clearInputs(v);
        v.setZza(0);
        return true;
    }

    private void begin(Villager v, ServerLevel level) {
        var destination = QuietVillager.destination(v, phase);
        if (destination == null) return;
        BlockPos pos = destination.pos();
        if (!destination.dimension().equals(level.dimension()) || !level.isLoaded(pos)
                || !pos.closerToCenterThan(v.position(), 48)
                || phase == Activity.WORK && !validJob(v, level, pos)) {
            failed = true;
            return;
        }
        if (nearby(v, pos)) {
            QuietVillager.arrive(v, level, pos, phase, false, true);
            return;
        }
        var path = v.getNavigation().createPath(pos, 1);
        if (path == null || !path.canReach() || !v.getNavigation().moveTo(path, 0.5)) {
            failed = true;
            return;
        }
        walkingTo = pos;
        walkUntil = v.tickCount + 600;
    }

    private boolean nearby(Villager v, BlockPos pos) {
        return pos.closerToCenterThan(v.position(), phase == Activity.REST ? 1.6 : 1.73);
    }

    private static boolean validJob(Villager v, ServerLevel level, BlockPos pos) {
        return level.getPoiManager().getType(pos).filter(v.getVillagerData().getProfession().heldJobSite()).isPresent();
    }

    // A running breeding task is not the only case: two willing adults also need
    // their sensors and brain to find one another before BREED_TARGET exists.
    private boolean breeding(Villager v, ServerLevel level, Activity current) {
        if (v.getBrain().hasMemoryValue(MemoryModuleType.BREED_TARGET)) return true;
        // Vanilla only starts looking for mates during IDLE. A villager without a
        // workstation also falls back to IDLE at work time. Food alone must not
        // keep an entire trading hall awake during work, meetings and sleep.
        if (current != Activity.IDLE && !(current == Activity.WORK
                && !v.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE))) {
            breedUntil = 0;
            return false;
        }
        if (Math.floorMod(v.tickCount + v.getId(), 40) == 0 && v.canBreed()) {
            var mates = new ArrayList<Villager>(1);
            level.getEntities(EntityTypeTest.forClass(Villager.class), v.getBoundingBox().inflate(8),
                    other -> other != v && other.isAlive() && v.distanceToSqr(other) <= 64
                            && other.canBreed() && v.hasLineOfSight(other), mates, 1);
            if (!mates.isEmpty()) breedUntil = v.tickCount + 80;
        }
        return v.tickCount < breedUntil;
    }

    void resume(Villager v) {
        if (!quiet) return;
        quiet = false;
        walkingTo = null;
        v.stopInPlace();
        v.getBrain().updateActivityFromSchedule(v.level().getDayTime(), v.level().getGameTime());
    }

    // Invoke the same workstation hook used by Trading Floor without linking to that mod.
    static void work(ServerLevel level, Villager v) {
        v.getBrain().setMemory(MemoryModuleType.LAST_WORKED_AT_POI, level.getGameTime());
        new Work().use(level, v);
    }

    private static final class Work extends WorkAtPoi {
        void use(ServerLevel level, Villager v) {
            super.useWorkstation(level, v);
        }
    }
}
