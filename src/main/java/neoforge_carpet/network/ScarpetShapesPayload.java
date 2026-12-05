package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.client.ScarpetClientShapes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional play payload for the same NBT shape descriptions that Scarpet builds on the server. */
public record ScarpetShapesPayload(ListTag shapes) implements CustomPacketPayload {
    public static final int MAX_SHAPES = 1000;
    // Leave room in the vanilla clientbound payload limit for the NBT wrapper and packet headers.
    public static final int MAX_NBT_SIZE = 768 * 1024;
    public static final Type<ScarpetShapesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "scarpet_shapes"));
    public static final StreamCodec<ByteBuf, ScarpetShapesPayload> STREAM_CODEC =
            ByteBufCodecs.TAG.map(ScarpetShapesPayload::decode, ScarpetShapesPayload::shapes);

    private static ScarpetShapesPayload decode(Tag data) {
        if (!(data instanceof ListTag shapes) || shapes.size() > MAX_SHAPES
                || (!shapes.isEmpty() && shapes.getElementType() != CompoundTag.TAG_COMPOUND)) {
            throw new DecoderException("Invalid Scarpet shape list");
        }
        return new ScarpetShapesPayload(shapes);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional()
                .playToClient(TYPE, STREAM_CODEC, (payload, context) -> ScarpetClientShapes.receive(payload.shapes()));
    }

    @Override
    public Type<ScarpetShapesPayload> type() {
        return TYPE;
    }
}
