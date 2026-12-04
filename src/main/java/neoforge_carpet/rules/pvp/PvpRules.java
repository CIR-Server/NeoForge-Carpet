package neoforge_carpet.rules.pvp;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class PvpRules {
    private static final long WINDOW_NANOS = TimeUnit.SECONDS.toNanos(5);
    private static final Map<UUID, AttackWindow> ATTACKS = new HashMap<>();
    private static final Set<Projectile> COUNTED_PROJECTILES = Collections.newSetFromMap(new WeakHashMap<>());
    private static Boolean localPvpBeforeDisable;

    private PvpRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PvpRules::onAttack);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PvpRules::onProjectileDamage);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> ATTACKS.remove(event.getEntity().getUUID()));
        CarpetSettings.pvpControl.onChange(value -> clearAttacks());
    }

    public static float finalDamageLimit(LivingEntity target, Entity source) {
        if (!(target instanceof ServerPlayer victim) || !(source instanceof ServerPlayer attacker) || victim == attacker) {
            return Float.POSITIVE_INFINITY;
        }
        String setting = CarpetSettings.limitedPVPDamage.value();
        if (setting.equals("false")) {
            return Float.POSITIVE_INFINITY;
        }
        return Integer.parseInt(setting);
    }

    public static void applyStartup(MinecraftServer server) {
        boolean disabled = CarpetSettings.disablePVP.value();
        try {
            applyDisable(server, disabled);
        } catch (IOException ex) {
            if (disabled) {
                server.setPvpAllowed(false);
            }
            NeoForgeCarpet.LOGGER.error("Could not save the PvP setting to server.properties at startup", ex);
        }
    }

    public static void changeDisableSetting(MinecraftServer server, boolean disabled, boolean saveDefault) throws IOException {
        var rule = CarpetSettings.disablePVP;
        boolean previous = rule.value();
        boolean previousDefault = rule.startupValue();
        if (saveDefault) {
            rule.apply(disabled);
        } else {
            rule.applyForSession(disabled);
        }
        try {
            applyDisable(server, disabled);
        } catch (IOException ex) {
            try {
                if (saveDefault) {
                    rule.apply(previousDefault);
                }
                if (!saveDefault || previous != previousDefault) {
                    rule.applyForSession(previous);
                }
            } catch (RuntimeException rollback) {
                ex.addSuppressed(rollback);
            }
            throw ex;
        }
    }

    private static void applyDisable(MinecraftServer server, boolean disabled) throws IOException {
        if (server instanceof DedicatedServer dedicated) {
            DedicatedPvpSettings.apply(dedicated, disabled);
        } else if (disabled) {
            if (localPvpBeforeDisable == null) {
                localPvpBeforeDisable = server.isPvpAllowed();
            }
            server.setPvpAllowed(false);
        } else if (localPvpBeforeDisable != null) {
            server.setPvpAllowed(localPvpBeforeDisable);
            localPvpBeforeDisable = null;
        }
    }

    public static void clear() {
        localPvpBeforeDisable = null;
        clearAttacks();
    }

    private static void clearAttacks() {
        ATTACKS.clear();
        COUNTED_PROJECTILES.clear();
    }

    private static void onAttack(AttackEntityEvent event) {
        if (handleAttack(event.getEntity(), event.getTarget(), null)) {
            event.setCanceled(true);
        }
    }

    private static void onProjectileDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer victim && event.getAmount() > 0
                && event.getSource().getDirectEntity() instanceof Projectile projectile
                && event.getSource().getEntity() instanceof Player attacker
                && handleAttack(attacker, victim, projectile)) {
            event.setCanceled(true);
        }
    }

    private static boolean handleAttack(Player source, Entity target, Projectile projectile) {
        if (!(source instanceof ServerPlayer attacker) || !(target instanceof ServerPlayer victim)) {
            return false;
        }
        String mode = CarpetSettings.pvpControl.value();
        if (mode.equals("false") || attacker == victim || attacker.isSpectator() || !victim.isAlive()
                || victim.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                || attacker.connection == null || !isRealPlayer(attacker) || !isRealPlayer(victim)
                || (mode.equals("ops") && attacker.server.getPlayerList().isOp(attacker.getGameProfile()))) {
            return false;
        }
        if (projectile != null && !COUNTED_PROJECTILES.add(projectile)) {
            return false;
        }
        var window = ATTACKS.computeIfAbsent(attacker.getUUID(), key -> new AttackWindow());
        Response response = window.record(System.nanoTime());
        if (response == Response.ALLOW) {
            return false;
        }
        CarpetLanguage language = CarpetLanguage.forClient(attacker);
        if (response == Response.WARN || attacker.server.isSingleplayerOwner(attacker.getGameProfile())) {
            attacker.displayClientMessage(language.text("pvp.warning").withStyle(ChatFormatting.RED), true);
            return response == Response.KICK;
        }
        ATTACKS.remove(attacker.getUUID());
        attacker.connection.disconnect(language.text("pvp.kick"));
        return true;
    }

    private static boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof CarpetPlayer) && !player.isFakePlayer();
    }

    private enum Response {
        ALLOW, WARN, KICK
    }

    private static final class AttackWindow {
        private long previousAttack;
        private long secondPreviousAttack;
        private int recentAttacks;
        private long warningTime;
        private boolean warned;

        Response record(long now) {
            if (warned && now - warningTime < WINDOW_NANOS) {
                return Response.KICK;
            }
            warned = false;
            if (recentAttacks == 2 && now - secondPreviousAttack < WINDOW_NANOS) {
                warningTime = now;
                warned = true;
                recentAttacks = 0;
                return Response.WARN;
            }
            secondPreviousAttack = previousAttack;
            previousAttack = now;
            recentAttacks = Math.min(recentAttacks + 1, 2);
            return Response.ALLOW;
        }
    }
}
