package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.schedule.ScheduleItemEntityInteraction", remap = false)
abstract class CreateConductorEntityPermissionMixin {
    @Inject(method = "interactWithConductor", require = 0, cancellable = true,
            at = @At(value = "FIELD", target = "Lcom/simibubi/create/content/trains/schedule/ScheduleRuntime;paused:Z",
                    opcode = Opcodes.GETFIELD, ordinal = 0))
    private static void neoforgeCarpet$checkScheduleControls(PlayerInteractEvent.EntityInteractSpecific event, CallbackInfo ci) {
        if (!CreateTrainPermissions.allowsControl(event.getEntity(), event.getTarget().getRootVehicle(), true)) {
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
            ci.cancel();
        }
    }
}
