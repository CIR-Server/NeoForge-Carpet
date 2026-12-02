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

    private final DyeColor color;
    private final Object2LongMap<Item> counter = new Object2LongLinkedOpenHashMap<>();
    private long startTick = -1;
    private long startNanos;

    private HopperCounter(DyeColor color) {
        this.color = color;
    }

    public static HopperCounter getCounter(DyeColor color) {
        return COUNTERS.get(color);
    }

    public void add(MinecraftServer server, ItemStack stack) {
        if (startTick < 0) {
            startTick = server.overworld().getGameTime();
            startNanos = System.nanoTime();
        }
        Item item = stack.getItem();
        counter.put(item, counter.getLong(item) + stack.getCount());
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
        if (startTick < 0) {
            return List.of(language.text("counter.not_started", colorLabel()));
        }
        long ticks = elapsedTicks(server, realtime);
        long total = getTotalItems();
        List<Component> lines = new ArrayList<>();
        lines.add(language.text("counter.summary", colorLabel(), Long.toString(total),
                String.format(Locale.ROOT, "%.1f", rate(total, ticks)),
                String.format(Locale.ROOT, "%.2f", (double) ticks / TICKS_PER_MINUTE),
                language.string(realtime ? "counter.realtime" : "counter.game_time")));
        counter.object2LongEntrySet().stream()
                .sorted((a, b) -> Long.compare(b.getLongValue(), a.getLongValue()))
                .map(entry -> language.text("counter.item", Component.translatable(entry.getKey().getDescriptionId()),
                        Long.toString(entry.getLongValue()), String.format(Locale.ROOT, "%.1f", rate(entry.getLongValue(), ticks))))
                .forEach(lines::add);
        return lines;
    }

    public Component formatBrief(MinecraftServer server, CarpetLanguage language) {
        long total = getTotalItems();
        double perHour = startTick < 0 ? 0.0 : rate(total, elapsedTicks(server, false));
        return language.text("counter.brief", colorLabel(), Long.toString(total), String.format(Locale.ROOT, "%.1f", perHour));
    }

    private Component colorLabel() {
        return Component.literal(color.getName()).withColor(color.getTextColor());
    }

    private long elapsedTicks(MinecraftServer server, boolean realtime) {
        long elapsed = realtime
                ? (System.nanoTime() - startNanos) / 50_000_000L
                : server.overworld().getGameTime() - startTick;
        return Math.max(elapsed, 1);
    }

    private static double rate(long count, long ticks) {
        return count * (double) TICKS_PER_HOUR / ticks;
    }
}
