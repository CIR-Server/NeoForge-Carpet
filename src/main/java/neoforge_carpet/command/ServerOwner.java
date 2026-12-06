package neoforge_carpet.command;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

public final class ServerOwner extends SavedData {
    private static final String FILE_ID = "neoforge_carpet_server_owner";
    private static final Factory<ServerOwner> FACTORY = new Factory<>(ServerOwner::new, ServerOwner::load);

    private UUID playerId;
    private String playerName;

    private ServerOwner() {
    }

    static ServerOwner get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
    }

    public static boolean canManage(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player
                && source.source == player
                && isRealPlayer(player)
                && player.getUUID().equals(get(source.getServer()).playerId);
    }

    static boolean isRealPlayer(ServerPlayer player) {
        return !(player instanceof CarpetPlayer) && !player.isFakePlayer();
    }

    UUID replace(GameProfile profile) {
        UUID previous = playerId;
        playerId = profile.getId();
        playerName = profile.getName();
        setDirty();
        return previous;
    }

    String name(MinecraftServer server) {
        if (playerId == null) {
            return null;
        }
        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
        return online == null ? playerName : online.getGameProfile().getName();
    }

    private static ServerOwner load(CompoundTag tag, HolderLookup.Provider registries) {
        var owner = new ServerOwner();
        if (tag.hasUUID("Player")) {
            owner.playerId = tag.getUUID("Player");
            owner.playerName = tag.getString("Name");
        }
        return owner;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        if (playerId != null) {
            tag.putUUID("Player", playerId);
            tag.putString("Name", playerName);
        }
        return tag;
    }
}
