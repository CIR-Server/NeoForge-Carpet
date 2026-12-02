package neoforge_carpet.rules.logging;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;

/**
 * Coordinate formatting helpers shared by the TNT and trajectory loggers.
 *
 * <p>Matches Carpet's {@code Messenger.dblt} (one decimal, full value on hover) and
 * {@code Messenger.dblf} (six decimals) so the logged text stays familiar.</p>
 */
final class LogFormat {
    private LogFormat() {
    }

    static MutableComponent shortCoords(ChatFormatting color, double... values) {
        MutableComponent component = Component.literal(" [ ").withStyle(color);
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                component.append(Component.literal(", ").withStyle(color));
            }
            double value = values[i];
            String shown = String.format(Locale.ROOT, "%.1f", value);
            component.append(Component.literal(shown).withStyle(style -> style.withColor(color)
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                            Component.literal(Double.toString(value))))));
        }
        return component.append(Component.literal("  ]").withStyle(color));
    }

    static MutableComponent fullCoords(ChatFormatting color, double... values) {
        MutableComponent component = Component.literal(" [ ").withStyle(color);
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                component.append(Component.literal(", ").withStyle(color));
            }
            component.append(Component.literal(String.format(Locale.ROOT, "%f", values[i])).withStyle(color));
        }
        return component.append(Component.literal(" ]").withStyle(color));
    }
}
