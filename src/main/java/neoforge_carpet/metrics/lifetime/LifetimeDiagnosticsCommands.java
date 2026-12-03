package neoforge_carpet.metrics.lifetime;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;

import java.io.IOException;
import java.util.Comparator;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

final class LifetimeDiagnosticsCommands {
    private LifetimeDiagnosticsCommands() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> filterCommand() {
        return literal("filter").executes(context -> {
            var source = context.getSource();
            var filters = LifetimeTracker.filters(source.getServer());
            showFilter(source, "global", filters.get(null));
            filters.typed().entrySet().stream()
                    .sorted(Comparator.comparing(entry -> BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey())))
                    .forEach(entry -> showFilter(source, BuiltInRegistries.ENTITY_TYPE.getKey(entry.getKey()).toString(),
                            entry.getValue()));
            return 1;
        }).then(filterActions(literal("global"), true))
                .then(filterActions(argument("filter_type", ResourceLocationArgument.id())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                BuiltInRegistries.ENTITY_TYPE.keySet(), builder)), false));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> filterActions(ArgumentBuilder<CommandSourceStack, ?> target,
                                                                         boolean global) {
        return target.executes(context -> filter(context, global, "show"))
                .then(literal("set").requires(source -> source.hasPermission(2))
                        .then(argument("selector", EntityArgument.entities())
                                .executes(context -> filter(context, global, "set"))))
                .then(literal("clear").requires(source -> source.hasPermission(2))
                        .executes(context -> filter(context, global, "clear")));
    }

    private static int filter(CommandContext<CommandSourceStack> context, boolean global, String action)
            throws CommandSyntaxException {
        var source = context.getSource();
        var id = global ? null : ResourceLocationArgument.getId(context, "filter_type");
        var type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (id != null && type == null) {
            return fail(source, "unknown_entity", id.toString());
        }
        var filters = LifetimeTracker.filters(source.getServer());
        String target = global ? "global" : id.toString();
        if (action.equals("set")) {
            EntitySelector selector = context.getArgument("selector", EntitySelector.class);
            String text = context.getNodes().getLast().getRange().get(context.getInput());
            var entry = LifetimeFilters.compile(source, selector, text);
            if (entry == null) {
                return fail(source, "filter_requires_entity_selector");
            }
            filters.set(type, entry);
        } else if (action.equals("clear")) {
            filters.set(type, null);
        }
        return showFilter(source, target, filters.get(type));
    }

    private static int showFilter(CommandSourceStack source, String target, LifetimeFilters.Entry entry) {
        if (entry == null) {
            return reply(source, "filter_empty", target);
        }
        return reply(source, "filter_entry", target, entry.text());
    }

    static LiteralArgumentBuilder<CommandSourceStack> recorderCommand() {
        return literal("recorder").executes(context -> recorderStatus(context.getSource()))
                .then(literal("status").executes(context -> recorderStatus(context.getSource())))
                .then(literal("enable").requires(source -> source.hasPermission(2))
                        .executes(context -> enableRecorder(context.getSource())))
                .then(literal("disable").requires(source -> source.hasPermission(2))
                        .executes(context -> disableRecorder(context.getSource())));
    }

    private static int recorderStatus(CommandSourceStack source) {
        var run = LifetimeTracker.forServer(source.getServer());
        if (run == null || run.recordingPath == null) {
            return reply(source, "recorder_idle");
        }
        return reply(source, run.recorder == null ? "recorder_saved" : "recorder_recording", run.recordingPath.toString());
    }

    private static int enableRecorder(CommandSourceStack source) {
        var run = LifetimeTracker.forServer(source.getServer());
        if (run == null || !run.running) {
            return fail(source, "not_running");
        }
        if (run.recorder == null) {
            try {
                run.recorder = LifetimeRecorder.open(source.getServer());
                run.recordingPath = run.recorder.path;
            } catch (IOException error) {
                NeoForgeCarpet.LOGGER.warn("Could not start the lifetime recorder", error);
                return fail(source, "recorder_error");
            }
        }
        return recorderStatus(source);
    }

    private static int disableRecorder(CommandSourceStack source) {
        var run = LifetimeTracker.forServer(source.getServer());
        if (run != null) {
            run.stopRecording();
        }
        return recorderStatus(source);
    }

    private static int reply(CommandSourceStack source, String key, Object... args) {
        var text = CarpetLanguage.forSource(source).text("lifetime." + key, args);
        source.sendSuccess(() -> text, false);
        return 1;
    }

    private static int fail(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(CarpetLanguage.forSource(source).text("lifetime." + key, args));
        return 0;
    }
}
