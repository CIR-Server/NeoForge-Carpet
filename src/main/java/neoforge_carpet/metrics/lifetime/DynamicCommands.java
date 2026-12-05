package neoforge_carpet.metrics.lifetime;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

public final class DynamicCommands {
    private static final Map<ServerLevel, CompletableFuture<StoredCreateContraptions.Result>> CREATE_SCANS =
            new WeakHashMap<>();

    private DynamicCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("dynamic")
                .then(query("create"))
                .then(query("sable"))
                .then(literal("remove")
                        .requires(source -> CarpetSettings.allows(source, CarpetSettings.commandDynamicRemove))
                        .then(remove("create"))
                        .then(remove("sable"))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> query(String mod) {
        return literal(mod).requires(source -> CarpetSettings.allows(source, CarpetSettings.commandDynamicQuery))
                .executes(context -> query(context, mod, false))
                .then(argument("dimension", DimensionArgument.dimension())
                        .executes(context -> query(context, mod, true)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> remove(String mod) {
        return literal(mod).then(argument("position", BlockPosArgument.blockPos())
                .executes(context -> remove(context, mod)));
    }

    private static int query(CommandContext<CommandSourceStack> context, String mod, boolean hasDimension)
            throws CommandSyntaxException {
        var source = context.getSource();
        if (!ModList.get().isLoaded(mod)) {
            return fail(source, "query_missing", modName(mod));
        }
        var level = hasDimension ? DimensionArgument.getDimension(context, "dimension") : source.getLevel();
        try {
            if (mod.equals("sable")) {
                var positions = SableStructureTracker.locations(level);
                return report(source, level, mod, positions.entries(), positions.incomplete());
            }
            var scan = CREATE_SCANS.computeIfAbsent(level, StoredCreateContraptions::scan);
            if (scan.isDone()) {
                CREATE_SCANS.remove(level, scan);
                return reportCreate(source, level, scan.join());
            }
            var language = CarpetLanguage.forSource(source);
            tell(source, language.text("dynamic.scanning", level.dimension().location().toString()));
            scan.whenCompleteAsync((saved, error) -> {
                CREATE_SCANS.remove(level, scan);
                if (error != null) {
                    failed(source, "query_unavailable", mod, error);
                    return;
                }
                try {
                    reportCreate(source, level, saved);
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    failed(source, "query_unavailable", mod, ex);
                }
            }, source.getServer());
            return 1;
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError ex) {
            return failed(source, "query_unavailable", mod, ex);
        }
    }

    private static int reportCreate(CommandSourceStack source, ServerLevel level, StoredCreateContraptions.Result saved)
            throws ReflectiveOperationException {
        var positions = new HashMap<UUID, StructureLocation>();
        for (var entry : saved.entries()) {
            if (!level.areEntitiesLoaded(entry.chunk().toLong())) {
                positions.putIfAbsent(entry.location().id(), entry.location());
            }
        }
        for (var live : CreateStructureTracker.locations(level)) {
            positions.put(live.id(), live);
        }
        return report(source, level, "create", positions.values(), saved.incomplete());
    }

    private static int report(CommandSourceStack source, ServerLevel level, String mod,
                              Collection<StructureLocation> positions, boolean incomplete) {
        var language = CarpetLanguage.forSource(source);
        tell(source, language.text("dynamic.results", modName(mod), level.dimension().location().toString(), positions.size()));
        positions.stream().sorted(Comparator.comparing(StructureLocation::position).thenComparing(StructureLocation::id))
                .forEach(location -> {
                    var pos = location.position();
                    var status = language.text(location.loaded() ? "dynamic.loaded" : "dynamic.saved");
                    tell(source, language.text("dynamic.location", location.name(), pos.getX(), pos.getY(), pos.getZ(), status));
                });
        if (incomplete) {
            tell(source, language.text("dynamic.incomplete"));
        }
        return positions.size();
    }

    private static int remove(CommandContext<CommandSourceStack> context, String mod) {
        var source = context.getSource();
        if (!ModList.get().isLoaded(mod)) {
            return fail(source, "remove_missing", modName(mod));
        }
        var pos = BlockPosArgument.getBlockPos(context, "position");
        try {
            boolean removed;
            if (mod.equals("create")) {
                var result = CreateStructureTracker.removeAt(source.getLevel(), pos);
                if (result == CreateStructureTracker.RemovalResult.TRAIN) {
                    return fail(source, "remove_train");
                }
                removed = result == CreateStructureTracker.RemovalResult.REMOVED;
            } else {
                removed = SableStructureTracker.removeAt(source.getLevel(), pos);
            }
            if (!removed) {
                return fail(source, "remove_none", pos.getX(), pos.getY(), pos.getZ());
            }
            tell(source, CarpetLanguage.forSource(source).text("dynamic.removed", pos.getX(), pos.getY(), pos.getZ()));
            return 1;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return failed(source, "remove_unavailable", mod, ex);
        }
    }

    private static String modName(String mod) {
        return mod.equals("create") ? "Create" : "Sable";
    }

    private static int failed(CommandSourceStack source, String key, String mod, Throwable error) {
        NeoForgeCarpet.LOGGER.warn("Dynamic structure command failed for {}", mod, error);
        return fail(source, key, modName(mod));
    }

    private static int fail(CommandSourceStack source, String key, Object... arguments) {
        source.sendFailure(CarpetLanguage.forSource(source).text("dynamic." + key, arguments));
        return 0;
    }

    private static void tell(CommandSourceStack source, Component message) {
        source.sendSuccess(() -> message, false);
    }
}
