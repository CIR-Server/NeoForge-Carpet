// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.commands.SpawnControls;
import neoforge_carpet.rules.commands.SpawnReporterLite;
import neoforge_carpet.rules.commands.SpawnTracking;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class SpawnCommands {
    private static final int DEFAULT_TEST_TICKS = 72000;
    private static final List<String> CATEGORY_NAMES = Arrays.stream(SpawnReporterLite.cachedMobCategories())
            .map(MobCategory::getName).toList();

    private SpawnCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("spawn")
                .requires(SpawnCommands::canUseSpawnCommand)
                .then(tracking())
                .then(test())
                .then(rates())
                .then(literal("mocking")
                        .then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> mocking(context.getSource(), BoolArgumentType.getBool(context, "enabled")))))
                .then(literal("list")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> listSpawns(context.getSource(),
                                        BlockPosArgument.getSpawnablePos(context, "pos")))))
                .then(literal("mobcaps")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .executes(context -> mobcaps(context.getSource(), context.getSource().getLevel()))
                        .then(literal("set")
                                .then(argument("hostileCap", integer(1, 1400))
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("70"), builder))
                                        .executes(context -> setMobcap(context.getSource(), getInteger(context, "hostileCap")))))
                        .then(argument("dimension", DimensionArgument.dimension())
                                .executes(context -> mobcaps(context.getSource(),
                                        DimensionArgument.getDimension(context, "dimension")))))
                .then(literal("entities")
                        .requires(SpawnCommands::canUseSpawnCommand)
                        .executes(context -> entities(context.getSource(), context.getSource().getLevel()))
                        .then(argument("category", StringArgumentType.string())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(CATEGORY_NAMES, builder))
                                .executes(context -> entitiesByCategory(context.getSource(),
                                        StringArgumentType.getString(context, "category"), false))
                                .then(literal("all")
                                        .executes(context -> entitiesByCategory(context.getSource(),
                                                StringArgumentType.getString(context, "category"), true))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tracking() {
        return literal("tracking")
                .executes(context -> reportTracking(context.getSource()))
                .then(literal("start")
                        .executes(context -> startTracking(context.getSource(), null))
                        .then(argument("from", BlockPosArgument.blockPos())
                                .then(argument("to", BlockPosArgument.blockPos())
                                        .executes(context -> startTracking(context.getSource(), BoundingBox.fromCorners(
                                                BlockPosArgument.getSpawnablePos(context, "from"),
                                                BlockPosArgument.getSpawnablePos(context, "to")))))))
                .then(literal("stop").executes(context -> stopTracking(context.getSource())))
                .then(argument("category", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(CATEGORY_NAMES, builder))
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            MobCategory category = category(source, StringArgumentType.getString(context, "category"));
                            send(source, SpawnTracking.recent(source.getLevel(), category, CarpetLanguage.forSource(source)));
                            return 1;
                        }));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> test() {
        return literal("test")
                .executes(context -> runTest(context.getSource(), DEFAULT_TEST_TICKS, null))
                .then(argument("ticks", integer(10))
                        .executes(context -> runTest(context.getSource(), getInteger(context, "ticks"), null))
                        .then(argument("counter", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(DyeColor.values()).map(DyeColor::getName), builder))
                                .executes(context -> runTest(context.getSource(), getInteger(context, "ticks"),
                                        StringArgumentType.getString(context, "counter")))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> rates() {
        return literal("rates")
                .executes(context -> listRates(context.getSource()))
                .then(literal("reset").executes(context -> {
                    SpawnControls.resetRates();
                    return CarpetCommands.reply(context.getSource(),
                            CarpetLanguage.forSource(context.getSource()).text("spawn_control.rates_reset"));
                }))
                .then(argument("category", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(CATEGORY_NAMES, builder))
                        .then(argument("rounds", integer(0))
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(List.of("0", "1"), builder))
                                .executes(context -> setRate(context.getSource(),
                                        StringArgumentType.getString(context, "category"), getInteger(context, "rounds")))));
    }

    private static int startTracking(CommandSourceStack source, BoundingBox area) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (SpawnTracking.isActive(source.getServer())) {
            source.sendFailure(language.text("spawn_tracking.already_active"));
            return 0;
        }
        SpawnTracking.start(source.getLevel(), area);
        return CarpetCommands.reply(source, language.text("spawn_tracking.started"));
    }

    private static int reportTracking(CommandSourceStack source) {
        send(source, SpawnTracking.report(source.getServer(), CarpetLanguage.forSource(source)));
        return 1;
    }

    private static int stopTracking(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!SpawnTracking.isActive(source.getServer())) {
            source.sendFailure(language.text("spawn_tracking.inactive"));
            return 0;
        }
        reportTracking(source);
        SpawnTracking.clear();
        return CarpetCommands.reply(source, language.text("spawn_tracking.stopped"));
    }

    private static int runTest(CommandSourceStack source, int ticks, String counter) throws CommandSyntaxException {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (counter == null) {
            HopperCounter.resetAll(source.getServer());
        } else {
            DyeColor color = DyeColor.byName(counter.toLowerCase(Locale.ROOT), null);
            if (color == null) {
                throw new SimpleCommandExceptionType(language.text("log.invalid_color", counter)).create();
            }
            HopperCounter.getCounter(color).reset(source.getServer());
        }
        SpawnTracking.start(source.getLevel(), null);
        source.getServer().tickRateManager().requestGameToSprint(ticks);
        return CarpetCommands.reply(source, language.text("spawn_control.test_started", ticks));
    }

    private static int listRates(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        CarpetCommands.reply(source, language.text("spawn_control.rates"));
        for (MobCategory category : SpawnReporterLite.cachedMobCategories()) {
            CarpetCommands.reply(source, language.text("spawn_control.rate",
                    SpawnTracking.categoryName(language, category), SpawnControls.rounds(category)));
        }
        return 1;
    }

    private static int setRate(CommandSourceStack source, String name, int rounds) throws CommandSyntaxException {
        MobCategory category = category(source, name);
        SpawnControls.setRounds(category, rounds);
        CarpetLanguage language = CarpetLanguage.forSource(source);
        return CarpetCommands.reply(source, language.text("spawn_control.rate",
                SpawnTracking.categoryName(language, category), rounds));
    }

    private static int setMobcap(CommandSourceStack source, int hostileCap) {
        SpawnControls.setHostileCap(hostileCap);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("spawn_control.cap", hostileCap));
    }

    private static int mocking(CommandSourceStack source, boolean enabled) {
        SpawnControls.setMocking(enabled);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source)
                .text(enabled ? "spawn_control.mocking_on" : "spawn_control.mocking_off"));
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

    private static int entitiesByCategory(CommandSourceStack source, String name, boolean all)
            throws CommandSyntaxException {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        send(source, SpawnReporterLite.loadedEntities(source.getLevel(), language, category(source, name), all));
        return 1;
    }

    private static MobCategory category(CommandSourceStack source, String name) throws CommandSyntaxException {
        for (MobCategory category : SpawnReporterLite.cachedMobCategories()) {
            if (category.getName().equalsIgnoreCase(name)) {
                return category;
            }
        }
        throw new SimpleCommandExceptionType(CarpetLanguage.forSource(source)
                .text("commands.spawn.entities.unknown_category", name, String.join(", ", CATEGORY_NAMES))).create();
    }

    static void send(CommandSourceStack source, List<Component> lines) {
        for (Component line : lines) {
            source.sendSuccess(() -> line, false);
        }
    }
}
