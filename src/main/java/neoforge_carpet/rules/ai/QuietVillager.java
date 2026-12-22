package neoforge_carpet.rules.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Only navigate to remembered places. Never teleport, acquire POIs or load chunks for an idle village. */
final class QuietVillager {
    private int nextUpdate;
    private long lastAttempt = Long.MIN_VALUE;
    private boolean quiet;

    void tick(Villager villager, ServerLevel level) {
        long time = level.getDayTime();
        int dayTick = Math.floorMod(time, 24000);
        boolean restock = (dayTick == 2500 || dayTick == 5500 || dayTick == 8500) && time != lastAttempt;
        if (restock) lastAttempt = time;
        if (!quiet) {
            villager.stopInPlace();
            quiet = true;
            nextUpdate = 0;
        }
        var navigation = villager.getNavigation();
        if (villager.tickCount >= nextUpdate || restock || dayTick == 10 || dayTick == 2000
                || dayTick == 9000 || dayTick == 11000 || dayTick == 12000) {
            nextUpdate = villager.tickCount + 40;
            update(villager, level, dayTick, restock);
        }
        if (navigation.isDone() || villager.isSleeping()) {
            MobActivity.clearInputs(villager);
        } else {
            navigation.tick();
            villager.getMoveControl().tick();
            villager.getLookControl().tick();
            villager.getJumpControl().tick();
        }
    }

    private void update(Villager villager, ServerLevel level, int dayTick, boolean restock) {
        var brain = villager.getBrain();
        Activity activity = brain.getSchedule().getActivityAt(dayTick);
        if (villager.isSleeping()) {
            if (activity == Activity.REST) return;
            villager.stopSleeping();
        }
        GlobalPos destination = destination(villager, activity);
        if (destination == null || !destination.dimension().equals(level.dimension())
                || !level.isLoaded(destination.pos()) || !destination.pos().closerToCenterThan(villager.position(), 48)) {
            villager.stopInPlace();
            return;
        }
        BlockPos pos = destination.pos();
        if (activity == Activity.WORK && level.getPoiManager().getType(pos)
                .filter(villager.getVillagerData().getProfession().heldJobSite()).isEmpty()) {
            villager.stopInPlace();
            return;
        }
        if (!pos.closerToCenterThan(villager.position(), activity == Activity.REST ? 1.6 : 1.73)) {
            var navigation = villager.getNavigation();
            if (navigation.isDone() || !pos.equals(navigation.getTargetPos())) {
                villager.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.5);
            }
            return;
        }
        arrive(villager, level, pos, activity, restock, false);
    }

    static void arrive(Villager villager, ServerLevel level, BlockPos pos, Activity activity,
                       boolean restock, boolean anchored) {
        villager.stopInPlace();
        if (activity == Activity.REST) {
            var state = level.getBlockState(pos);
            if (state.isBed(level, pos, villager) && !state.getOptionalValue(BedBlock.OCCUPIED).orElse(false)) {
                villager.startSleeping(pos);
            }
        } else if (activity == Activity.WORK && restock && villager.canRestock() && !villager.isBaby()) {
            var hit = level.clip(new ClipContext(villager.getEyePosition(), Vec3.atCenterOf(pos),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, villager));
            if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(pos)) return;
            if (anchored) AnchorVillager.work(level, villager);
            // Let vanilla roll over the previous trading day. The quiet schedule allows a third attempt.
            if (villager.shouldRestock() || villager.getOffers().stream().anyMatch(offer -> offer.needsRestock())) {
                villager.restock();
            }
        }
    }

    static GlobalPos destination(Villager villager, Activity activity) {
        MemoryModuleType<GlobalPos> memory = activity == Activity.WORK ? MemoryModuleType.JOB_SITE
                : activity == Activity.REST ? MemoryModuleType.HOME
                : activity == Activity.MEET ? MemoryModuleType.MEETING_POINT : null;
        return memory == null ? null : villager.getBrain().getMemory(memory).orElse(null);
    }

    void resume(Mob mob) {
        if (!quiet) return;
        quiet = false;
        mob.stopInPlace();
        mob.getBrain().updateActivityFromSchedule(mob.level().getDayTime(), mob.level().getGameTime());
    }
}
