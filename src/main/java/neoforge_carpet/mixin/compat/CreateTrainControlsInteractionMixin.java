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
@Mixin(targets = "com.simibubi.create.content.contraptions.actors.trainControls.ControlsInteractionBehaviour", remap = false)
abstract class CreateTrainControlsInteractionMixin {
    @Inject(method = "handlePlayerInteraction", require = 0, cancellable = true,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/AbstractContraptionEntity;getControllingPlayer()Ljava/util/Optional;"))
    private void neoforgeCarpet$checkBeforeTakingControls(Player player, InteractionHand hand, BlockPos localPos,
                                                         @Coerce Object vehicle, CallbackInfoReturnable<Boolean> cir) {
        if (!CreateTrainPermissions.allowsControl(player, vehicle, true)) {
            cir.setReturnValue(true);
        }
    }
}
