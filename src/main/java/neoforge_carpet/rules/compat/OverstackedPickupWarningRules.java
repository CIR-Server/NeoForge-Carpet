package neoforge_carpet.rules.compat;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.network.ClientVersionTracker;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scans a player's inventory after inventory changes. Players without a
 * compatible client are warned once when an overstacked stack appears.
 */
public final class OverstackedPickupWarningRules {
    private static final long WARNING_COOLDOWN_MS = 30_000L;
    private static final Map<UUID, String> LAST_OVERSTACK = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_WARNING = new ConcurrentHashMap<>();

    private OverstackedPickupWarningRules() {
    }

    public static void clearWarnings(UUID player) {
        LAST_OVERSTACK.remove(player);
        LAST_WARNING.remove(player);
    }

    public static void clearAllWarnings() {
        LAST_OVERSTACK.clear();
        LAST_WARNING.clear();
    }

    public static void check(ServerPlayer player) {
        var status = ClientVersionTracker.status(player);
        if (status.compatible() || status == ClientVersionTracker.Status.WAITING) {
            LAST_OVERSTACK.remove(player.getUUID());
            return;
        }
        String signature = null;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isOverstacked(stack)) {
                signature = slot + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem())
                        + ":" + stack.getCount();
                break;
            }
        }
        if (signature == null) {
            LAST_OVERSTACK.remove(player.getUUID());
            return;
        }
        if (signature.equals(LAST_OVERSTACK.get(player.getUUID()))) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = LAST_WARNING.get(player.getUUID());
        if (last != null && now - last < WARNING_COOLDOWN_MS) {
            return;
        }
        LAST_OVERSTACK.put(player.getUUID(), signature);
        LAST_WARNING.put(player.getUUID(), now);
        ItemStack stack = player.getInventory().getItem(Integer.parseInt(signature.substring(0, signature.indexOf(':'))));
        player.sendSystemMessage(CarpetLanguage.forPlayer(player)
                .text("rules.overstacked_pickup_warning", stack.getHoverName(), stack.getCount())
                .withStyle(ChatFormatting.RED));
    }

    private static boolean isOverstacked(ItemStack stack) {
        if (stack.isEmpty() || stack.getCount() <= stack.getItem().getDefaultMaxStackSize()) {
            return false;
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if (path.endsWith("_shulker_box")) {
            return !CarpetSettings.stackableShulkerBoxes.value().equals("false");
        }
        if (stack.is(Items.EGG)) {
            return CarpetSettings.compressedEggs.value() && stack.getCount() > 16;
        }
        return true;
    }
}
