package neoforge_carpet.mixin.rules.spawn;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import neoforge_carpet.rules.commands.SpawnControls;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobCategory.class)
abstract class MobCategoryCapMixin {
    @ModifyReturnValue(method = "getMaxInstancesPerChunk", at = @At("RETURN"))
    private int neoforgeCarpet$scaleSpawnCap(int cap) {
        return SpawnControls.scaleCap((MobCategory) (Object) this, cap);
    }
}
