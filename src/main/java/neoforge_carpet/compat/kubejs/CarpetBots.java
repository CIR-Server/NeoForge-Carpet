package neoforge_carpet.compat.kubejs;

import com.mojang.brigadier.StringReader;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.command.PlayerCommands;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.EntityPlayerActionPack;
import neoforge_carpet.player.EntityPlayerActionPack.Action;
import neoforge_carpet.player.EntityPlayerActionPack.ActionType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Server-side bindings intended for KubeJS server events and scheduled callbacks. */
public final class CarpetBots {
    private CarpetBots() {
    }

    public static boolean exists(MinecraftServer server, String name) {
        return find(server, name) != null;
    }

    public static boolean spawn(MinecraftServer server, String name, String dimension, double x, double y, double z) {
        return spawn(server, name, dimension, x, y, z, 0, 0);
    }

    public static boolean spawn(MinecraftServer server, String name, String dimension, double x, double y, double z,
                                float yaw, float pitch) {
        if (server == null || !server.isSameThread() || !server.isRunning() || name == null || name.isEmpty() || dimension == null
                || !name.chars().allMatch(c -> StringReader.isAllowedInUnquotedString((char) c))
                || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(dimension);
        ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        return level != null && PlayerCommands.spawn(server.createCommandSourceStack().withSuppressedOutput(), name,
                level, new Vec3(x, y, z), yaw % 360, Math.clamp(pitch, -90, 90), GameType.SURVIVAL, false) != null;
    }

    public static boolean move(MinecraftServer server, String name, String direction) {
        Consumer<EntityPlayerActionPack> move = switch (direction) {
            case "forward" -> pack -> pack.setForward(1).setStrafing(0);
            case "backward" -> pack -> pack.setForward(-1).setStrafing(0);
            case "left" -> pack -> pack.setForward(0).setStrafing(1);
            case "right" -> pack -> pack.setForward(0).setStrafing(-1);
            case "stop" -> EntityPlayerActionPack::stopWalking;
            case null, default -> null;
        };
        return move != null && act(server, name, move);
    }

    public static boolean look(MinecraftServer server, String name, float yaw, float pitch) {
        return Float.isFinite(yaw) && Float.isFinite(pitch) && act(server, name, pack -> pack.look(yaw, pitch));
    }

    public static boolean turn(MinecraftServer server, String name, float yaw, float pitch) {
        return Float.isFinite(yaw) && Float.isFinite(pitch) && act(server, name, pack -> pack.turn(yaw, pitch));
    }

    public static boolean use(MinecraftServer server, String name) {
        return act(server, name, pack -> pack.start(ActionType.USE, Action.once()));
    }

    public static boolean action(MinecraftServer server, String name, String action, String mode) {
        return action(server, name, action, mode, 0);
    }

    public static boolean action(MinecraftServer server, String name, String action, String mode, int ticks) {
        ActionType type = switch (action) {
            case "attack" -> ActionType.ATTACK;
            case "use" -> ActionType.USE;
            case "jump" -> ActionType.JUMP;
            case null, default -> null;
        };
        if (type == null || mode == null) {
            return false;
        }
        return switch (mode) {
            case "once" -> act(server, name, pack -> pack.start(type, Action.once()));
            case "continuous" -> act(server, name, pack -> pack.start(type, Action.continuous()));
            case "interval" -> ticks > 0 && act(server, name, pack -> pack.start(type, Action.interval(ticks)));
            case "stop" -> act(server, name, pack -> pack.start(type, null));
            default -> false;
        };
    }

    public static boolean sneak(MinecraftServer server, String name, boolean enabled) {
        return act(server, name, pack -> pack.setSneaking(enabled));
    }

    public static boolean stop(MinecraftServer server, String name) {
        return act(server, name, EntityPlayerActionPack::stopAll);
    }

    public static boolean disconnect(MinecraftServer server, String name) {
        CarpetPlayer bot = find(server, name);
        if (bot == null || !NeoForgeCarpet.canUsePlayerCommands(server.createCommandSourceStack())) {
            return false;
        }
        bot.kill();
        return true;
    }

    private static boolean act(MinecraftServer server, String name, Consumer<EntityPlayerActionPack> action) {
        CarpetPlayer bot = find(server, name);
        if (bot == null || !NeoForgeCarpet.canUsePlayerCommands(server.createCommandSourceStack())) {
            return false;
        }
        action.accept(bot.actions());
        return true;
    }

    private static CarpetPlayer find(MinecraftServer server, String name) {
        if (server == null || !server.isSameThread() || !server.isRunning() || name == null
                || !(server.getPlayerList().getPlayerByName(name) instanceof CarpetPlayer bot)
                || !bot.isAlive() || bot.isRemoved()) {
            return null;
        }
        return bot;
    }
}
