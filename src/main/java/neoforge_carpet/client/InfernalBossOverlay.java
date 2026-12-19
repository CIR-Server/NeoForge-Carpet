package neoforge_carpet.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import neoforge_carpet.mixin.client.BossHealthOverlayAccess;
import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.network.InfernalBossPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

public final class InfernalBossOverlay {
    // The vanilla event is the lifetime of a bar. The value holds no entity or world reference.
    private static final Map<LerpingBossEvent, Decoration> BARS = new WeakHashMap<>();
    private static boolean nativeBarsEnabled;

    private InfernalBossOverlay() {
    }

    private static BossHealthOverlayAccess overlay() {
        return (BossHealthOverlayAccess) Minecraft.getInstance().gui.getBossOverlay();
    }

    public static void setNativeBarsEnabled(boolean enabled) {
        nativeBarsEnabled = enabled;
    }

    public static boolean replaces(LivingEntity target) {
        if (target == null || !nativeBarsEnabled || !ClientRuleCache.bool("infernalMobsBossBar", false)) return false;
        if (target instanceof WitherBoss || target instanceof EnderDragon) return true;
        var active = overlay().neoforgeCarpet$events();
        for (var entry : BARS.entrySet()) {
            var view = entry.getValue();
            if (view.entityId.equals(target.getUUID()) && active.get(entry.getKey().getId()) == entry.getKey()) return true;
        }
        return false;
    }

    public static void receive(InfernalBossPayload payload) {
        var events = overlay().neoforgeCarpet$events();
        var vanilla = events.get(payload.barId());
        if (vanilla == null) {
            return;
        }
        if (payload.modifiers().isBlank()) {
            BARS.remove(vanilla);
            return;
        }
        // Infernal Mobs keys its temporary crosshair bar by mob UUID, not by boss event ID.
        if (!payload.entityId().equals(payload.barId())) {
            events.remove(payload.entityId());
        }
        BARS.put(vanilla, new Decoration(payload.entityId(), payload.modifiers().strip().split("\\s+")));
    }

    public static void clear() {
        BARS.clear();
    }

    public static boolean enabled() {
        return nativeBarsEnabled && !BARS.isEmpty() && ClientRuleCache.bool("infernalMobsBossBar", false);
    }

    // A single render pass owns the temporary titles. Never rename an entity or edit the event map.
    public static final class Frame implements AutoCloseable {
        private final Map<UUID, Group> groups = new LinkedHashMap<>();
        private int bottom;

        public Collection<LerpingBossEvent> arrange(Collection<LerpingBossEvent> bars) {
            for (var bar : bars) {
                var view = BARS.get(bar);
                if (view == null) continue;
                var group = groups.computeIfAbsent(view.entityId, id -> new Group());
                group.add(bar, view);
            }
            if (groups.isEmpty()) return bars;
            // Keep secondary gauges beside their boss even if their ADD packets were interleaved.
            List<LerpingBossEvent> ordered = new ArrayList<>(bars.size());
            for (var bar : bars) {
                var view = BARS.get(bar);
                if (view == null) {
                    ordered.add(bar);
                    continue;
                }
                var group = groups.get(view.entityId);
                if (bar == group.bars.getFirst()) group.appendTo(ordered);
            }
            return ordered;
        }

        public void record(CustomizeGuiOverlayEvent.BossEventProgress event) {
            int step = event.getIncrement();
            if (step <= 0) return;
            // Cataclysm renders inside the event, cancels vanilla, and has a frame extending
            // up to seven pixels beyond its nominal row. Include unrelated bars in the layout.
            int padding = event.isCanceled() ? (step >= 25 ? 8 : 0) : -9;
            bottom = Math.max(bottom, event.getY() + Math.max(9, step + padding));
            var bar = event.getBossEvent();
            var view = BARS.get(bar);
            if (view != null) {
                var group = groups.get(view.entityId);
                if (group != null && bar == group.primary) group.visible = true;
            }
        }

        public void draw(GuiGraphics graphics) {
            var font = Minecraft.getInstance().font;
            int width = graphics.guiWidth();
            int y = bottom;
            for (var group : groups.values()) {
                if (!group.visible) continue;
                for (var line : group.view.lines(width)) {
                    graphics.drawCenteredString(font, line, width / 2, y, 0xFFFFFF);
                    y += font.lineHeight + 1;
                }
                y += 2;
            }
        }

        @Override
        public void close() {
            for (var group : groups.values()) {
                if (group.primary != null && group.primary.getName() == group.title) {
                    group.primary.setName(group.original);
                }
            }
        }
    }

    private static final class Group {
        final List<LerpingBossEvent> bars = new ArrayList<>(2);
        LerpingBossEvent primary;
        Decoration view;
        Component original;
        Component title;
        boolean visible;

        void add(LerpingBossEvent bar, Decoration decoration) {
            bars.add(bar);
            // Both Maledictus and Ancient Remnant send a separate, normally untitled meter.
            if (primary != null || bar.getName().getContents() instanceof TranslatableContents text
                    && "rage_meter".equals(text.getKey())) return;
            primary = bar;
            view = decoration;
        }

        void appendTo(List<LerpingBossEvent> ordered) {
            if (primary != null) {
                original = primary.getName();
                title = view.title(original);
                primary.setName(title);
                ordered.add(primary);
            }
            for (var bar : bars) {
                if (bar != primary) ordered.add(bar);
            }
        }
    }

    private static final class Decoration {
        private final List<Component> rows = new ArrayList<>();
        private final Component tier;
        private Component original;
        private Component decorated;
        private final List<FormattedCharSequence> wrapped = new ArrayList<>();
        private int lastWidth;
        private net.minecraft.locale.Language language;

        private final UUID entityId;

        Decoration(UUID entityId, String[] mods) {
            this.entityId = entityId;
            String rarity = mods.length <= 5 ? "rare" : mods.length <= 10 ? "ultra" : "infernal";
            var color = mods.length <= 5 ? ChatFormatting.GREEN
                    : mods.length <= 10 ? ChatFormatting.YELLOW : ChatFormatting.RED;
            tier = Component.translatable("translation.infernalmobs:" + rarity + "Class").withStyle(color);
            for (int i = 0; i < mods.length; i += 5) {
                MutableComponent row = Component.empty();
                for (int j = i; j < Math.min(i + 5, mods.length); j++) {
                    if (j != i) {
                        row.append("  ");
                    }
                    row.append(Component.translatableWithFallback("translation.infernalmobs:mod." + mods[j], mods[j]));
                }
                rows.add(row);
            }
        }

        List<FormattedCharSequence> lines(int width) {
            var current = net.minecraft.locale.Language.getInstance();
            if (lastWidth != width || language != current) {
                lastWidth = width;
                language = current;
                wrapped.clear();
                for (var row : rows) {
                    wrapped.addAll(Minecraft.getInstance().font.split(row, Math.max(60, width - 20)));
                }
            }
            return wrapped;
        }

        Component title(Component current) {
            if (original != current) {
                original = current;
                // Only the prefix is colored. Custom renderers can still recolor the root.
                decorated = Component.empty().append(tier).append(" ").append(current);
            }
            return decorated;
        }
    }
}
