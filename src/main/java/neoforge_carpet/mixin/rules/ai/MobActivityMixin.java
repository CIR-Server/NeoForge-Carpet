package neoforge_carpet.mixin.rules.ai;

import neoforge_carpet.rules.ai.MobActivity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class MobActivityMixin implements MobActivity.Wakeable {
    @Unique private MobActivity carpet$activity;
    @Unique private boolean carpet$loaded;

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void carpet$loadedMob(CompoundTag tag, CallbackInfo ci) {
        // Reloading a chunk must not give the trader a second attempt at tracking a player.
        carpet$loaded = tag.hasUUID("UUID") && tag.contains("Pos");
        carpet$activity = null;
    }

    @Override
    public boolean carpet$scheduledWalk() {
        return carpet$activity != null && carpet$activity.scheduledWalk();
    }

    @Override
    public boolean carpet$approachingPlayer() {
        return carpet$activity != null && carpet$activity.approachingPlayer();
    }

    @Override
    public void carpet$wake(boolean attack, boolean damaged) {
        Mob mob = (Mob) (Object) this;
        MobActivity.Mode mode = MobActivity.mode(mob);
        // Target selection alone must not wake an anchor-frozen mob. Any actual
        // damage, even environmental damage, releases this particular mob.
        if (mode == MobActivity.Mode.ANCHOR ? damaged : mode != null && (attack || mode != MobActivity.Mode.HOSTILE)) {
            carpet$state(mode).wake(mob.tickCount);
        }
    }

    @Unique
    private MobActivity carpet$state(MobActivity.Mode mode) {
        if (carpet$activity == null || carpet$activity.mode() != mode) {
            if (carpet$activity != null) carpet$activity.release((Mob) (Object) this);
            carpet$activity = new MobActivity(mode);
        }
        return carpet$activity;
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void carpet$idleAi(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        MobActivity.Mode mode = MobActivity.mode(mob);
        if (mode == null) {
            if (carpet$activity != null) carpet$activity.release(mob);
            carpet$activity = null;
        } else if (mob.level() instanceof ServerLevel level && carpet$state(mode).skip(mob, level, carpet$loaded)) {
            // This is the one non-AI counter incremented inside Mob.serverAiStep.
            mob.setNoActionTime(mob.getNoActionTime() + 1);
            ci.cancel();
        }
    }
}
