package neoforge_carpet.compat;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.network.ClientVersionTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Sends the missing-mod notice two seconds after a player joins. */
public final class MissingModNotice {
    private static final String ISSUES_URL = "https://github.com/CIR-Server/NeoForge-Carpet/issues";
    private static final int DELAY_TICKS = 40;
    private static final int VERSION_DELAY_TICKS = 100;
    private static final Map<UUID, Integer> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> VERSION_PENDING = new ConcurrentHashMap<>();

    private MissingModNotice() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(MissingModNotice::onLogin);
        NeoForge.EVENT_BUS.addListener(MissingModNotice::onTick);
        NeoForge.EVENT_BUS.addListener(MissingModNotice::onLogout);
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PENDING.put(player.getUUID(), player.tickCount + DELAY_TICKS);
            VERSION_PENDING.put(player.getUUID(), player.tickCount + VERSION_DELAY_TICKS);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Integer target = PENDING.get(player.getUUID());
        if (target != null && player.tickCount >= target) {
            PENDING.remove(player.getUUID());
            List<String> missing = RuleModRequirements.missingMods();
            if (!missing.isEmpty()) {
                MutableComponent message = CarpetLanguage.forPlayer(player)
                        .text("rules.missing_mods_notice", String.join(", ", missing))
                        .withStyle(ChatFormatting.GREEN)
                        .append(Component.literal(" [GitHub Issues]")
                                .withStyle(style -> style.withColor(ChatFormatting.GREEN)
                                        .withUnderlined(true)
                                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, ISSUES_URL))));
                player.sendSystemMessage(message);
            }
        }

        Integer versionTarget = VERSION_PENDING.get(player.getUUID());
        if (versionTarget == null || player.tickCount < versionTarget) {
            return;
        }
        VERSION_PENDING.remove(player.getUUID());
        String serverVersion = ModList.get().getModContainerById(NeoForgeCarpet.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("?");
        String clientVersion = ClientVersionTracker.version(player);
        boolean versionMatch = clientVersion != null && clientVersion.equals(serverVersion);
        if (clientVersion == null) {
            NeoForgeCarpet.LOGGER.info(
                    "[Carpet] Player {} has no NeoForge Carpet network channel 1.1.0; continuing without client features.",
                    player.getGameProfile().getName());
        }
        NeoForgeCarpet.LOGGER.info(
                "[Carpet] Player {} login version check: client={}, server={}, match={}",
                player.getGameProfile().getName(),
                clientVersion == null ? "missing_or_old" : clientVersion,
                serverVersion,
                versionMatch);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
        VERSION_PENDING.remove(event.getEntity().getUUID());
    }
}
