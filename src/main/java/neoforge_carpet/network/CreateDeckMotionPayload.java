package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.client.CreateDeckRendering;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Tracks the supported bot's feet and walk animation in carriage coordinates. */
public record CreateDeckMotionPayload(int playerId, int carriageId, Vec3 feet, float limbSwing)
        implements CustomPacketPayload {
    public static final Type<CreateDeckMotionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "create_deck_motion"));
    private static final StreamCodec<ByteBuf, Vec3> VEC3 = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);
    public static final StreamCodec<ByteBuf, CreateDeckMotionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CreateDeckMotionPayload::playerId,
            ByteBufCodecs.VAR_INT, CreateDeckMotionPayload::carriageId,
            VEC3, CreateDeckMotionPayload::feet,
            ByteBufCodecs.FLOAT, CreateDeckMotionPayload::limbSwing, CreateDeckMotionPayload::new);

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional()
                .playToClient(TYPE, STREAM_CODEC, (payload, context) -> CreateDeckRendering.receive(payload));
    }

    @Override
    public Type<CreateDeckMotionPayload> type() {
        return TYPE;
    }
}
