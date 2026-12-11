package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.stream.Collectors;

/** Client -> server mod version and installed mod ids (Hello). */
public record ClientVersionPayload(String version, String mods) implements CustomPacketPayload {
    public static final Type<ClientVersionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "client_version"));
    public static final StreamCodec<ByteBuf, ClientVersionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ClientVersionPayload::version,
            ByteBufCodecs.STRING_UTF8, ClientVersionPayload::mods,
            ClientVersionPayload::new);

    public static String localVersion() {
        return ModList.get().getModContainerById(NeoForgeCarpet.MOD_ID).orElseThrow()
                .getModInfo().getVersion().toString();
    }

    public static ClientVersionPayload local() {
        return new ClientVersionPayload(localVersion(), ModList.get().getMods().stream()
                .map(info -> info.getModId()).collect(Collectors.joining(",")));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional()
                .playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ClientVersionTracker.record(player, payload.version(), payload.mods());
                    }
                })
                .playToClient(ServerHiPayload.TYPE, ServerHiPayload.STREAM_CODEC, ServerHiPayload::handle);
    }

    @Override
    public Type<ClientVersionPayload> type() {
        return TYPE;
    }
}
