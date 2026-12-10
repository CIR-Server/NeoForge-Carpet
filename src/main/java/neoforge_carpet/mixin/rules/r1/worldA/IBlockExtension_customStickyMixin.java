// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.api.BlockPistonBehaviourInterface;

import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.extensions.IBlockExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes {@code BlockState#isStickyBlock} / {@code Block#canStickTo} see chains as sticky.
 *
 * <p>NeoForge routes vanilla stickiness through {@code IBlockExtension#isStickyBlock}, so the
 * chain block's {@link BlockPistonBehaviourInterface#isSticky} answer has to be injected into
 * that default method; the human-visible slime/honey answer is unchanged when the rule is off
 * because the chain implementation then returns {@code false}.</p>
 */
@Mixin(IBlockExtension.class)
public interface IBlockExtension_customStickyMixin {

    @Inject(method = "isStickyBlock", cancellable = true, at = @At("HEAD"))
    private static void neoforgeCarpet$chainStoneSticky(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.getBlock() instanceof BlockPistonBehaviourInterface behaviourInterface) {
            cir.setReturnValue(behaviourInterface.isSticky(state));
        }
    }
}
