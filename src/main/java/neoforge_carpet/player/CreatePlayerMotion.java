package neoforge_carpet.player;

import java.lang.reflect.Constructor;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CreatePlayerMotion {
    private static final Constructor<? extends CustomPacketPayload> LIMB_SWING_PACKET = findPacket();

    private CreatePlayerMotion() {
    }

    public static void syncLimbSwing(CarpetPlayer bot, double relativeX, double relativeZ) {
        if (LIMB_SWING_PACKET == null) {
            return;
        }
        float swing = Math.min(1.0F, Mth.sqrt((float) (relativeX * relativeX + relativeZ * relativeZ)) * 4.0F);
        try {
            // Use the same tracking packet as a rider who reports their own movement to Create.
            PacketDistributor.sendToPlayersTrackingEntity(bot,
                    LIMB_SWING_PACKET.newInstance(bot.getId(), bot.position(), swing));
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
