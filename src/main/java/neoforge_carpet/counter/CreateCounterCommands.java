package neoforge_carpet.counter;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;

public final class CreateCounterCommands {
    private CreateCounterCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> create() {
        return literal("create").executes(context -> list(context.getSource()))
                .then(argument("position", BlockPosArgument.blockPos())
                        .executes(context -> report(context.getSource(), BlockPosArgument.getBlockPos(context, "position"), false))
                        .then(literal("realtime")
                                .executes(context -> report(context.getSource(), BlockPosArgument.getBlockPos(context, "position"), true)))
                        .then(literal("add").requires(source -> source.hasPermission(2))
                                .executes(context -> add(context.getSource(), BlockPosArgument.getBlockPos(context, "position"))))
                        .then(literal("remove").requires(source -> source.hasPermission(2))
                                .executes(context -> remove(context.getSource(), BlockPosArgument.getBlockPos(context, "position"))))
                        .then(literal("reset").requires(source -> source.hasPermission(2))
                                .executes(context -> reset(context.getSource(), BlockPosArgument.getBlockPos(context, "position")))));
    }

    public static int list(CommandSourceStack source) {
        if (!checkAvailable(source)) {
            return 0;
        }
        var language = CarpetLanguage.forSource(source);
        var dimension = source.getLevel().dimension();
        var counters = CreateTransferCounters.get(source.getServer()).points().entrySet().stream()
                .filter(entry -> entry.getKey().dimension().equals(dimension))
                .sorted(java.util.Comparator.comparing(entry -> entry.getKey().pos())).toList();
        tell(source, language.text("counter.create_list", dimension.location().toString(), counters.size()));
        for (var counter : counters) {
            for (Component line : counter.getValue().format(source.getServer(), false, language, true)) {
                tell(source, line);
            }
        }
        showPaused(source, language);
        return counters.size();
    }

    private static int report(CommandSourceStack source, BlockPos pos, boolean realtime) {
        if (!checkAvailable(source)) {
            return 0;
        }
        var language = CarpetLanguage.forSource(source);
        var counter = CreateTransferCounters.get(source.getServer()).points().get(point(source, pos));
        if (counter == null) {
            return fail(source, "counter.create_none", pos.toShortString());
        }
        for (Component line : counter.format(source.getServer(), realtime, language, true)) {
            tell(source, line);
        }
        showPaused(source, language);
        return 1;
    }

    private static int add(CommandSourceStack source, BlockPos pos) {
        if (!checkAvailable(source)) {
            return 0;
        }
        var level = source.getLevel();
        if (!level.hasChunkAt(pos) || !CreateTransferCounters.supports(level.getBlockState(pos))) {
            return fail(source, "counter.create_invalid_device", pos.toShortString());
        }
        if (!CreateTransferCounters.get(source.getServer()).addPoint(source.getServer(), point(source, pos))) {
            return fail(source, "counter.create_already_added", pos.toShortString());
        }
        var language = CarpetLanguage.forSource(source);
        tell(source, language.text("counter.create_added", pos.toShortString()));
        showPaused(source, language);
        return 1;
    }

    private static int remove(CommandSourceStack source, BlockPos pos) {
        if (!checkAvailable(source)) {
            return 0;
        }
        if (!CreateTransferCounters.get(source.getServer()).removePoint(point(source, pos))) {
            return fail(source, "counter.create_none", pos.toShortString());
        }
        tell(source, CarpetLanguage.forSource(source).text("counter.create_removed", pos.toShortString()));
        return 1;
    }

    private static int reset(CommandSourceStack source, BlockPos pos) {
        if (!checkAvailable(source)) {
            return 0;
        }
        var counter = CreateTransferCounters.get(source.getServer()).points().get(point(source, pos));
        if (counter == null) {
            return fail(source, "counter.create_none", pos.toShortString());
        }
        counter.reset(source.getServer());
        tell(source, CarpetLanguage.forSource(source).text("counter.create_reset", pos.toShortString()));
        return 1;
    }

    private static GlobalPos point(CommandSourceStack source, BlockPos pos) {
        return GlobalPos.of(source.getLevel().dimension(), pos);
    }

    private static boolean checkAvailable(CommandSourceStack source) {
        if (ModList.get().isLoaded("create")) {
            return true;
        }
        fail(source, "rules.create_required");
        return false;
    }

    private static void showPaused(CommandSourceStack source, CarpetLanguage language) {
        if (!CarpetSettings.createTransferCounters.value()) {
            tell(source, language.text("counter.create_disabled"));
        }
    }

    private static int fail(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(CarpetLanguage.forSource(source).text(key, args));
        return 0;
    }

    private static void tell(CommandSourceStack source, Component component) {
        source.sendSuccess(() -> component, false);
    }
}
