package neoforge_carpet.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import neoforge_carpet.NeoForgeCarpet;

import java.util.HashMap;
import java.util.Map;

/** Server -> client snapshot of the rules that only matter on the client. */
public record ClientRulesPayload(Map<String, String> values) implements CustomPacketPayload {
    public static final Type<ClientRulesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "client_rules"));

    public static final StreamCodec<ByteBuf, ClientRulesPayload> STREAM_CODEC =
            StreamCodec.of(ClientRulesPayload::write, ClientRulesPayload::read);

    private static void write(ByteBuf buffer, ClientRulesPayload payload) {
        buffer.writeInt(payload.values.size());
        for (Map.Entry<String, String> entry : payload.values.entrySet()) {
            byte[] key = entry.getKey().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            byte[] value = entry.getValue().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            buffer.writeInt(key.length);
            buffer.writeBytes(key);
            buffer.writeInt(value.length);
            buffer.writeBytes(value);
        }
    }

    private static ClientRulesPayload read(ByteBuf buffer) {
        int size = buffer.readInt();
        if (size < 0 || size > 64) {
            throw new IllegalArgumentException("Invalid client rule payload size " + size);
        }
        Map<String, String> values = new HashMap<>();
        for (int i = 0; i < size; i++) {
            int keyLength = buffer.readInt();
            if (keyLength < 0 || keyLength > 64) {
                throw new IllegalArgumentException("Invalid client rule key length " + keyLength);
            }
            byte[] key = new byte[keyLength];
            buffer.readBytes(key);
            int valueLength = buffer.readInt();
            if (valueLength < 0 || valueLength > 1024) {
                throw new IllegalArgumentException("Invalid client rule value length " + valueLength);
            }
            byte[] value = new byte[valueLength];
            buffer.readBytes(value);
            values.put(new String(key, java.nio.charset.StandardCharsets.UTF_8),
                    new String(value, java.nio.charset.StandardCharsets.UTF_8));
        }
        return new ClientRulesPayload(Map.copyOf(values));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
