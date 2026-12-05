package neoforge_carpet.metrics.lifetime;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.fml.ModList;

public final class LifetimeCommands {
    private static final int OVERVIEW_LIMIT = 16;
    private static final ResourceLocation ITEM_ENTITY_ID = ResourceLocation.withDefaultNamespace("item");

    private LifetimeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var entity = argument("entity", ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                        BuiltInRegistries.ENTITY_TYPE.keySet(), builder))
                .executes(context -> entityReport(context, "all", false))
                .then(literal("realtime").executes(context -> entityReport(context, "all", true)));
        var item = argument("item_id", ResourceLocationArgument.id())
                .suggests((context, builder) -> ResourceLocationArgument.getId(context, "entity").equals(ITEM_ENTITY_ID)
                        ? SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder)
                        : builder.buildFuture())
                .executes(context -> itemReport(context, "all", false))
                .then(literal("realtime").executes(context -> itemReport(context, "all", true)));
        for (String part : List.of("life_time", "removal", "spawning")) {
            entity.then(literal(part).executes(context -> entityReport(context, part, false))
                    .then(literal("realtime").executes(context -> entityReport(context, part, true))));
            item.then(literal(part).executes(context -> itemReport(context, part, false))
                    .then(literal("realtime").executes(context -> itemReport(context, part, true))));
        }
        entity.then(item);

        dispatcher.register(literal("lifetime")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandLifeTime))
                .executes(context -> report(context.getSource(), null, null, "all", false))
                .then(literal("realtime").executes(context -> report(context.getSource(), null, null, "all", true)))
                .then(literal("sable").executes(context -> sableReport(context.getSource())))
                .then(literal("create").executes(context -> createReport(context.getSource(), false)))
                .then(literal("createTrains").executes(context -> createReport(context.getSource(), true)))
                .then(LifetimeDiagnosticsCommands.filterCommand())
                .then(LifetimeDiagnosticsCommands.recorderCommand())
                .then(literal("tracking").executes(context -> trackingStatus(context.getSource()))
                        .then(literal("start").requires(source -> source.hasPermission(2))
                                .executes(context -> start(context.getSource(), false)))
                        .then(literal("restart").requires(source -> source.hasPermission(2))
                                .executes(context -> start(context.getSource(), true)))
                        .then(literal("stop").requires(source -> source.hasPermission(2))
                                .executes(context -> stop(context.getSource()))))
                .then(entity));
    }

    private static int sableReport(CommandSourceStack source) {
        var language = CarpetLanguage.forSource(source);
        if (!ModList.get().isLoaded("sable")) {
            source.sendFailure(language.text("lifetime.sable_missing"));
            return 0;
        }
        var level = source.getLevel();
        var population = SableSubLevels.population(level);
        if (population == null) {
            source.sendFailure(language.text("lifetime.sable_unavailable"));
            return 0;
        }
        var dimension = level.dimension();
        tell(source, language.text("lifetime.sable_total", dimension.location().toString(),
                population.existing(), population.loaded()));
        var run = LifetimeTracker.forServer(source.getServer());
        return tell(source, run == null ? language.text("lifetime.never_started")
                : structureChanges(language, run.structures.get(dimension)));
    }

    private static int createReport(CommandSourceStack source, boolean trainsOnly) {
        var language = CarpetLanguage.forSource(source);
        if (!ModList.get().isLoaded("create")) {
            source.sendFailure(language.text("lifetime.create_missing"));
            return 0;
        }
        var level = source.getLevel();
        var trains = CreateStructureTracker.trainPopulation(level);
        if (trains == null) {
            source.sendFailure(language.text("lifetime.create_unavailable"));
            return 0;
        }
        var dimension = level.dimension();
        var run = LifetimeTracker.forServer(source.getServer());
        tell(source, language.text(trainsOnly ? "lifetime.create_trains_title" : "lifetime.create_title",
                dimension.location().toString()));
        var trainLine = language.text("lifetime.create_trains_total", trains.existing(), trains.loaded());
        if (run != null) {
            trainLine.append(" · ").append(structureChanges(language, run.createTrains.get(dimension)));
        }
        tell(source, trainLine);
        if (!trainsOnly) {
            var contraptions = CreateStructureTracker.contraptionPopulation(level);
            var line = language.text("lifetime.create_other_total", contraptions.existing(), contraptions.loaded());
            if (run != null) {
                line.append(" · ").append(structureChanges(language, run.createStructures.get(dimension)));
            }
            tell(source, line);
        }
        return run == null ? tell(source, language.text("lifetime.never_started")) : 1;
    }

    private static MutableComponent structureChanges(CarpetLanguage language, LifetimeTracker.StructureChanges counts) {
        return language.text("lifetime.structure_changes", counts == null ? 0L : counts.added,
                counts == null ? 0L : counts.removed);
    }

    private static int trackingStatus(CommandSourceStack source) {
        var run = LifetimeTracker.forServer(source.getServer());
        String status = run == null ? "never_started" : run.running ? "running" : "stopped";
        return tell(source, CarpetLanguage.forSource(source).text("lifetime." + status));
    }

    private static int start(CommandSourceStack source, boolean restart) {
        var run = LifetimeTracker.forServer(source.getServer());
        var language = CarpetLanguage.forSource(source);
        if (!restart && run != null && run.running) {
            source.sendFailure(language.text("lifetime.already_running"));
            return 0;
        }
        LifetimeTracker.start(source.getServer());
        return tell(source, language.text(restart ? "lifetime.restarted" : "lifetime.started"));
    }

    private static int stop(CommandSourceStack source) {
        var run = LifetimeTracker.forServer(source.getServer());
        var language = CarpetLanguage.forSource(source);
        if (run == null || !run.running) {
            source.sendFailure(language.text("lifetime.not_running"));
            return 0;
        }
        run.stop();
        return tell(source, language.text("lifetime.stopped"));
    }

    private static int entityReport(CommandContext<CommandSourceStack> context, String part, boolean realtime) {
        var source = context.getSource();
        var id = ResourceLocationArgument.getId(context, "entity");
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        if (type.isEmpty()) {
            source.sendFailure(CarpetLanguage.forSource(source).text("lifetime.unknown_entity", id.toString()));
            return 0;
        }
        return report(source, type.get(), null, part, realtime);
    }

    private static int itemReport(CommandContext<CommandSourceStack> context, String part, boolean realtime) {
        var source = context.getSource();
        var language = CarpetLanguage.forSource(source);
        if (!ResourceLocationArgument.getId(context, "entity").equals(ITEM_ENTITY_ID)) {
            source.sendFailure(language.text("lifetime.item_filter_only"));
            return 0;
        }
        var id = ResourceLocationArgument.getId(context, "item_id");
        var item = BuiltInRegistries.ITEM.getOptional(id);
        if (item.isEmpty()) {
            source.sendFailure(language.text("lifetime.unknown_item", id.toString()));
            return 0;
        }
        return report(source, EntityType.ITEM, item.get(), part, realtime);
    }

    private static int report(CommandSourceStack source, EntityType<?> type, Item item, String part, boolean realtime) {
        var language = CarpetLanguage.forSource(source);
        var run = LifetimeTracker.forServer(source.getServer());
        if (run == null) {
            source.sendFailure(language.text("lifetime.never_started"));
            return 0;
        }
        var dimension = source.getLevel().dimension();
        var entries = run.byDimension.getOrDefault(dimension, Map.of());
        double seconds = realtime ? run.elapsedNanos() / 1_000_000_000.0 : run.elapsedTicks() / 20.0;
        tell(source, language.text("lifetime.report", dimension.location().toString(), decimal(seconds),
                language.text(realtime ? "lifetime.real_time" : "lifetime.game_time")));
        if (run.skipped > 0) {
            tell(source, language.text("lifetime.skipped", run.skipped));
        }
        if (type == null) {
            if (entries.isEmpty()) {
                return tell(source, language.text("lifetime.empty_dimension"));
            }
            entries.entrySet().stream()
                    .sorted(Comparator.<Map.Entry<EntityType<?>, LifetimeTracker.Stats>>comparingLong(
                            entry -> entry.getValue().started).reversed()
                            .thenComparing(entry -> BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey())))
                    .limit(OVERVIEW_LIMIT)
                    .forEach(entry -> tell(source, totals(language, entry.getKey().getDescription(), entry.getValue(), seconds)));
            if (entries.size() > OVERVIEW_LIMIT) {
                tell(source, language.text("lifetime.more_types", entries.size() - OVERVIEW_LIMIT));
            }
            return 1;
        }

        Component name = item == null ? type.getDescription() : item.getDescription();
        var stats = item == null ? entries.get(type) : run.itemsByDimension.getOrDefault(dimension, Map.of()).get(item);
        if (stats == null) {
            return tell(source, language.text("lifetime.empty_type", name));
        }
        tell(source, totals(language, name, stats, seconds));
        if (part.equals("all") || part.equals("life_time")) {
            tell(source, stats.lifetimeSamples == 0 ? language.text("lifetime.no_samples")
                    : language.text("lifetime.duration", stats.minimumTicks,
                            decimal((double) stats.totalTicks / stats.lifetimeSamples), stats.maximumTicks,
                            stats.lifetimeSamples));
        }
        if (part.equals("all") || part.equals("spawning")) {
            if (stats.unspecifiedSpawns > 0) {
                tell(source, language.text("lifetime.spawn_reason", language.text("lifetime.spawn_unspecified")
                        .withStyle(style -> style.withColor(0xAAAAAA)), stats.unspecifiedSpawns));
            }
            stats.spawnTypes.forEach((reason, count) -> tell(source, language.text("lifetime.spawn_reason",
                    LifetimePresentation.mobSpawn(language, reason), count)));
            stats.sources.forEach((reason, count) -> tell(source, language.text("lifetime.spawn_reason",
                    LifetimePresentation.source(language, reason), count)));
        }
        if (part.equals("all") || part.equals("removal")) {
            stats.removals.forEach((reason, count) -> tell(source, language.text("lifetime.end_reason",
                    LifetimePresentation.removal(language, reason), count)));
        }
        return 1;
    }

    private static Component totals(CarpetLanguage language, Component name, LifetimeTracker.Stats stats,
                                    double seconds) {
        double rate = seconds == 0 ? 0 : stats.started * 3600.0 / seconds;
        return language.text("lifetime.totals", name, stats.started, stats.ended, stats.open,
                decimal(rate));
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static int tell(CommandSourceStack source, Component component) {
        source.sendSuccess(() -> component, false);
        return 1;
    }
}
