package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.r1.R1InteractionRules;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.commands.arguments.blocks.BlockPredicateArgument;
import net.minecraft.commands.arguments.blocks.BlockStateArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Clearable;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

// Shape formulas and command syntax adapted from Fabric Carpet 1.4.147 (see NOTICE.md).
final class DrawCommands {
    private DrawCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext buildContext) {
        var root = literal("draw").requires(source -> source.hasPermission(2)
                && CarpetSettings.allows(source, CarpetSettings.commandDraw));
        for (Shape shape : Shape.values()) {
            var radius = argument("radius", IntegerArgumentType.integer(1));
            if (!shape.stacked) {
                radius.then(material(shape, buildContext));
            } else {
                var height = argument("height", IntegerArgumentType.integer(1));
                var orientation = argument("orientation", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("x", "y", "z"), builder))
                        .then(material(shape, buildContext));
                if (shape.tapered()) {
                    height.then(argument("pointing", StringArgumentType.word())
                            .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("up", "down"), builder))
                            .then(orientation));
                } else {
                    height.then(orientation);
                }
                radius.then(height);
            }
            root.then(literal(shape.name().toLowerCase(Locale.ROOT))
                    .then(argument("center", BlockPosArgument.blockPos()).then(radius)));
        }
        dispatcher.register(root);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, BlockInput> material(Shape shape,
                                                                                    CommandBuildContext buildContext) {
        return argument("block", BlockStateArgument.block(buildContext)).executes(context -> draw(context, shape, null))
                .then(literal("replace").then(argument("filter", BlockPredicateArgument.blockPredicate(buildContext))
                        .executes(context -> draw(context, shape, BlockPredicateArgument.getBlockPredicate(context, "filter")))));
    }

    private static int draw(CommandContext<CommandSourceStack> context, Shape shape, Predicate<BlockInWorld> replace)
            throws CommandSyntaxException {
        var source = context.getSource();
        var level = source.getLevel();
        var language = CarpetLanguage.forSource(source);
        BlockPos center = BlockPosArgument.getSpawnablePos(context, "center");
        int radius = IntegerArgumentType.getInteger(context, "radius");
        int height = shape.stacked ? IntegerArgumentType.getInteger(context, "height") : 0;
        String axis = shape.stacked ? StringArgumentType.getString(context, "orientation").toLowerCase(Locale.ROOT) : "y";
        String point = shape.tapered() ? StringArgumentType.getString(context, "pointing").toLowerCase(Locale.ROOT) : "up";
        if ((!axis.equals("x") && !axis.equals("y") && !axis.equals("z"))
                || (!point.equals("up") && !point.equals("down"))) {
            source.sendFailure(language.text("commands.draw.orientation"));
            return 0;
        }
        long width = 2L * radius + 1;
        long layers = shape.stacked ? height : width;
        int limit = level.getGameRules().getInt(GameRules.RULE_COMMAND_MODIFICATION_BLOCK_LIMIT);
        if (width > limit || layers > limit || width * width > limit / layers) {
            source.sendFailure(language.text("commands.draw.limit", limit));
            return 0;
        }
        List<BlockPos> positions = new ArrayList<>();
        int low = shape.stacked ? 0 : -radius;
        int high = shape.stacked ? height - 1 : radius;
        for (int layer = low; layer <= high; layer++) {
            int baseRadius = radius;
            if (shape.tapered()) {
                int offset = radius * layer / height;
                baseRadius = point.equals("up") ? radius - offset - 1 : offset;
            }
            for (int a = -baseRadius; a <= baseRadius; a++) {
                for (int b = -baseRadius; b <= baseRadius; b++) {
                    if (!shape.contains(a, b, layer, baseRadius)) {
                        continue;
                    }
                    BlockPos pos = switch (axis) {
                        case "x" -> center.offset(layer, a, b);
                        case "z" -> center.offset(a, b, layer);
                        default -> center.offset(a, layer, b);
                    };
                    if (!level.isInWorldBounds(pos) || !level.isLoaded(pos)) {
                        source.sendFailure(language.text("commands.draw.unavailable"));
                        return 0;
                    }
                    positions.add(pos);
                }
            }
        }

        var block = BlockStateArgument.getBlock(context, "block");
        boolean sendUpdates = CarpetSettings.fillUpdates.value() && !R1InteractionRules.fillSkipUpdates();
        boolean previous = R1InteractionRules.beginFillSkipUpdates(!sendUpdates);
        int affected = 0;
        List<BlockPos> updated = new ArrayList<>();
        try {
            for (BlockPos pos : positions) {
                if (replace != null && !replace.test(new BlockInWorld(level, pos, false))) {
                    continue;
                }
                Clearable.tryClear(level.getBlockEntity(pos));
                if (block.place(level, pos, Block.UPDATE_CLIENTS)) {
                    affected++;
                    if (sendUpdates) {
                        updated.add(pos);
                    }
                }
            }
        } finally {
            R1InteractionRules.endFillSkipUpdates(previous);
        }
        for (BlockPos pos : updated) {
            level.blockUpdated(pos, level.getBlockState(pos).getBlock());
        }
        CarpetCommands.reply(source, language.text("commands.draw.result", affected));
        return affected;
    }

    private enum Shape {
        SPHERE(false), BALL(false), DIAMOND(false), PYRAMID(true), CONE(true), CYLINDER(true), CUBOID(true);

        final boolean stacked;

        Shape(boolean stacked) {
            this.stacked = stacked;
        }

        boolean tapered() {
            return this == PYRAMID || this == CONE;
        }

        boolean contains(int a, int b, int layer, int radius) {
            long disk = (long) a * a + (long) b * b;
            long distance = disk + (long) layer * layer;
            double edge = (radius + .5) * (radius + .5);
            return switch (this) {
                case PYRAMID, CUBOID -> true;
                case CONE -> disk <= (long) radius * radius;
                case CYLINDER -> disk <= edge;
                case DIAMOND -> Math.abs(a) + Math.abs(b) + Math.abs(layer) == radius - 1;
                case BALL -> distance <= edge;
                case SPHERE -> distance <= edge
                        && distance + 2L * Math.max(Math.abs(layer), Math.max(Math.abs(a), Math.abs(b))) + 1 > edge;
            };
        }
    }
}
