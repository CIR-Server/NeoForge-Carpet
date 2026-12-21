package neoforge_carpet.metrics;

import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.profiling.ActiveProfiler;
import net.minecraft.util.profiling.ProfileResults;
import net.minecraft.util.profiling.ResultField;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// Report layout from CarpetProfiler. Section times and entity counts use vanilla's tick profiler.
public final class ServerProfiles {
    private static final String ROOT = "root";
    private static final String LEVELS = path(ROOT, "levels");
    private static final List<String> SERVER_PHASES = List.of("commandFunctions", "connection", "players",
            "send chunks", "save", "server gui refresh");
    private static final List<String> WORLD_PHASES = List.of("weather", "tickPending", "raid", "blockEvents",
            "entities", "blockEntities", "entityManagement");
    private static final double MINIMUM_PHASE_MS = 0.01;
    private static Session session;

    private ServerProfiles() {
    }

    public enum Mode {
        HEALTH, ENTITIES, BLOCK_ENTITIES
    }

    public static int start(CommandSourceStack source, int ticks, Mode mode) {
        MinecraftServer server = source.getServer();
        session = new Session(source, ticks, mode, new ReportProfiler(server, mode));
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String key = switch (mode) {
            case HEALTH -> "profile.start_health";
            case ENTITIES -> "profile.start_entities";
            case BLOCK_ENTITIES -> "profile.start_block_entities";
        };
        send(source, language.text(key, ticks));
        return 1;
    }

    public static ActiveProfiler sampler(MinecraftServer server) {
        Session active = session;
        return active != null && active.source.getServer() == server ? active.profiler : null;
    }

    public static void finishTick(MinecraftServer server, ActiveProfiler profiler) {
        Session active = session;
        if (active == null || active.profiler != profiler || active.source.getServer() != server
                || ++active.completed < active.ticks) {
            return;
        }
        session = null;
        showReport(active);
    }

    public static void clear(MinecraftServer server) {
        if (session != null && session.source.getServer() == server) {
            session = null;
        }
    }

    private static void showReport(Session active) {
        CarpetLanguage language = CarpetLanguage.forSource(active.source);
        ProfileResults results = active.profiler.getResults();
        double average = active.milliseconds(nanos(active.profiler, ROOT));
        send(active.source, language.text("profile.average", active.ticks, time(average)));
        if (active.mode == Mode.HEALTH) {
            health(active, language, results);
        } else {
            entities(active, language, results);
        }
    }

    private static void health(Session active, CarpetLanguage language, ProfileResults results) {
        long accounted = 0;
        for (String phase : SERVER_PHASES) {
            accounted += phase(active, language, phase, path(ROOT, phase));
        }
        for (ResultField world : children(results, LEVELS)) {
            String tick = path(path(LEVELS, world.name), "tick");
            long total = nanos(active.profiler, tick);
            if (active.milliseconds(total) < MINIMUM_PHASE_MS) {
                continue;
            }
            accounted += total;
            send(active.source, language.text("profile.world", world.name, time(active.milliseconds(total))));
            for (String phase : WORLD_PHASES) {
                phase(active, language, phase, path(tick, phase));
            }
            String chunks = path(tick, "chunkSource");
            phase(active, language, "chunks", chunks);
            phase(active, language, "unload", path(chunks, "unload"));
            String spawn = path(path(path(chunks, "chunks"), "pollingChunks"), "spawnAndTick");
            phase(active, language, "spawner", path(spawn, "spawner"));
            phase(active, language, "tickBlocks", path(spawn, "tickBlocks"));
        }
        long other = Math.max(0L, nanos(active.profiler, ROOT) - accounted);
        send(active.source, language.text("profile.line", language.string("profile.phase.other"),
                time(active.milliseconds(other))));
    }

    private static long phase(Session active, CarpetLanguage language, String phase, String path) {
        long elapsed = nanos(active.profiler, path);
        double milliseconds = active.milliseconds(elapsed);
        if (milliseconds >= MINIMUM_PHASE_MS) {
            send(active.source, language.text("profile.line", language.string("profile.phase." + phase, phase),
                    time(milliseconds)));
        }
        return elapsed;
    }

    private static void entities(Session active, CarpetLanguage language, ProfileResults results) {
        boolean blocksOnly = active.mode == Mode.BLOCK_ENTITIES;
        long blockTime = 0;
        List<Entry> entries = new ArrayList<>();
        for (ResultField world : children(results, LEVELS)) {
            String tick = path(path(LEVELS, world.name), "tick");
            if (!blocksOnly) {
                collect(active.profiler, results, path(path(tick, "entities"), "tick"), world.name, false, entries);
            }
            String blocks = path(tick, "blockEntities");
            blockTime += nanos(active.profiler, blocks);
            collect(active.profiler, results, blocks, world.name, true, entries);
        }
        if (blocksOnly) {
            // Sum *all* named children, not just the ten rows shown. The remainder includes
            // world-level iteration, ticking eligibility, profiler overhead and unnamed work.
            long typed = entries.stream().mapToLong(Entry::elapsed).sum();
            send(active.source, language.text("profile.block_totals", time(active.milliseconds(blockTime)),
                    time(active.milliseconds(typed)), time(active.milliseconds(Math.max(0L, blockTime - typed)))));
            send(active.source, language.text("profile.top_blocks"));
        } else {
            send(active.source, language.text("profile.top_counts"));
            entries.stream().sorted(Comparator.comparingLong(Entry::count).reversed()).limit(10)
                    .forEach(entry -> send(active.source, language.text("profile.entity_row", entryLabel(language, entry),
                            String.format(Locale.ROOT, "%.1f", (double) entry.count / active.ticks))));
            send(active.source, language.text("profile.top_time"));
        }
        entries.stream().sorted(Comparator.comparingLong(Entry::elapsed).reversed()).limit(10)
                .forEach(entry -> send(active.source, language.text("profile.timing_row", entryLabel(language, entry),
                        time(active.milliseconds(entry.elapsed)),
                        String.format(Locale.ROOT, "%.2f", (double) entry.count / active.ticks),
                        String.format(Locale.ROOT, "%.2f", entry.elapsed / (1_000.0 * entry.count)))));
        if (entries.isEmpty()) {
            send(active.source, language.text(blocksOnly ? "profile.no_block_entities" : "profile.no_entities"));
        }
    }

    private static void collect(ActiveProfiler profiler, ProfileResults results, String parent, String world,
                                boolean blockEntity, List<Entry> entries) {
        for (ResultField child : children(results, parent)) {
            if (child.name.indexOf(':') < 0 || ResourceLocation.tryParse(child.name) == null) {
                continue;
            }
            var data = profiler.getEntry(path(parent, child.name));
            if (data != null && data.getCount() > 0) {
                entries.add(new Entry(child.name, world, blockEntity, data.getCount(), data.getDuration()));
            }
        }
    }

    private static Component entryLabel(CarpetLanguage language, Entry entry) {
        return language.text(entry.blockEntity ? "profile.block_entity" : "profile.entity",
                entry.name, entry.world);
    }

    private static List<ResultField> children(ProfileResults results, String parent) {
        // Vanilla puts a summary row before the actual children, plus a possible remainder row.
        return results.getTimes(parent).stream().skip(1).filter(field -> !field.name.equals("unspecified")).toList();
    }

    private static long nanos(ActiveProfiler profiler, String name) {
        var entry = profiler.getEntry(name);
        return entry == null ? 0L : entry.getDuration();
    }

    private static String path(String parent, String child) {
        return parent + '\u001e' + child;
    }

    private static Component time(double milliseconds) {
        return Component.literal(String.format(Locale.ROOT, "%.3f ms", milliseconds)).withStyle(ChatFormatting.YELLOW);
    }

    private static void send(CommandSourceStack source, Component line) {
        source.sendSuccess(() -> line, false);
    }

    private record Entry(String name, String world, boolean blockEntity, long count, long elapsed) {
    }

    private static final class Session {
        private final CommandSourceStack source;
        private final int ticks;
        private final Mode mode;
        private final ActiveProfiler profiler;
        private int completed;

        private Session(CommandSourceStack source, int ticks, Mode mode, ActiveProfiler profiler) {
            this.source = source;
            this.ticks = ticks;
            this.mode = mode;
            this.profiler = profiler;
        }

        private double milliseconds(long nanos) {
            return (double) nanos / ticks / 1_000_000.0;
        }
    }
}
