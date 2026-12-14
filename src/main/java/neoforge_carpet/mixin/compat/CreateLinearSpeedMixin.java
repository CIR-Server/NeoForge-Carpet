package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import neoforge_carpet.compat.StructureLimits;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity",
        "com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity",
        "com.simibubi.create.content.contraptions.elevator.ElevatorPulleyBlockEntity"
}, remap = false)
abstract class CreateLinearSpeedMixin {
    @ModifyReturnValue(method = "getMovementSpeed()F", at = @At("RETURN"), require = 0)
    private float carpet$capSpeed(float original) {
        return StructureLimits.cap(original, ((BlockEntity) (Object) this).getLevel(), false);
    }
}
