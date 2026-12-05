package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.api.behaviour.interaction.ConductorBlockInteractionBehavior", remap = false)
abstract class CreateConductorBlockPermissionMixin {
    @Inject(method = "handlePlayerInteraction", require = 0, cancellable = true,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/trains/schedule/ScheduleRuntime;getSchedule()Lcom/simibubi/create/content/trains/schedule/Schedule;",
                    ordinal = 0))
    private void neoforgeCarpet$checkBlockConductor(Player player, InteractionHand hand, BlockPos localPos,
                                                   @Coerce Object vehicle, CallbackInfoReturnable<Boolean> cir) {
        if (!CreateTrainPermissions.allowsControl(player, vehicle, true)) {
            cir.setReturnValue(true);
        }
    }
}
