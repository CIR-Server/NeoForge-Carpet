package neoforge_carpet.compat;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

public final class PlotyardGuard {
    private PlotyardGuard() {}

    public static boolean unsafeSpawn(ServerLevel level, BlockPos pos) {
        return CarpetSettings.sableSafeRespawn.value() && ModList.get().isLoaded("sable")
                && SableAccess.reserved(level, pos);
    }

    public static boolean reject(ServerPlayer player, ServerLevel level, double x, double y, double z) {
        if (!CarpetSettings.sablePreventPlotyardTeleport.value() || !ModList.get().isLoaded("sable")
                || !SableAccess.reserved(level, BlockPos.containing(x, y, z))) {
            return false;
        }
        if (player.connection != null) {
            player.sendSystemMessage(CarpetLanguage.forPlayer(player).text("rules.plotyard_blocked"));
        }
        return true;
    }
}
