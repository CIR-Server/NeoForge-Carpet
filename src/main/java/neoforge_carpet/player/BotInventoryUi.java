package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.Map;
import java.util.Set;

public record BotInventoryUi(int containerId, int action, int ticks, float degrees) implements CustomPacketPayload {
    private static final ResourceLocation INSTALL_HINT =
            ResourceLocation.fromNamespaceAndPath(NeoForgeCarpet.MOD_ID, "fake_inventory_install_hint");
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
        event.registrar(NeoForgeCarpet.NETWORK_VERSION).optional().playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer viewer
                    && viewer.containerMenu instanceof BotInventoryMenu menu) {
                menu.applyAction(viewer, payload);
            }
        });
    }

    public static Component text(String key, Object... arguments) {
        return Component.translatable(translationKey(key), arguments);
    }

    static Component textWithFallback(String key, CarpetLanguage language) {
        // Clients without NeoForge Carpet can still read menu feedback.
        return Component.translatableWithFallback(translationKey(key), language.string("player.ui." + key));
    }

    private static String translationKey(String key) {
        return NeoForgeCarpet.MOD_ID + ".player.ui." + key;
    }

    static void showInstallHint(ServerPlayer player, CarpetLanguage language) {
        var hint = Advancement.Builder.advancement()
                .display(Items.BOOK, language.text("player.ui.install_hint"), Component.empty(), null,
                        AdvancementType.TASK, true, false, true)
                .addCriterion("opened", CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()))
                .build(INSTALL_HINT);
        var progress = new AdvancementProgress();
        progress.update(hint.value().requirements());
        progress.grantProgress("opened");
        // A vanilla toast renders above the open inventory. Its entry exists only in the client's packet view.
        player.connection.send(new ClientboundUpdateAdvancementsPacket(false, List.of(hint), Set.of(),
                Map.of(hint.id(), progress)));
        player.connection.send(new ClientboundUpdateAdvancementsPacket(false, List.of(), Set.of(hint.id()), Map.of()));
    }

    static boolean supportedBy(ServerPlayer player) {
        return player.connection.hasChannel(TYPE);
    }

    @Override
    public Type<BotInventoryUi> type() {
        return TYPE;
    }
}
