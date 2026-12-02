// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ctrlQCraftingFix: ctrl+Q over the crafting result slot dumps the whole stacked result instead of
 * the vanilla single item per click.
 *
 * <p>{@code scarpet/AbstractContainerMenu_scarpetMixin} targets the same class for Scarpet; separate
 * mixin classes on one target are fine.</p>
 */
@Mixin(AbstractContainerMenu.class)
public abstract class AbstractContainerMenu_ctrlQCraftingMixin {
    @Shadow
    public abstract void clicked(int slotId, int button, ClickType clickType, Player player);

    @Shadow
    public abstract void broadcastChanges();

    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Shadow
    protected abstract void resetQuickCraft();

    @Shadow
    public abstract ItemStack getCarried();

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void carpet$craftThrowAll(int slotId, int clickData, ClickType clickType, Player player, CallbackInfo ci) {
        if (clickType != ClickType.THROW
                || !CarpetSettings.ctrlQCraftingFix.value()
                || !this.getCarried().isEmpty()
                || slotId < 0
                || slotId >= this.slots.size()) {
            return;
        }
        Slot slot = this.slots.get(slotId);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return;
        }
        if (slotId == 0 && clickData == 1) {
            Item craftedItem = slot.getItem().getItem();
            while (slot.hasItem() && slot.getItem().getItem() == craftedItem) {
                this.clicked(slotId, 0, ClickType.THROW, player);
            }
            this.broadcastChanges();
            this.resetQuickCraft();
            ci.cancel();
        }
    }
}
