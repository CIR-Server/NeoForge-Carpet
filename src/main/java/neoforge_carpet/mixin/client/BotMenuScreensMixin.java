package neoforge_carpet.mixin.client;

import neoforge_carpet.client.BotEquipmentMenuView;
import neoforge_carpet.client.BotInventoryScreen;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.BotInventoryPage;
import neoforge_carpet.player.BotInventoryUi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(MenuScreens.class)
abstract class BotMenuScreensMixin {
    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void neoforgeCarpet$openBotInventory(MenuType<?> type, Minecraft game, int id,
                                                        Component title, CallbackInfo ci) {
        if (game.player == null || game.getConnection() == null || !game.getConnection().hasChannel(BotInventoryUi.TYPE)
                || !(title.getContents() instanceof TranslatableContents contents)) {
            return;
        }
        for (BotInventoryPage page : BotInventoryPage.values()) {
            if (type == page.menuType() && page.wireTitleKey().equals(contents.getKey())) {
                var inventory = game.player.getInventory();
                Object[] args = contents.getArgs();
                CarpetLanguage language = args.length > 1 && args[1] instanceof String code ? CarpetLanguage.byCode(code) : null;
                if (language == null) language = CarpetLanguage.byCode("en_us");
                List<String> curios = page == BotInventoryPage.EQUIPMENT ? neoforgeCarpet$curios(args) : List.of();
                ChestMenu menu = page == BotInventoryPage.EQUIPMENT
                        ? new BotEquipmentMenuView(id, inventory, curios) : page.menuType().create(id, inventory);
                game.player.containerMenu = menu;
                if (page == BotInventoryPage.BAG) {
                    game.setScreen(new BotInventoryScreen(menu, inventory, title, page, language, 0, 1, List.of()));
                } else {
                    game.setScreen(new BotInventoryScreen.Protected(menu, inventory, title, page, language,
                            neoforgeCarpet$number(args, 2, 0), neoforgeCarpet$number(args, 3, 1),
                            curios));
                }
                ci.cancel();
                return;
            }
        }
    }

    private static List<String> neoforgeCarpet$curios(Object[] args) {
        List<String> names = new ArrayList<>();
        for (int i = 4; i < args.length && names.size() < BotInventoryPage.CURIO_SLOTS_PER_PAGE; i++) {
            if (args[i] instanceof String name) {
                names.add(name);
            }
        }
        return names;
    }

    private static int neoforgeCarpet$number(Object[] args, int index, int fallback) {
        if (index < args.length && args[index] instanceof String value) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }
}

