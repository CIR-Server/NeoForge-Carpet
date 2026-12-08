package neoforge_carpet.counter;

import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Adapted from Carpet: NeoForged's HopperCounter (see NOTICE.md).
public final class HopperCounter {
    private static final int TICKS_PER_MINUTE = 20 * 60;
    private static final int TICKS_PER_HOUR = TICKS_PER_MINUTE * 60;
    private static final Map<DyeColor, HopperCounter> COUNTERS = new EnumMap<>(DyeColor.class);

    static {
        for (DyeColor color : DyeColor.values()) {
            COUNTERS.put(color, new HopperCounter(color));
        }
    }

    private final Component label;
    private final Object2LongMap<CounterColors.Key> counter = new Object2LongLinkedOpenHashMap<>();
    private long startTick = -1;
    private long startNanos;

    private HopperCounter(DyeColor color) {
        this(Component.literal(color.getName()).withColor(color.getTextColor()));
    }

    HopperCounter(Component label) {
        this.label = label;
    }

    public static HopperCounter getCounter(DyeColor color) {
        return COUNTERS.get(color);
    }

    public void add(MinecraftServer server, ItemStack stack) {
        add(server, stack, stack.getCount());
    }

    void add(MinecraftServer server, ItemStack stack, int count) {
        CounterColors.Key key = CounterColors.key(stack);
        if (startTick < 0) {
            startTick = server.overworld().getGameTime();
            startNanos = System.nanoTime();
        }
        counter.put(key, counter.getLong(key) + count);
    }

    void add(MinecraftServer server, Item item, int count) {
        add(server, new ItemStack(item), count);
    }

    public void reset(MinecraftServer server) {
        counter.clear();
        startTick = server.overworld().getGameTime();
        startNanos = System.nanoTime();
    }

    public static void resetAll(MinecraftServer server) {
        for (HopperCounter counter : COUNTERS.values()) {
            counter.reset(server);
        }
    }

    public static void clearAll() {
        for (HopperCounter counter : COUNTERS.values()) {
            counter.counter.clear();
            counter.startTick = -1;
        }
    }

    public long getTotalItems() {
        return counter.values().longStream().sum();
    }

    public static List<Component> formatAll(MinecraftServer server, boolean realtime, CarpetLanguage language) {
        List<Component> lines = new ArrayList<>();
        for (HopperCounter counter : COUNTERS.values()) {
            if (!counter.counter.isEmpty()) {
                lines.addAll(counter.format(server, realtime, language));
            }
        }
        if (lines.isEmpty()) {
            lines.add(language.text("counter.no_items"));
        }
        return lines;
    }

    public List<Component> format(MinecraftServer server, boolean realtime, CarpetLanguage language) {
        return format(server, realtime, language, false);
    }

    List<Component> format(MinecraftServer server, boolean realtime, CarpetLanguage language, boolean perMinute) {
        if (startTick < 0) {
            return List.of(language.text("counter.not_started", label));
        }
        long ticks = elapsedTicks(server, realtime);
        int rateInterval = perMinute ? TICKS_PER_MINUTE : TICKS_PER_HOUR;
        long total = getTotalItems();
        List<Component> lines = new ArrayList<>();
        lines.add(language.text(perMinute ? "counter.summary_per_minute" : "counter.summary", label, Long.toString(total),
                String.format(Locale.ROOT, "%.1f", rate(total, ticks, rateInterval)),
                String.format(Locale.ROOT, "%.2f", (double) ticks / TICKS_PER_MINUTE),
                language.string(realtime ? "counter.realtime" : "counter.game_time")));
        counter.object2LongEntrySet().stream()
                .sorted((a, b) -> Long.compare(b.getLongValue(), a.getLongValue()))
                .map(entry -> language.text(perMinute ? "counter.item_per_minute" : "counter.item",
                        Component.translatable(entry.getKey().item().getDescriptionId())
                                .withStyle(style -> style.withColor(entry.getKey().color())),
                        Long.toString(entry.getLongValue()),
                        String.format(Locale.ROOT, "%.1f", rate(entry.getLongValue(), ticks, rateInterval))))
                .forEach(lines::add);
        return lines;
    }

    public Component formatBrief(MinecraftServer server, CarpetLanguage language) {
        long total = getTotalItems();
        double perHour = startTick < 0 ? 0.0 : rate(total, elapsedTicks(server, false), TICKS_PER_HOUR);
        return language.text("counter.brief", label, Long.toString(total), String.format(Locale.ROOT, "%.1f", perHour));
    }

    boolean hasData() {
        return startTick >= 0;
    }

    long elapsedTicks(MinecraftServer server, boolean realtime) {
        long elapsed = realtime
                ? (System.nanoTime() - startNanos) / 50_000_000L
                : server.overworld().getGameTime() - startTick;
        return Math.max(elapsed, 1);
    }

    double perHour(MinecraftServer server) {
        return rate(getTotalItems(), elapsedTicks(server, false), TICKS_PER_HOUR);
    }

    private static double rate(long count, long ticks, int interval) {
        return count * (double) interval / ticks;
    }
}


