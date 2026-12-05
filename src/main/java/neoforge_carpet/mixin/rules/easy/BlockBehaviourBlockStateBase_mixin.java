// Ported from Carpet: NeoForged 1.0.8 (MIT); uses the shared NeoForge budding-block tag.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.rules.easy.BuddingBlocks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.tags.TagKey;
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
    public abstract boolean is(TagKey<Block> tag);

    @Shadow
    public abstract boolean hasBlockEntity();

    @Inject(method = "getPistonPushReaction", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$movableBudding(CallbackInfoReturnable<PushReaction> cir) {
        if (CarpetSettings.movableAmethyst.value() && !hasBlockEntity() && is(BuddingBlocks.BUDDING_BLOCKS)) {
            cir.setReturnValue(PushReaction.NORMAL);
        }
    }
}
