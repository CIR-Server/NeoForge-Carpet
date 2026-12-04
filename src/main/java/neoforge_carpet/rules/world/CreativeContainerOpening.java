package neoforge_carpet.rules.world;

import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class CreativeContainerOpening {
    private CreativeContainerOpening() {
    }

    public static boolean bypassesObstruction(Player player) {
        return CarpetSettings.creativeOpenContainerForcibly.value()
                && player instanceof ServerPlayer && player.isCreative()
                && !(player instanceof CarpetPlayer) && !player.isFakePlayer();
    }
}
