package neoforge_carpet.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A generic log helper for logging the trajectory of things like falling blocks and throwables.
 *
 * <p>Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
 * "brief" prints one chat line per 20 sampled ticks with the full coordinates on hover,
 * "full" prints one line per tick.</p>
 */
public final class TrajectoryLogHelper {
    private static final int MAX_TICKS_PER_LINE = 20;

    private final Kind kind;
    private boolean doLog;
    private final List<Vec3> positions = new ArrayList<>();
    private final List<Vec3> motions = new ArrayList<>();

    public TrajectoryLogHelper(Kind kind) {
        this.kind = kind;
        this.doLog = MetricsHud.isActive(kind);
    }

    public void onTick(double x, double y, double z, Vec3 velocity) {
        if (!doLog) {
            return;
        }
        positions.add(new Vec3(x, y, z));
        motions.add(velocity == null ? Vec3.ZERO : velocity);
    }

    public void onFinish() {
        if (!doLog) {
            return;
        }
        doLog = false;
        if (positions.isEmpty()) {
            return;
        }
        MetricsHud.log(kind, option -> switch (option) {
            case "brief" -> briefMessages();
            case "full" -> fullMessages();
            default -> null;
        });
    }

    private Component[] briefMessages() {
        List<Component> messages = new ArrayList<>();
        MutableComponent line = Component.empty();
        for (int i = 0; i < positions.size(); i++) {
            line.append(briefMarker(i));
            if (((i + 1) % MAX_TICKS_PER_LINE) == 0 || i == positions.size() - 1) {
                messages.add(line);
                line = Component.empty();
            }
        }
        if (!line.getSiblings().isEmpty()) {
            messages.add(line);
        }
        return messages.toArray(new Component[0]);
    }

    private MutableComponent briefMarker(int tick) {
        Vec3 pos = positions.get(tick);
        Vec3 mot = motions.get(tick);
        String tooltip = String.format(Locale.ROOT,
                "Tick: %d\nx: %f\ny: %f\nz: %f\n------------\nmx: %f\nmy: %f\nmz: %f",
                tick, pos.x, pos.y, pos.z, mot.x, mot.y, mot.z);
        return Component.literal(" x").withStyle(style -> style.withColor(ChatFormatting.WHITE)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(tooltip))));
    }

    private Component[] fullMessages() {
        List<Component> messages = new ArrayList<>();
        messages.add(Component.literal("---------").withStyle(ChatFormatting.WHITE));
        for (int i = 0; i < positions.size(); i++) {
            Vec3 pos = positions.get(i);
            Vec3 mot = motions.get(i);
            messages.add(Component.empty()
                    .append(Component.literal(String.format(Locale.ROOT, "tick: %3d pos", i))
                            .withStyle(ChatFormatting.WHITE))
                    .append(LogFormat.fullCoords(ChatFormatting.WHITE, pos.x, pos.y, pos.z))
                    .append(Component.literal("   mot").withStyle(ChatFormatting.WHITE))
                    .append(LogFormat.fullCoords(ChatFormatting.WHITE, mot.x, mot.y, mot.z)));
        }
        return messages.toArray(new Component[0]);
    }
}
