// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Extended for this pack: upstream only accepted BuddingAmethystBlock, this port also accepts any
// block whose registry path contains a "budding" segment (see BuddingBlocks), so modded budding
// crystal blocks (AE2 / ExtendedAE / AE2LT / applied generators / NeoEcoAE / extendedae_plus) can
// be pushed by pistons when movableAmethyst is on.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.rules.easy.BuddingBlocks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockBehaviourBlockStateBase_mixin {
    @Shadow
    public abstract Block getBlock();

    @Inject(method = "getPistonPushReaction", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$movableBudding(CallbackInfoReturnable<PushReaction> cir) {
        if (CarpetSettings.movableAmethyst.value() && BuddingBlocks.isBudding(this.getBlock())) {
            cir.setReturnValue(PushReaction.NORMAL);
        }
    }
}
