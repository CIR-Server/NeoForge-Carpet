package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import neoforge_carpet.compat.SableAccess;
import neoforge_carpet.compat.StructureLimits;
import neoforge_carpet.settings.CarpetSettings;
import net.createmod.catnip.data.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.logistics.depot.EjectorBlockEntity", remap = false)
abstract class CreateEjectorRangeMixin {
    @Shadow Pair<Vec3, BlockPos> earlyTarget;
    @Shadow public abstract BlockPos getTargetPosition();

    @Unique
    private Vec3 carpet$returnPointIfInvalid() {
        if (!CarpetSettings.createEjectorRangeCheck.value()) return null;
        BlockEntity depot = (BlockEntity) (Object) this;
        if (!(depot.getLevel() instanceof ServerLevel level)) return null;
        Vec3 from = depot.getBlockPos().getCenter();
        Vec3 to = (earlyTarget == null ? getTargetPosition() : earlyTarget.getSecond()).getCenter();
        if (ModList.get().isLoaded("sable")) {
            from = SableAccess.project(level, from);
            to = SableAccess.project(level, to);
        }
        int max = AllConfigs.server().kinetics.maxEjectorDistance.get();
        Vec3 delta = to.subtract(from);
        return StructureLimits.inRange(delta.x, delta.y, delta.z, max) ? null : from.add(0, 1, 0);
    }

    @Inject(method = "activateDeferred", at = @At("HEAD"), cancellable = true, require = 0)
    private void carpet$checkBeforeLaunch(CallbackInfo ci) {
        if (carpet$returnPointIfInvalid() != null) ci.cancel();
    }

    @Inject(method = "getTargetOpenInv", at = @At("HEAD"), cancellable = true, require = 0)
    private void carpet$checkInsertion(CallbackInfoReturnable<DirectBeltInputBehaviour> cir) {
        if (carpet$returnPointIfInvalid() != null) cir.setReturnValue(null);
    }

    // A moving receiver may leave range during flight. Reuse Create's single remainder entity.
    @ModifyArg(method = "placeItemAtTarget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"), require = 0)
    private Entity carpet$returnToSender(Entity item) {
        Vec3 returnPoint = carpet$returnPointIfInvalid();
        if (returnPoint != null) {
            item.setPos(returnPoint);
            item.setDeltaMovement(Vec3.ZERO);
        }
        return item;
    }
}
