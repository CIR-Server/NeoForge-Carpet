// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLEnvironment;

import static net.minecraft.commands.Commands.literal;

/**
 * Development-only rule dump ({@code /testcarpet dump}).
 *
 * <p>NeoForge marks dev launches with {@code FMLEnvironment.production == false}; the
 * command is not registered at all in a production install, matching Carpet's dev-only
 * test commands.</p>
 */
public final class TestCarpetCommand {
    private TestCarpetCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        if (FMLEnvironment.production) {
            return;
        }
        dispatcher.register(literal("testcarpet")
                .requires(source -> source.hasPermission(4))
                .then(literal("dump")
                        .executes(TestCarpetCommand::dump)));
    }

    private static int dump(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        CarpetLanguage language = CarpetLanguage.forSource(source);
        int count = CarpetSettings.rules().size();
        Component header = language.text("commands.testcarpet.dump_header", Integer.toString(count));
        source.sendSuccess(() -> header, false);
        NeoForgeCarpet.LOGGER.info("Carpet rule dump ({} rules):", count);
        for (Setting<?> rule : CarpetSettings.rules()) {
            Component line = language.text("commands.testcarpet.dump_line",
                    rule.name, rule.asString(), rule.formattedDefault(), String.join(", ", rule.categories));
            source.sendSuccess(() -> line, false);
            NeoForgeCarpet.LOGGER.info("  {} = {} (default: {}) [{}]",
                    rule.name, rule.asString(), rule.formattedDefault(), String.join(", ", rule.categories));
        }
        Component footer = language.text("commands.testcarpet.dump_footer", Integer.toString(count));
        source.sendSuccess(() -> footer, false);
        return count;
    }
}
