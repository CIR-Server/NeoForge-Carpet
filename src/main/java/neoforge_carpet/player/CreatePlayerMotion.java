package neoforge_carpet.player;

import java.lang.reflect.Constructor;
import java.util.Set;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.ChunkMapTrackedEntityAccess;
import neoforge_carpet.mixin.TrackedEntityRecipientsAccess;
import neoforge_carpet.network.CreateDeckMotionPayload;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CreatePlayerMotion {
    private static final Constructor<? extends CustomPacketPayload> LIMB_SWING_PACKET = findPacket();

    private CreatePlayerMotion() {
    }

    public static void syncLimbSwing(CarpetPlayer bot, double relativeX, double relativeZ) {
        if (LIMB_SWING_PACKET != null) {
            PacketDistributor.sendToPlayersTrackingEntity(bot, limbSwingPacket(bot, limbSwing(relativeX, relativeZ)));
        }
    }

    public static void syncDeck(CarpetPlayer bot, Entity carriage, Vec3 localFeet,
                                double relativeX, double relativeZ, boolean moved) {
        float swing = limbSwing(relativeX, relativeZ);
        if (!moved && swing == 0 && bot.level().getGameTime() % 5 != 0) {
            return;
        }
        var packet = new ClientboundCustomPayloadPacket(new CreateDeckMotionPayload(
                bot.getId(), carriage.getId(), localFeet, swing));
        ClientboundCustomPayloadPacket fallback = null;
        for (var recipient : trackers(bot)) {
            if (recipient.getPlayer().connection.hasChannel(CreateDeckMotionPayload.TYPE)) {
                recipient.send(packet);
            } else if (moved && LIMB_SWING_PACKET != null) {
                if (fallback == null) {
                    fallback = new ClientboundCustomPayloadPacket(limbSwingPacket(bot, swing));
                }
                recipient.send(fallback);
            }
        }
    }

    public static void stopDeck(CarpetPlayer bot) {
        var packet = new ClientboundCustomPayloadPacket(new CreateDeckMotionPayload(bot.getId(), -1, Vec3.ZERO, 0));
        for (var recipient : trackers(bot)) {
            if (recipient.getPlayer().connection.hasChannel(CreateDeckMotionPayload.TYPE)) {
                recipient.send(packet);
            }
        }
    }

    private static Set<ServerPlayerConnection> trackers(CarpetPlayer bot) {
        var chunkMap = (ChunkMapTrackedEntityAccess) bot.serverLevel().getChunkSource().chunkMap;
        if (chunkMap.neoforgeCarpet$trackedEntities().get(bot.getId()) instanceof TrackedEntityRecipientsAccess entry) {
            return entry.neoforgeCarpet$trackingConnections();
        }
        return Set.of();
    }

    private static float limbSwing(double x, double z) {
        return Math.min(1.0F, Mth.sqrt((float) (x * x + z * z)) * 4.0F);
    }

    private static CustomPacketPayload limbSwingPacket(CarpetPlayer bot, float swing) {
        try {
            return LIMB_SWING_PACKET.newInstance(bot.getId(), bot.position(), swing);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not create the Create limb swing update", ex);
        }
    }

    private static Constructor<? extends CustomPacketPayload> findPacket() {
        try {
            return Class.forName("com.simibubi.create.content.contraptions.sync.LimbSwingUpdatePacket")
                    .asSubclass(CustomPacketPayload.class).getConstructor(int.class, Vec3.class, float.class);
        } catch (ReflectiveOperationException | LinkageError ex) {
            NeoForgeCarpet.LOGGER.warn("Create limb swing packet is unavailable", ex);
            return null;
        }
    }
}
