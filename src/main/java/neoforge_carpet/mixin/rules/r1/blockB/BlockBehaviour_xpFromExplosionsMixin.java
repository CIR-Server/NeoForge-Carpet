// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.blockB;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * xpFromExplosions: any explosion drops the experience a block would have dropped when mined.
 *
 * <p>The rule only flips the {@code wasDestroyedByPlayer} argument of
 * {@code BlockState#spawnAfterBreak} inside vanilla's default {@code onExplosionHit}, which is
 * exactly what upstream does; damages, knockback and drops are untouched.</p>
 */
@Mixin(BlockBehaviour.class)
public abstract class BlockBehaviour_xpFromExplosionsMixin {
    @Redirect(method = "onExplosionHit", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;spawnAfterBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Z)V"
    ))
    private void neoforgeCarpet$spawnXpAfterExplosion(BlockState state, ServerLevel level, BlockPos pos,
                                                      ItemStack tool, boolean wasDestroyedByPlayer) {
        state.spawnAfterBreak(level, pos, tool, wasDestroyedByPlayer || CarpetSettings.xpFromExplosions.value());
    }
}
