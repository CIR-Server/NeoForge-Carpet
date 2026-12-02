package neoforge_carpet.player;

import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.RelativeMovement;

import java.util.Set;

// Adapted from Carpet: NeoForged's NetHandlerPlayServerFake.
public final class FakePlayerNetHandler extends ServerGamePacketListenerImpl {
    public FakePlayerNetHandler(MinecraftServer server, Connection connection, CarpetPlayer player,
                                CommonListenerCookie cookie) {
        super(server, connection, player, cookie);
    }

    @Override
    public void send(Packet<?> packet) {
    }

    @Override
    public void send(Packet<?> packet, PacketSendListener listener) {
    }

    @Override
    public void disconnect(Component reason) {
        if (player instanceof CarpetPlayer fake) {
            boolean duplicate = reason.getContents() instanceof TranslatableContents translated
                    && translated.getKey().equals("multiplayer.disconnect.duplicate_login");
            fake.disconnect(reason, duplicate);
        }
    }

    @Override
    public void disconnect(DisconnectionDetails details) {
        disconnect(details.reason());
    }

    @Override
    public void onDisconnect(DisconnectionDetails details) {
        try {
            super.onDisconnect(details);
        } finally {
            if (getConnection() instanceof FakePlayerConnection fakeConnection) {
                fakeConnection.release();
            }
        }
    }

    @Override
    public void teleport(double x, double y, double z, float yaw, float pitch, Set<RelativeMovement> flags) {
        super.teleport(x, y, z, yaw, pitch, flags);
        if (player.serverLevel().getPlayerByUUID(player.getUUID()) != null) {
            resetPosition();
            player.serverLevel().getChunkSource().move(player);
        }
    }
}
