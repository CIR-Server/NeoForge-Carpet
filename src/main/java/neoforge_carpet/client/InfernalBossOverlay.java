package neoforge_carpet.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.client.BossHealthOverlayAccess;
import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.network.InfernalBossPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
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
            if (view.entityId.equals(target.getUUID()) && active.get(view.getId()) == entry.getKey()) return true;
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
        BARS.put(vanilla, new Decoration(payload.barId(), payload.entityId(), payload.modifiers().strip().split("\\s+")));
    }

    public static void clear() {
        BARS.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void render(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!nativeBarsEnabled || BARS.isEmpty() || !ClientRuleCache.bool("infernalMobsBossBar", false)) {
            return;
        }
        var vanilla = event.getBossEvent();
        var view = BARS.get(vanilla);
        if (view == null) {
            return;
        }
        var graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int center = event.getX() + 91;
        int y = event.getY();
        if (event.getIncrement() <= 0) return;
        if (!event.isCanceled()) {
            view.setProgress(vanilla.getProgress());
            event.setCanceled(true);
            overlay().neoforgeCarpet$drawBar(graphics, event.getX(), y, view);
            graphics.drawCenteredString(font, view.title(vanilla.getName()), center, y - 9, 0xFFFFFF);
        }
        // Custom renderers (Cataclysm, Twilight Forest) cancel after drawing their own bar.
        int textY = y + Math.max(8, event.getIncrement() - font.lineHeight - 1);
        int offset = 0;
        for (var line : view.lines(graphics.guiWidth())) {
            graphics.drawCenteredString(font, line, center, textY + offset, 0xFFFFFF);
            offset += font.lineHeight + 1;
        }
        event.setIncrement(event.getIncrement() + offset);
    }

    private static final class Decoration extends BossEvent {
        private final List<Component> rows = new ArrayList<>();
        private final Component tier;
        private Component original;
        private final List<FormattedCharSequence> wrapped = new ArrayList<>();
        private int lastWidth;
        private net.minecraft.locale.Language language;

        private final UUID entityId;

        Decoration(UUID id, UUID entityId, String[] mods) {
            super(id, Component.empty(), mods.length <= 5 ? BossBarColor.GREEN
                    : mods.length <= 10 ? BossBarColor.YELLOW : BossBarColor.RED, BossBarOverlay.PROGRESS);
            this.entityId = entityId;
            String rarity = mods.length <= 5 ? "rare" : mods.length <= 10 ? "ultra" : "infernal";
            tier = Component.translatable("translation.infernalmobs:" + rarity + "Class");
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
                setName(tier.copy().append(" ").append(current));
            }
            return getName();
        }
    }
}
