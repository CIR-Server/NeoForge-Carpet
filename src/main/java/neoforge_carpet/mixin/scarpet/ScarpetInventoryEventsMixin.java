package neoforge_carpet.mixin.scarpet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import static neoforge_carpet.script.CarpetEventServer.Event.PLAYER_PICKS_UP_ITEM;

/**
 * Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * Inventory#add is shared by every player, so fake player pickups are reported too.
 */
@Mixin(Inventory.class)
public abstract class ScarpetInventoryEventsMixin {
    @Shadow @Final public Player player;

    @Redirect(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;add(ILnet/minecraft/world/item/ItemStack;)Z"
    ))
    private boolean neoforgeCarpet$picksUpItem(Inventory inventory, int slot, ItemStack stack) {
        if (!PLAYER_PICKS_UP_ITEM.isNeeded() || !(player instanceof ServerPlayer serverPlayer)) {
            return inventory.add(-1, stack);
        }
        int count = stack.getCount();
        ItemStack previous = stack.copy();
        boolean result = inventory.add(-1, stack);
        // add() returns false when only part of a large stack fits, so compare counts instead.
        if (count != stack.getCount()) {
            ItemStack added = previous.copyWithCount(count - stack.getCount());
            PLAYER_PICKS_UP_ITEM.onItemAction(serverPlayer, null, added);
        }
        return result;
    }
}
