package neoforge_carpet.mixin.rules.logging;

import io.netty.channel.ChannelHandlerContext;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import neoforge_carpet.metrics.PacketCounter;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ported from Carpet: NeoForged 1.0.8's {@code Connection_packetCounterMixin} (MIT).
 *
 * <p>1.21.1 still routes every outgoing packet through the private
 * {@code Connection.sendPacket(Packet, PacketSendListener, boolean)} (verified with javap;
 * {@code send(...)} calls it) and every incoming packet through
 * {@code channelRead0(ChannelHandlerContext, Packet)}, so the upstream hooks apply
 * unchanged. Neither method is remapped away by NeoForge. Unlike upstream the counters
 * are only touched while a packets subscriber exists ({@code isNeeded} semantics).</p>
 */
@Mixin(Connection.class)
public abstract class ConnectionPacketCounterMixin {
    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V",
            at = @At("HEAD"))
    private void carpetPacketInCount(ChannelHandlerContext context, Packet<?> packet, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.PACKETS)) {
            PacketCounter.totalIn++;
        }
    }

    @Inject(method = "sendPacket(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;Z)V",
            at = @At("HEAD"))
    private void carpetPacketOutCount(Packet<?> packet, PacketSendListener listener, boolean flush, CallbackInfo ci) {
        if (MetricsHud.isActive(Kind.PACKETS)) {
            PacketCounter.totalOut++;
        }
    }
}
