package neoforge_carpet.compat;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.neoforge.event.CommandEvent;

import java.util.Locale;
import java.util.Map;

/**
 * Permission gates for the vanilla commands requested by the server owner.
 * Other commands and nested roots (for example /execute ... run tp) are left
 * to their normal permission handling.
 */
public final class VanillaCommandPermissions {
    private static final Map<String, Setting<String>> COMMANDS = Map.of(
            "tp", CarpetSettings.commandTp,
            "tellraw", CarpetSettings.commandTellraw,
            "title", CarpetSettings.commandTitle,
            "say", CarpetSettings.commandSay,
            "playsound", CarpetSettings.commandPlaysound,
            "stopsound", CarpetSettings.commandStopsound
    );

    private VanillaCommandPermissions() {
    }

    public static void onCommand(CommandEvent event) {
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        String raw = event.getParseResults().getReader().getString().strip();
        if (raw.startsWith("/")) {
            raw = raw.substring(1);
        }
        int space = raw.indexOf(' ');
        String root = (space < 0 ? raw : raw.substring(0, space)).toLowerCase(Locale.ROOT);
        Setting<String> rule = COMMANDS.get(root);
        if (rule == null) {
            return;
        }
        if (rule == CarpetSettings.commandStopsound && rule.value().equals("self")) {
            if (source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player
                    && !source.hasPermission(2)) {
                String target = token(raw, 1);
                if (!("@s".equalsIgnoreCase(target) || player.getScoreboardName().equalsIgnoreCase(target))) {
                    event.setCanceled(true);
                    source.sendFailure(CarpetLanguage.forSource(source).text("rules.command_stopsound_self_only"));
                }
            }
            return;
        }
        if (CarpetSettings.permits(source, rule.value())) {
            return;
        }
        event.setCanceled(true);
        source.sendFailure(CarpetLanguage.forSource(source).text("rules.command_permission_denied", root));
    }

    private static String token(String raw, int index) {
        String[] parts = raw.split("\\s+");
        return index < parts.length ? parts[index] : "";
    }
}
