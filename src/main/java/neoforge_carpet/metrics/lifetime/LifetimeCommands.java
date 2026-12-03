package neoforge_carpet.metrics.lifetime;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;

public final class LifetimeCommands {
    private static final int OVERVIEW_LIMIT = 16;

    private LifetimeCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var entity = argument("entity", ResourceLocationArgument.id())
                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                        BuiltInRegistries.ENTITY_TYPE.keySet(), builder))
                .executes(context -> entityReport(context, "all", false))
                .then(literal("realtime").executes(context -> entityReport(context, "all", true)));
        for (String part : List.of("life_time", "removal", "spawning")) {
            entity.then(literal(part).executes(context -> entityReport(context, part, false))
                    .then(literal("realtime").executes(context -> entityReport(context, part, true))));
        }

        dispatcher.register(literal("lifetime")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandLifeTime))
                .executes(context -> report(context.getSource(), null, "all", false))
                .then(literal("realtime").executes(context -> report(context.getSource(), null, "all", true)))
                .then(literal("tracking").executes(context -> trackingStatus(context.getSource()))
                        .then(literal("start").requires(source -> source.hasPermission(2))
                                .executes(context -> start(context.getSource(), false)))
                        .then(literal("restart").requires(source -> source.hasPermission(2))
                                .executes(context -> start(context.getSource(), true)))
                        .then(literal("stop").requires(source -> source.hasPermission(2))
                                .executes(context -> stop(context.getSource()))))
                .then(entity));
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
        return report(source, type.get(), part, realtime);
    }

    private static int report(CommandSourceStack source, EntityType<?> type, String part, boolean realtime) {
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
                    .forEach(entry -> tell(source, totals(language, entry.getKey(), entry.getValue(), seconds)));
            if (entries.size() > OVERVIEW_LIMIT) {
                tell(source, language.text("lifetime.more_types", entries.size() - OVERVIEW_LIMIT));
            }
            return 1;
        }

        var stats = entries.get(type);
        if (stats == null) {
            return tell(source, language.text("lifetime.empty_type", type.getDescription()));
        }
        tell(source, totals(language, type, stats, seconds));
        if (part.equals("all") || part.equals("life_time")) {
            tell(source, stats.lifetimeSamples == 0 ? language.text("lifetime.no_samples")
                    : language.text("lifetime.duration", stats.minimumTicks,
                            decimal((double) stats.totalTicks / stats.lifetimeSamples), stats.maximumTicks,
                            stats.lifetimeSamples));
        }
        if (part.equals("all") || part.equals("spawning")) {
            if (stats.unspecifiedSpawns > 0) {
                tell(source, language.text("lifetime.spawn_reason", language.text("lifetime.spawn_unspecified"),
                        stats.unspecifiedSpawns));
            }
            stats.spawnTypes.forEach((reason, count) -> tell(source, language.text("lifetime.spawn_reason",
                    reason.name().toLowerCase(Locale.ROOT), count)));
        }
        if (part.equals("all") || part.equals("removal")) {
            stats.removals.forEach((reason, count) -> tell(source, language.text("lifetime.end_reason",
                    language.text("lifetime.cause." + reason.name().toLowerCase(Locale.ROOT)), count)));
        }
        return 1;
    }

    private static Component totals(CarpetLanguage language, EntityType<?> type, LifetimeTracker.Stats stats,
                                    double seconds) {
        double rate = seconds == 0 ? 0 : stats.started * 3600.0 / seconds;
        return language.text("lifetime.totals", type.getDescription(), stats.started, stats.ended, stats.open,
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
