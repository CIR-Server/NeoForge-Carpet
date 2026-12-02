// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.InfestedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InfestedBlock.class)
abstract class InfestedBlock_gravelMixin extends Block {
    protected InfestedBlock_gravelMixin(Properties properties) {
        super(properties);
    }

    @Inject(method = "spawnInfestation", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/monster/Silverfish;spawnAnim()V"))
    private void neoforgeCarpet$dropGravel(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (CarpetSettings.silverFishDropGravel.value()) {
            popResource(level, pos, new ItemStack(Blocks.GRAVEL));
        }
    }
}
