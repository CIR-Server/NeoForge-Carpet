package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import neoforge_carpet.compat.GantryBlocks;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * Keeps gantry shafts and Create scaffolding non-consuming when a contraption deployer places them.
 * Only the placement path is affected; drilling and contraption inventory collection are untouched.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour", remap = false)
abstract class CreateContraptionDeployerGantryMixin {
    @Unique
    private static final ThreadLocal<Map<Item, Integer>> neoforgeCarpet$before = new ThreadLocal<>();

    @Inject(method = "activate", at = @At("HEAD"), require = 0)
    private void neoforgeCarpet$snapshotGantryItems(MovementContext context, BlockPos position,
                                                    DeployerFakePlayer player, @Coerce Object mode,
                                                    CallbackInfo ci) {
        if (!CarpetSettings.createDeployerKeepsGantryScaffolding.value()
                || context.world.isClientSide) {
            return;
        }
        neoforgeCarpet$before.set(neoforgeCarpet$counts(player));
    }

    @Inject(method = "activate", at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$restoreGantryItems(MovementContext context, BlockPos position,
                                                   DeployerFakePlayer player, @Coerce Object mode,
                                                   CallbackInfo ci) {
        Map<Item, Integer> before = neoforgeCarpet$before.get();
        if (before == null) {
            return;
        }
        neoforgeCarpet$before.remove();
        if (!CarpetSettings.createDeployerKeepsGantryScaffolding.value()
                || context.world.isClientSide) {
            return;
        }
        Map<Item, Integer> after = neoforgeCarpet$counts(player);
        for (Map.Entry<Item, Integer> entry : before.entrySet()) {
            int newCount = after.getOrDefault(entry.getKey(), 0);
            if (newCount < entry.getValue()) {
                player.getInventory().placeItemBackInInventory(
                        new ItemStack(entry.getKey(), entry.getValue() - newCount));
            }
        }
    }

    @Unique
    private static Map<Item, Integer> neoforgeCarpet$counts(Player player) {
        Map<Item, Integer> counts = new HashMap<>();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && GantryBlocks.isProtected(Block.byItem(stack.getItem()).defaultBlockState())) {
                counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return counts;
    }
}
