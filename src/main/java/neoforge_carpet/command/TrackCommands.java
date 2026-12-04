package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.VillagerTracking;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.arguments.ResourceArgument.getSummonableEntityType;
import static net.minecraft.commands.arguments.ResourceArgument.resource;

// Command modes from Fabric Carpet's MobAICommand and MobAI (see NOTICE.md).
final class TrackCommands {
    private TrackCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        var villager = argument("entity", resource(buildContext, Registries.ENTITY_TYPE))
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                        List.of("villager", "minecraft:villager"), builder))
                .then(literal("clear").executes(context -> {
                    requireVillager(context);
                    CommandSourceStack source = context.getSource();
                    VillagerTracking.clear(source.getServer());
                    return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("track.cleared"));
                }));
        for (VillagerTracking.Aspect aspect : VillagerTracking.Aspect.values()) {
            villager.then(literal(aspect.commandName()).executes(context -> start(context, aspect)));
        }
        dispatcher.register(literal("track")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandTrackAI))
                .executes(context -> CarpetCommands.reply(context.getSource(),
                        CarpetLanguage.forSource(context.getSource()).text("track.usage")))
                .then(villager));
    }

    private static int start(CommandContext<CommandSourceStack> context, VillagerTracking.Aspect aspect)
            throws CommandSyntaxException {
        requireVillager(context);
        CommandSourceStack source = context.getSource();
        VillagerTracking.start(source.getServer(), aspect);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("track.started", aspect.commandName()));
    }

    private static void requireVillager(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        if (getSummonableEntityType(context, "entity").value() != EntityType.VILLAGER) {
            throw new SimpleCommandExceptionType(CarpetLanguage.forSource(context.getSource())
                    .text("track.villager_only")).create();
        }
    }
}
