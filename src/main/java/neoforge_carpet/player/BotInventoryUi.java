package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record BotInventoryUi(int containerId, int action, int ticks, float degrees) implements CustomPacketPayload {
    public static final Type<BotInventoryUi> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "inventory_ui"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BotInventoryUi> STREAM_CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.containerId());
                buffer.writeVarInt(payload.action());
                buffer.writeVarInt(payload.ticks());
                buffer.writeFloat(payload.degrees());
            },
            buffer -> new BotInventoryUi(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readFloat()));

    public static void register(RegisterPayloadHandlersEvent event) {
        // Menus and gear use vanilla packets. Only clients with the extension can submit the action form.
        event.registrar("1").optional().playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer viewer
                    && viewer.containerMenu instanceof BotInventoryMenu menu) {
                menu.applyAction(viewer, payload);
            }
        });
    }

    static boolean supportedBy(ServerPlayer player) {
        return player.connection.hasChannel(TYPE);
    }

    @Override
    public Type<BotInventoryUi> type() {
        return TYPE;
    }
}
