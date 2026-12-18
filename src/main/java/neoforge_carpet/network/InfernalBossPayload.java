package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.client.InfernalBossOverlay;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Decoration only. Vanilla still owns visibility, health, music, fog and removal. */
public record InfernalBossPayload(UUID barId, UUID entityId, String modifiers) implements CustomPacketPayload {
    public static final Type<InfernalBossPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "infernal_boss"));
    public static final StreamCodec<ByteBuf, InfernalBossPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, InfernalBossPayload::barId,
            UUIDUtil.STREAM_CODEC, InfernalBossPayload::entityId,
            ByteBufCodecs.stringUtf8(1024), InfernalBossPayload::modifiers, InfernalBossPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional().playToClient(TYPE, STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> InfernalBossOverlay.receive(payload)));
    }

    public void send(ServerPlayer player) {
        if (player.connection.hasChannel(TYPE)) {
            PacketDistributor.sendToPlayer(player, this);
        }
    }

    @Override
    public Type<InfernalBossPayload> type() {
        return TYPE;
    }
}
