package neoforge_carpet.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.UUID;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class ServerOwnerCommands {
    private static final String SET_OWNER_COMMAND = "carpet serverOwner";
    private static final ThreadLocal<CommandSourceStack> CONSOLE_SOURCE = new ThreadLocal<>();

    private ServerOwnerCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> setOwner() {
        return literal("serverOwner")
                .executes(context -> setOwner(context.getSource(), ""))
                .then(argument("player", StringArgumentType.greedyString())
                        .executes(context -> setOwner(context.getSource(),
                                StringArgumentType.getString(context, "player"))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> query() {
        return literal("owner").executes(context -> {
            CommandSourceStack source = context.getSource();
            String name = ServerOwner.get(source.getServer()).name(source.getServer());
            CarpetLanguage language = CarpetLanguage.forSource(source);
            return CarpetCommands.reply(source, name == null
                    ? language.text("owner.unset")
                    : language.text("owner.current", name));
        });
    }

    public static void runConsoleInput(CommandSourceStack source, String input, Runnable command) {
        String normalized = input.strip();
        if (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        if (source.source != source.getServer() || source.getEntity() != null
                || !(normalized.equals(SET_OWNER_COMMAND) || normalized.startsWith(SET_OWNER_COMMAND + " "))) {
            command.run();
            return;
        }

        // Retain the provenance of this direct console entry during parsing and execution.
        CommandSourceStack previous = CONSOLE_SOURCE.get();
        CONSOLE_SOURCE.set(source);
        try {
            command.run();
        } finally {
            if (previous == null) {
                CONSOLE_SOURCE.remove();
            } else {
                CONSOLE_SOURCE.set(previous);
            }
        }
    }

    private static int setOwner(CommandSourceStack source, String input) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (CONSOLE_SOURCE.get() != source || source.source != source.getServer() || source.getEntity() != null) {
            source.sendFailure(language.text("owner.console_only"));
            return 0;
        }

        String name = input.strip();
        if (name.isEmpty() || name.startsWith("@") || name.chars().anyMatch(Character::isWhitespace)) {
            source.sendFailure(language.text("owner.usage"));
            return 0;
        }
        MinecraftServer server = source.getServer();
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        GameProfile profile = online == null ? null : online.getGameProfile();
        var profileCache = server.getProfileCache();
        if (profile == null && profileCache != null) {
            profile = profileCache.get(name).orElse(null);
        }
        if (profile == null || profile.getId() == null || (online != null && !ServerOwner.isRealPlayer(online))) {
            source.sendFailure(language.text("owner.unknown_player", name));
            return 0;
        }

        UUID previous = ServerOwner.get(server).replace(profile);
        UUID current = profile.getId();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerOwner.isRealPlayer(player)) {
                continue;
            }
            if (player.getUUID().equals(previous) || player.getUUID().equals(current)) {
                server.getCommands().sendCommands(player);
            }
            player.sendSystemMessage(CarpetLanguage.forPlayer(player).text("owner.assigned", profile.getName()));
        }
        return CarpetCommands.reply(source, language.text("owner.assigned", profile.getName()));
    }
}
