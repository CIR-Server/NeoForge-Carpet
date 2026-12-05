package neoforge_carpet.compat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class CreateLoginNotices {
    private static final long DELAY_NANOS = TimeUnit.SECONDS.toNanos(2);
    private static final String PROJECT_URL = "https://github.com/CIR-Server/NeoForge-Carpet";

    private final boolean createLoaded;
    private final boolean cirAdditionLoaded;
    private final Map<UUID, Long> pending = new HashMap<>();

    private CreateLoginNotices(boolean createLoaded, boolean cirAdditionLoaded) {
        this.createLoaded = createLoaded;
        this.cirAdditionLoaded = cirAdditionLoaded;
    }

    public static void register() {
        ModList mods = ModList.get();
        boolean createLoaded = mods.isLoaded("create");
        boolean cirAdditionLoaded = mods.isLoaded("create_cir_addition");
        if (!createLoaded && !cirAdditionLoaded) {
            return;
        }

        var notices = new CreateLoginNotices(createLoaded, cirAdditionLoaded);
        NeoForge.EVENT_BUS.addListener(notices::onLogin);
        NeoForge.EVENT_BUS.addListener(notices::tick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                notices.pending.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> notices.pending.clear());
    }

    private void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isRealPlayer(player)) {
            pending.put(player.getUUID(), System.nanoTime() + DELAY_NANOS);
        }
    }

    private void tick(ServerTickEvent.Post event) {
        if (pending.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        var players = event.getServer().getPlayerList();
        var notices = pending.entrySet().iterator();
        while (notices.hasNext()) {
            var notice = notices.next();
            if (now - notice.getValue() < 0) {
                continue;
            }
            ServerPlayer player = players.getPlayer(notice.getKey());
            notices.remove();
            if (player != null && isRealPlayer(player)) {
                sendNotices(player);
            }
        }
    }

    private void sendNotices(ServerPlayer player) {
        CarpetLanguage language = CarpetLanguage.forPlayer(player);
        if (createLoaded) {
            for (String line : language.string("login.create.body").split("\n", -1)) {
                if (!line.isBlank()) {
                    player.sendSystemMessage(Component.literal(line));
                }
            }
            Component project = Component.literal(PROJECT_URL).withStyle(style -> style
                    .withColor(ChatFormatting.AQUA)
                    .withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, PROJECT_URL)));
            player.sendSystemMessage(language.text("login.create.link", project));
        }
        if (cirAdditionLoaded) {
            for (String line : language.string("login.cir_addition").split("\n", -1)) {
                if (!line.isBlank()) {
                    player.sendSystemMessage(Component.literal(line));
                }
            }
        }
    }

    private static boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof CarpetPlayer) && !player.isFakePlayer();
    }
}
