package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import static neoforge_carpet.command.CarpetCommands.commandLink;
import static neoforge_carpet.command.CarpetCommands.menuLink;
import static neoforge_carpet.command.CarpetCommands.reply;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

final class LanguageCommands {
    private LanguageCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("language")
                .executes(context -> menu(context.getSource()))
                .then(argument("locale", StringArgumentType.word())
                        .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(CarpetLanguage.options(), suggestions))
                        .executes(context -> select(context.getSource(), context.getSource().getPlayerOrException(),
                                StringArgumentType.getString(context, "locale")))));
    }

    private static int menu(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (player == null) {
            return reply(source, language.text("language.console", language.name()));
        }
        String status = CarpetLanguage.preference(player) == null ? "language.following" : "language.selected";
        MutableComponent message = language.text(status, language.name())
                .append("  ").append(menuLink(language, "language.auto", "/language auto"));
        for (CarpetLanguage option : CarpetLanguage.supported()) {
            message.append("  ").append(commandLink("[" + option.name() + "]", "/language " + option.code()));
        }
        return reply(source, message);
    }

    private static int select(CommandSourceStack source, ServerPlayer player, String code) {
        CarpetLanguage selected = CarpetLanguage.byCode(code);
        if (selected == null && !CarpetLanguage.AUTO.equalsIgnoreCase(code)) {
            source.sendFailure(CarpetLanguage.forPlayer(player).text("language.unsupported", code));
            return 0;
        }
        CarpetLanguage.setPreference(player, selected);
        MetricsHud.refresh(player);
        return menu(source);
    }
}
