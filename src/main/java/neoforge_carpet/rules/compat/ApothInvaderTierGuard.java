package neoforge_carpet.rules.compat;

import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;

/** Blocks invaders when a nearby player is still at the Haven world tier. */
public final class ApothInvaderTierGuard {
    private static final double RADIUS = 64.0D;

    private ApothInvaderTierGuard() {
    }

    public static boolean blocked(ServerLevel level, Vec3 position, Player contextPlayer) {
        String mode = CarpetSettings.apothInvaderSpawnNearHavenDisabled.value();
        if (mode.equals("false")) {
            return false;
        }
        if (mode.equals("overworld") && level.dimension() != Level.OVERWORLD) {
            return false;
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(position) <= RADIUS * RADIUS && isHaven(player)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHaven(Player player) {
        if (player instanceof CarpetPlayer) {
            return false;
        }
        try {
            Class<?> tierClass = Class.forName("dev.shadowsoffire.apotheosis.tiers.WorldTier");
            Method getTier = tierClass.getMethod("getTier", Player.class);
            Object tier = getTier.invoke(null, player);
            return tier instanceof Enum<?> value && value.name().equals("HAVEN");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            return false;
        }
    }
}
