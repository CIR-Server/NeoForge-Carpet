// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.blockB;

import neoforge_carpet.helpers.BlockRotator;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * rotatorBlock: a cactus inside a dispenser rotates the block in front of it.
 *
 * <p>Upstream only swaps the returned behaviour for cactus and lets the behaviour check the rule,
 * which also shadows any other mod's cactus behaviour while the rule is off. This port checks the
 * rule at the injection point instead, so the vanilla (or another mod's) behaviour is untouched
 * while {@code rotatorBlock} is off.</p>
 */
@Mixin(DispenserBlock.class)
public abstract class DispenserBlock_rotatorBlockMixin {
    @Inject(method = "getDispenseMethod", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$cactusRotator(Level level, ItemStack stack,
                                              CallbackInfoReturnable<DispenseItemBehavior> cir) {
        if (CarpetSettings.rotatorBlock.value() && stack.getItem() == Items.CACTUS) {
            cir.setReturnValue(new BlockRotator.CactusDispenserBehaviour());
        }
    }
}
