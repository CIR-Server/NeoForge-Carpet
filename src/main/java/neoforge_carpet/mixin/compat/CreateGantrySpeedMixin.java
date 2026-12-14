package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import neoforge_carpet.compat.StructureLimits;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "com.simibubi.create.content.kinetics.gantry.GantryShaftBlockEntity"
}, remap = false)
abstract class CreateGantrySpeedMixin {
    @ModifyReturnValue(method = "getPinionMovementSpeed()F", at = @At("RETURN"), require = 0)
    private float carpet$capSpeed(float original) {
        return StructureLimits.cap(original, ((BlockEntity) (Object) this).getLevel(), false);
    }
}
