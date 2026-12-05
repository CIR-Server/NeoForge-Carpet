package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.actors.trainControls.ControlsInputPacket", remap = false)
abstract class CreateTrainInputPermissionMixin {
    @Inject(method = "handle", require = 0, cancellable = true,
            at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/contraptions/actors/trainControls/ControlsInputPacket;stopControlling:Z",
                    opcode = Opcodes.GETFIELD))
    private void neoforgeCarpet$checkTrainInput(ServerPlayer driver, CallbackInfo ci, @Local Entity vehicle) {
        if (!CreateTrainPermissions.allowsControl(driver, vehicle, false)) {
            ci.cancel();
        }
    }
}
