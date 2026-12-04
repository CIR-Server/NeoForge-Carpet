package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.PerimeterScans;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.arguments.ResourceArgument.getSummonableEntityType;
import static net.minecraft.commands.arguments.ResourceArgument.resource;

// Command syntax from Carpet's PerimeterInfoCommand (see NOTICE.md).
final class PerimeterCommands {
    private PerimeterCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        dispatcher.register(literal("perimeterinfo")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandPerimeterInfo))
                .executes(context -> scan(context.getSource(), BlockPos.containing(context.getSource().getPosition()), null))
                .then(argument("center", BlockPosArgument.blockPos())
                        .executes(context -> scan(context.getSource(), BlockPosArgument.getSpawnablePos(context, "center"), null))
                        .then(argument("mob", resource(buildContext, Registries.ENTITY_TYPE))
                                .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                                .executes(context -> scan(context.getSource(), BlockPosArgument.getSpawnablePos(context, "center"),
                                        getSummonableEntityType(context, "mob").value())))));
    }

    private static int scan(CommandSourceStack source, BlockPos center, EntityType<?> type) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (PerimeterScans.isRunning()) {
            source.sendFailure(language.text("perimeter.busy"));
            return 0;
        }
        Mob probe = null;
        if (type != null) {
            if (!(type.create(source.getLevel()) instanceof Mob mob)) {
                source.sendFailure(language.text("perimeter.mob_required"));
                return 0;
            }
            probe = mob;
        }
        PerimeterScans.start(source, center, probe);
        return CarpetCommands.reply(source, language.text("perimeter.started", center.toShortString()));
    }
}
