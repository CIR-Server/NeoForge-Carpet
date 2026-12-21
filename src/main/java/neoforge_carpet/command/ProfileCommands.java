package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import neoforge_carpet.metrics.ServerProfiles;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

// Command forms and sampling range from Fabric Carpet 1.4.147 (see NOTICE.md).
final class ProfileCommands {
    private static final int DEFAULT_TICKS = 100;

    private ProfileCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("profile")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandProfile))
                .executes(context -> ServerProfiles.start(context.getSource(), DEFAULT_TICKS, ServerProfiles.Mode.HEALTH))
                .then(report("health", ServerProfiles.Mode.HEALTH))
                .then(report("entities", ServerProfiles.Mode.ENTITIES))
                .then(report("blockEntities", ServerProfiles.Mode.BLOCK_ENTITIES)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> report(String name, ServerProfiles.Mode mode) {
        return literal(name)
                .executes(context -> ServerProfiles.start(context.getSource(), DEFAULT_TICKS, mode))
                .then(argument("ticks", integer(20, 24000))
                        .executes(context -> ServerProfiles.start(context.getSource(), getInteger(context, "ticks"), mode)));
    }
}
