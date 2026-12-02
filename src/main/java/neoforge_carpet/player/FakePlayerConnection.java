package neoforge_carpet.player;

import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;

// Based on the Fabric Carpet fake connection and NeoForged's packet sink.
final class FakePlayerConnection extends Connection {
    private final EmbeddedChannel channel = new EmbeddedChannel();

    FakePlayerConnection() {
        super(PacketFlow.SERVERBOUND);
        ((ConnectionChannelAccessor) (Connection) this).neoforgeCarpet$setChannel(channel);
    }

    void release() {
        channel.finishAndReleaseAll();
    }

    @Override
    public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocol, T listener) {
    }

    @Override
    public void setListenerForServerboundHandshake(PacketListener listener) {
    }

    @Override
    public void setReadOnly() {
    }

    @Override
    public void handleDisconnection() {
    }

    @Override
    public void send(Packet<?> packet, PacketSendListener listener, boolean flush) {
    }
}
