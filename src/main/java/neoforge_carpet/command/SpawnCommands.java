// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.commands.SpawnReporterLite;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Read-only {@code /spawn} commands. Tracking, tests, rates and mocking belong to the
 * tracking implementation (Codex) and are deliberately not registered here.
 */
public final class SpawnCommands {
    private SpawnCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("spawn")
                .requires(SpawnCommands::canUseSpawnCommand)
                .then(literal("list")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> listSpawns(context.getSource(),
                                        BlockPosArgument.getSpawnablePos(context, "pos")))))
                .then(literal("mobcaps")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .executes(context -> mobcaps(context.getSource(), context.getSource().getLevel()))
                        .then(argument("dimension", DimensionArgument.dimension())
                                .executes(context -> mobcaps(context.getSource(),
                                        DimensionArgument.getDimension(context, "dimension")))))
                .then(literal("entities")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .executes(context -> entities(context.getSource(),
                                context.getSource().getLevel()))));
    }

    private static boolean canUseSpawnCommand(CommandSourceStack source) {
        return CarpetSettings.permits(source, CarpetSettings.commandSpawn.value());
    }

    private static int listSpawns(CommandSourceStack source, BlockPos pos) {
        send(source, SpawnReporterLite.report(pos, source.getLevel(), CarpetLanguage.forSource(source)));
        return 1;
    }

    private static int mobcaps(CommandSourceStack source, ServerLevel level) {
        send(source, SpawnReporterLite.mobcaps(level, CarpetLanguage.forSource(source)));
        return 1;
    }

    private static int entities(CommandSourceStack source, ServerLevel level) {
        send(source, SpawnReporterLite.loadedEntities(level, CarpetLanguage.forSource(source)));
        return 1;
    }

    static void send(CommandSourceStack source, List<Component> lines) {
        for (Component line : lines) {
            source.sendSuccess(() -> line, false);
        }
    }
}
