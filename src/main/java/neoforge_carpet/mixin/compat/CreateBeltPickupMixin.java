package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import neoforge_carpet.compat.CoveredBelt;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.belt.BeltBlock", remap = false)
abstract class CreateBeltPickupMixin {
    @Inject(method = "entityInside", cancellable = true, require = 1,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/item/ItemHelper;fromItemEntity(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/item/ItemStack;"))
    private void carpet$skipLooseItems(BlockState state, Level level, BlockPos pos, Entity entity,
                                        CallbackInfo ci, @Local BeltBlockEntity belt) {
        if (!level.isClientSide && entity instanceof ItemEntity && CarpetSettings.createCoveredBeltOptimization.value()
                && belt.getInventory() instanceof CoveredBelt cover && cover.carpet$blocksLooseItems()) {
            ci.cancel();
        }
    }
}
