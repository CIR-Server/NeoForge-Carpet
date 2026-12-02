// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.commands.BlockInfoLite;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Port of Carpet's {@code InfoCommand}: block information with an optional regexp grep. */
public final class InfoCommands {
    private InfoCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("info")
                .requires(source -> CarpetSettings.permits(source, CarpetSettings.commandInfo.value()))
                .then(literal("block")
                        .then(argument("block position", BlockPosArgument.blockPos())
                                .executes(context -> infoBlock(context.getSource(),
                                        BlockPosArgument.getSpawnablePos(context, "block position"), null))
                                .then(literal("grep")
                                        .then(argument("regexp", greedyString())
                                                .executes(context -> infoBlock(context.getSource(),
                                                        BlockPosArgument.getSpawnablePos(context, "block position"),
                                                        getString(context, "regexp"))))))));
    }

    static void printBlock(List<Component> messages, CommandSourceStack source, String grep) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        source.sendSuccess(Component::empty, false);
        if (grep != null) {
            Pattern pattern;
            try {
                pattern = Pattern.compile(grep);
            } catch (PatternSyntaxException exception) {
                source.sendFailure(language.text("commands.info.invalid_regexp", exception.getDescription()));
                return;
            }
            source.sendSuccess(messages::getFirst, false);
            for (int i = 1; i < messages.size(); i++) {
                Component line = messages.get(i);
                Matcher matcher = pattern.matcher(line.getString());
                if (matcher.find()) {
                    source.sendSuccess(() -> line, false);
                }
            }
        } else {
            for (Component line : messages) {
                source.sendSuccess(() -> line, false);
            }
        }
    }

    private static int infoBlock(CommandSourceStack source, BlockPos pos, String grep) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!source.hasPermission(Commands.LEVEL_GAMEMASTERS)) {
            if (!source.getLevel().hasChunkAt(pos)) {
                source.sendFailure(language.text("commands.info.chunk_not_loaded"));
                return 0;
            }
            if (!source.getLevel().isInWorldBounds(pos)) {
                source.sendFailure(language.text("commands.info.outside_world_bounds"));
                return 0;
            }
        }
        printBlock(BlockInfoLite.blockInfo(pos, source.getLevel(), language), source, grep);
        return 1;
    }
}
