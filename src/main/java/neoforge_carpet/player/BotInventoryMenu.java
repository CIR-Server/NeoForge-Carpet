package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

import static neoforge_carpet.player.BotInventoryPage.*;

public final class BotInventoryMenu extends AbstractContainerMenu {
    private final ServerPlayer viewer;
    private final CarpetPlayer bot;
    private final BotInventoryPage page;
    private final int storageSlots;
    private final CurioPage curios;
    private boolean staleEquipment;

    public static int open(ServerPlayer viewer, CarpetPlayer bot) {
        return open(viewer, bot, BAG, 0, false) ? 1 : 0;
    }

    static boolean openOnInteract(ServerPlayer viewer, CarpetPlayer bot) {
        if (viewer.isShiftKeyDown() && allowsEnderChest(viewer)) {
            return openEnderChest(viewer, bot);
        }
        if (viewer.containerMenu instanceof BotInventoryMenu current && current.bot == bot && current.stillValid(viewer)) {
            return true;
        }
        return open(viewer, bot, BAG, 0, false);
    }

    private static boolean open(ServerPlayer viewer, CarpetPlayer bot, BotInventoryPage page, int curioPage,
                                boolean changingPage) {
        boolean supported = BotInventoryUi.supportedBy(viewer);
        if (!canOpen(viewer, bot) || (page != BAG && !supported)) {
            return false;
        }
        CurioPage curios = page == EQUIPMENT ? CurioPage.read(bot, curioPage) : CurioPage.EMPTY;
        CarpetLanguage language = CarpetLanguage.forPlayer(viewer);
        List<Object> arguments = new ArrayList<>(List.of(bot.getScoreboardName(), language.code()));
        if (page == EQUIPMENT) {
            arguments.add(Integer.toString(curios.index));
            arguments.add(Integer.toString(curios.total));
            for (CuriosEquipment.Accessory slot : curios.slots) {
                arguments.add(slot.name());
            }
        }
        // The wire title carries the page metadata and provides the title for a vanilla client.
        Component title = language.text(page.titleKey(), arguments.toArray());
        boolean opened = viewer.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return title;
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                return new BotInventoryMenu(id, inventory, viewer, bot, page, curios);
            }

            @Override
            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                // A page change replaces the screen. Closing it first returns mouse control to the game.
                return !changingPage;
            }
        }).isPresent();
        if (opened && !supported) {
            BotInventoryUi.showInstallHint(viewer, language);
        }
        return opened;
    }

    private static boolean canOpen(ServerPlayer viewer, CarpetPlayer bot) {
        return CarpetSettings.openFakePlayerInventory.value() && canAccess(viewer, bot);
    }

    private static boolean allowsEnderChest(ServerPlayer viewer) {
        return switch (CarpetSettings.openFakePlayerEnderChest.value()) {
            case "true" -> true;
            case "ender_chest" -> viewer.getMainHandItem().is(Items.ENDER_CHEST)
                    || viewer.getOffhandItem().is(Items.ENDER_CHEST);
            default -> false;
        };
    }

    private static boolean openEnderChest(ServerPlayer viewer, CarpetPlayer bot) {
        if (!canAccess(viewer, bot)) {
            return false;
        }
        if (viewer.containerMenu instanceof ChestMenu current && current.getContainer() == bot.getEnderChestInventory()
                && current.stillValid(viewer)) {
            return true;
        }
        Component title = CarpetLanguage.forPlayer(viewer).text("player.ender_chest_title", bot.getScoreboardName());
        return viewer.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                new ChestMenu(MenuType.GENERIC_9x3, id, inventory, bot.getEnderChestInventory(), 3) {
                    @Override
                    public boolean stillValid(Player player) {
                        return player == viewer && canAccess(viewer, bot) && allowsEnderChest(viewer)
                                && super.stillValid(player);
                    }
                }, title)).isPresent();
    }

    private static boolean canAccess(ServerPlayer viewer, CarpetPlayer bot) {
        return !(viewer instanceof CarpetPlayer) && !viewer.isSpectator()
                && bot.isAlive() && !bot.isRemoved()
                && viewer.server.getPlayerList().getPlayer(bot.getUUID()) == bot
                && NeoForgeCarpet.canUsePlayerCommands(viewer.createCommandSourceStack())
                && !bot.hasProtectedInventory();
    }

    private BotInventoryMenu(int id, Inventory viewerInventory, ServerPlayer viewer, CarpetPlayer bot,
                             BotInventoryPage page, CurioPage curios) {
        super(page.menuType(), id);
        this.viewer = viewer;
        this.bot = bot;
        this.page = page;
        this.curios = curios;
        storageSlots = page.storageSlots();
        SimpleContainer unused = page == BAG ? null : new SimpleContainer(storageSlots);
        for (int i = 0; i < storageSlots; i++) {
            if (page == BAG) {
                addSlot(new Slot(bot.getInventory(), (i + 9) % 36, 8 + i % 9 * 18, 18 + i / 9 * 18));
            } else {
                addSlot(equipmentSlot(unused, i));
            }
        }
        // Keep the slot order of the native chest protocol.
        int offset = page.inventoryOffset();
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(viewerInventory, 9 + row * 9 + col, 8 + col * 18, 103 + offset + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(viewerInventory, col, 8 + col * 18, 161 + offset));
        }
    }

    private Slot equipmentSlot(SimpleContainer unused, int index) {
        if (page == EQUIPMENT) {
            if (index < ARMOR_AND_OFFHAND_SLOTS) {
                int nativeIndex = index == ARMOR_AND_OFFHAND_SLOTS - 1
                        ? InventoryMenu.SHIELD_SLOT : InventoryMenu.ARMOR_SLOT_START + index;
                return new BotEquipmentSlot(bot.inventoryMenu.getSlot(nativeIndex), armorX(index), armorY(index), () -> true);
            }
            int curio = curioIndex(index);
            if (curio >= 0 && curio < curios.slots.size()) {
                CuriosEquipment.Accessory accessory = curios.slots.get(curio);
                int x = curioX(curio);
                int y = curioY(curio);
                return new BotEquipmentSlot(accessory.createSlot(bot, x, y), x, y, accessory::available);
            }
        }
        return new Slot(unused, index, 0, 0) {
            @Override
            public boolean isActive() {
                return false;
            }
        };
    }

    @Override
    public boolean stillValid(Player player) {
        return !staleEquipment && player == viewer && canOpen(viewer, bot);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (!stillValid(player) || page == ACTIONS) {
            return;
        }
        if (page == EQUIPMENT) {
            if ((curioIndex(slot) >= 0 || type == ClickType.QUICK_CRAFT) && !CuriosEquipment.isCurrent(bot, curios.slots)) {
                // Let the next player tick close the menu after the slot packet has finished.
                staleEquipment = true;
                return;
            }
            if (slot >= 0 && slot < storageSlots && !getSlot(slot).isActive()) {
                return;
            }
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return page == BAG || slot.index >= storageSlots;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (page != BAG || index < 0 || index >= slots.size() || !stillValid(player)) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (index < storageSlots) {
            if (!moveItemStackTo(stack, storageSlots, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, storageSlots, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!stillValid(player) || !BotInventoryUi.supportedBy(viewer)) {
            return false;
        }
        if (button >= BAG.ordinal() && button <= ACTIONS.ordinal()) {
            BotInventoryPage requested = BotInventoryPage.values()[button];
            return requested != page && changePage(requested, 0);
        }
        if (page == EQUIPMENT) {
            if (button == PREVIOUS_CURIOS || button == NEXT_CURIOS) {
                int index = curios.index + (button == NEXT_CURIOS ? 1 : -1);
                return index >= 0 && index < curios.total && changePage(EQUIPMENT, index);
            }
            if (button >= SHIFT_EQUIPMENT && button < SHIFT_EQUIPMENT + slots.size()) {
                return shiftEquipment(button - SHIFT_EQUIPMENT);
            }
        }
        return false;
    }

    private boolean shiftEquipment(int index) {
        Slot source = getSlot(index);
        if (!getCarried().isEmpty() || !source.isActive() || !source.hasItem() || !source.mayPickup(viewer)) {
            return false;
        }
        if (!CuriosEquipment.isCurrent(bot, curios.slots)) {
            staleEquipment = true;
            return false;
        }
        if (index < storageSlots) {
            ItemStack equipped = source.getItem();
            ItemStack remaining = equipped.copy();
            if (!moveItemStackTo(remaining, storageSlots, slots.size(), true)) {
                return false;
            }
            ItemStack removed = equipped.copyWithCount(equipped.getCount() - remaining.getCount());
            source.setByPlayer(remaining);
            source.onTake(viewer, removed);
            return true;
        }
        for (int armor = 0; armor < ARMOR_AND_OFFHAND_SLOTS - 1; armor++) {
            if (equipInto(source, getSlot(armor))) {
                return true;
            }
        }
        for (CuriosEquipment.Accessory accessory : CuriosEquipment.getSlots(bot)) {
            if (equipInto(source, accessory.createSlot(bot, 0, 0))) {
                return true;
            }
        }
        return false;
    }

    private boolean equipInto(Slot source, Slot destination) {
        ItemStack stack = source.getItem();
        if (!destination.isActive() || destination.hasItem() || !destination.mayPlace(stack)) {
            return false;
        }
        int amount = Math.min(stack.getCount(), destination.getMaxStackSize(stack));
        if (amount <= 0) {
            return false;
        }
        ItemStack equipped = stack.copyWithCount(amount);
        destination.setByPlayer(equipped);
        stack.shrink(amount);
        if (stack.isEmpty()) {
            source.setByPlayer(ItemStack.EMPTY);
        } else {
            source.setChanged();
        }
        source.onTake(viewer, equipped);
        return true;
    }

    private boolean changePage(BotInventoryPage requested, int index) {
        if (!getCarried().isEmpty()) {
            viewer.displayClientMessage(BotInventoryUi.textWithFallback("finish_transfer",
                    CarpetLanguage.forPlayer(viewer)), true);
            return false;
        }
        return open(viewer, bot, requested, index, true);
    }

    public boolean applyAction(ServerPlayer player, BotInventoryUi input) {
        if (page != ACTIONS || player.containerMenu != this || input.containerId() != containerId
                || !stillValid(player) || !BotInventoryUi.supportedBy(player)) {
            return false;
        }
        BotInventoryAction action = BotInventoryAction.byId(input.action());
        if (action == null || !action.apply(bot, input.ticks(), input.degrees())) {
            return false;
        }
        viewer.displayClientMessage(action.feedback(CarpetLanguage.forPlayer(viewer), bot), true);
        return true;
    }

    private record CurioPage(int index, int total, List<CuriosEquipment.Accessory> slots) {
        private static final CurioPage EMPTY = new CurioPage(0, 1, List.of());

        private static CurioPage read(CarpetPlayer bot, int index) {
            List<CuriosEquipment.Accessory> slots = CuriosEquipment.getSlots(bot);
            int total = Math.max(1, (slots.size() + CURIO_SLOTS_PER_PAGE - 1) / CURIO_SLOTS_PER_PAGE);
            int selected = Math.clamp(index, 0, total - 1);
            int start = selected * CURIO_SLOTS_PER_PAGE;
            return new CurioPage(selected, total,
                    slots.subList(start, Math.min(start + CURIO_SLOTS_PER_PAGE, slots.size())));
        }
    }
}

