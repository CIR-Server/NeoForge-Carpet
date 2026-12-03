package neoforge_carpet.rules.logging;

import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
public final class TNTLogHelper {
    public boolean initialized;
    private double primedX;
    private double primedY;
    private double primedZ;
    private Vec3 primedAngle = Vec3.ZERO;
    private static long lastGametime = 0L;
    private static int tntCount = 0;

    public interface TrackedTnt {
        void neoforgeCarpet$capturePriming();

        void neoforgeCarpet$logDetonation();
    }

    static void onEntityJoined(EntityJoinLevelEvent event) {
        if (MetricsHud.isActive(Kind.TNT) && !event.getLevel().isClientSide()
                && event.getEntity() instanceof TrackedTnt tnt) {
            tnt.neoforgeCarpet$capturePriming();
        }
    }

    /**
     * Runs when the TNT is primed. Expects the position and motion angle of the TNT.
     */
    public void onPrimed(double x, double y, double z, Vec3 motion) {
        primedX = x;
        primedY = y;
        primedZ = z;
        primedAngle = motion == null ? Vec3.ZERO : motion;
        initialized = true;
    }

    /**
     * Runs when the TNT explodes. Expects the position of the TNT.
     */
    public void onExploded(double x, double y, double z, long gametime) {
        if (lastGametime != gametime) {
            tntCount = 0;
            lastGametime = gametime;
        }
        tntCount++;
        int count = tntCount;
        MetricsHud.log(Kind.TNT, option -> switch (option) {
            case "brief" -> new Component[]{Component.empty()
                    .append(Component.literal("P ").withStyle(ChatFormatting.GREEN))
                    .append(LogFormat.shortCoords(ChatFormatting.GREEN, primedX, primedY, primedZ))
                    .append(Component.literal("  ").withStyle(ChatFormatting.WHITE))
                    .append(LogFormat.shortCoords(ChatFormatting.WHITE, primedAngle.x, primedAngle.y, primedAngle.z))
                    .append(Component.literal("  E ").withStyle(ChatFormatting.RED))
                    .append(LogFormat.shortCoords(ChatFormatting.RED, x, y, z))};
            case "full" -> new Component[]{Component.empty()
                    .append(Component.literal("#" + count).withStyle(ChatFormatting.RED))
                    .append(Component.literal(" @" + gametime).withStyle(ChatFormatting.LIGHT_PURPLE))
                    .append(Component.literal(" : ").withStyle(ChatFormatting.GREEN))
                    .append(Component.literal("P ").withStyle(ChatFormatting.GREEN))
                    .append(LogFormat.fullCoords(ChatFormatting.GREEN, primedX, primedY, primedZ))
                    .append(Component.literal("  ").withStyle(ChatFormatting.WHITE))
                    .append(LogFormat.fullCoords(ChatFormatting.WHITE, primedAngle.x, primedAngle.y, primedAngle.z))
                    .append(Component.literal("  E ").withStyle(ChatFormatting.RED))
                    .append(LogFormat.fullCoords(ChatFormatting.RED, x, y, z))};
            default -> null;
        });
    }
}
