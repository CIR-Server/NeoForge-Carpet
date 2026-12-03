package neoforge_carpet.player;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;

public enum BotInventoryPage {
    BAG("bag_title", MenuType.GENERIC_9x4, 4),
    EQUIPMENT("gear_title", MenuType.GENERIC_9x6, 6),
    ACTIONS("actions_title", MenuType.GENERIC_9x6, 6);

    public static final int CURIO_SLOTS_PER_PAGE = 18;
    public static final int PREVIOUS_CURIOS = 3;
    public static final int NEXT_CURIOS = 4;
    public static final int SHIFT_EQUIPMENT = 16;
    public static final int ARMOR_AND_OFFHAND_SLOTS = 5;
    private static final int ARMOR_COLUMN_X = 8;
    private static final int OFFHAND_COLUMN_X = 33;
    public static final int CURIO_COLUMN_X = 53;
    private final String titleKey;
    private final MenuType<ChestMenu> menuType;
    private final int rows;

    BotInventoryPage(String titleKey, MenuType<ChestMenu> menuType, int rows) {
        this.titleKey = titleKey;
        this.menuType = menuType;
        this.rows = rows;
    }

    String titleKey() {
        return "player." + titleKey;
    }

    public String wireTitleKey() {
        return "neoforge_carpet.server." + titleKey();
    }

    public Component clientTitle(Object botName) {
        return BotInventoryUi.text(titleKey, botName);
    }

    public MenuType<ChestMenu> menuType() {
        return menuType;
    }

    public int rows() {
        return rows;
    }

    public int storageSlots() {
        return rows * 9;
    }

    public int inventoryOffset() {
        return this == EQUIPMENT ? 0 : (rows - BAG.rows) * 18;
    }

    public static int armorX(int index) {
        return index == ARMOR_AND_OFFHAND_SLOTS - 1 ? OFFHAND_COLUMN_X : ARMOR_COLUMN_X;
    }

    public static int armorY(int index) {
        return 18 + Math.min(index, ARMOR_AND_OFFHAND_SLOTS - 2) * 18;
    }

    public static int curioMenuSlot(int index) {
        return 18 + index / 9 * 18 + index % 9;
    }

    public static int curioIndex(int menuSlot) {
        return switch (menuSlot / 9) {
            case 2 -> menuSlot - 18;
            case 4 -> menuSlot - 27;
            default -> -1;
        };
    }

    public static int curioX(int index) {
        return CURIO_COLUMN_X + index % 6 * 18;
    }

    public static int curioY(int index) {
        return 33 + index / 6 * 18;
    }
}
