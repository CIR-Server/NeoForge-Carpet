package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Optional play-phase Hi. Reply on the connection that sent the request, including on reconnect. */
public record ServerHiPayload(String version) implements CustomPacketPayload {
    public static final Type<ServerHiPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "server_hi"));
    public static final StreamCodec<ByteBuf, ServerHiPayload> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(ServerHiPayload::new, ServerHiPayload::version);

    static void handle(ServerHiPayload hi, IPayloadContext context) {
        if (!context.listener().hasChannel(ClientVersionPayload.TYPE)) return;
        try {
            context.reply(ClientVersionPayload.local());
        } catch (RuntimeException failure) {
            // A later Hi retries the exchange after the play listener becomes ready.
            NeoForgeCarpet.LOGGER.debug("Could not reply to Carpet Hi from {}", hi.version(), failure);
        }
    }

    @Override
    public Type<ServerHiPayload> type() {
        return TYPE;
    }
}
