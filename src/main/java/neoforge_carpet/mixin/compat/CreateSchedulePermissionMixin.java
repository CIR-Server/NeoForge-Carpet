package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.schedule.ScheduleItem", remap = false)
abstract class CreateSchedulePermissionMixin {
    @Inject(method = "handScheduleTo", require = 0, cancellable = true,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/trains/schedule/ScheduleRuntime;setSchedule(Lcom/simibubi/create/content/trains/schedule/Schedule;Z)V"))
    private void neoforgeCarpet$checkScheduleAssignment(ItemStack schedule, Player player, LivingEntity conductor,
                                                       InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (!CreateTrainPermissions.allowsControl(player, conductor.getRootVehicle(), true)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
