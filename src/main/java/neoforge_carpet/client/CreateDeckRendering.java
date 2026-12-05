package neoforge_carpet.client;

import java.util.HashMap;
import java.util.Map;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.compat.CreateContraptionMotionAccess;
import neoforge_carpet.network.CreateDeckMotionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
public final class CreateDeckRendering {
    private record Sample(int carriage, Vec3 previous, Vec3 feet, long tick) {
    }

    private static final long EXPIRY_TICKS = 12;
    private static final Map<Integer, Sample> samples = new HashMap<>();

    private CreateDeckRendering() {
    }

    public static void receive(CreateDeckMotionPayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || payload.carriageId() < 0 || !Double.isFinite(payload.feet().lengthSqr())) {
            samples.remove(payload.playerId());
            return;
        }
        if (level.getEntity(payload.playerId()) instanceof RemotePlayer player && !player.isPassenger()) {
            var prior = samples.get(payload.playerId());
            var previousFeet = prior == null || prior.carriage() != payload.carriageId() ? payload.feet() : prior.feet();
            samples.put(payload.playerId(), new Sample(payload.carriageId(), previousFeet, payload.feet(), level.getGameTime()));
            player.getPersistentData().putInt("LastOverrideLimbSwingUpdate", 0);
            player.getPersistentData().putFloat("OverrideLimbSwing", Mth.clamp(payload.limbSwing(), 0, 1));
        }
    }

    @SubscribeEvent
    public static void render(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof RemotePlayer player && !player.isPassenger()) {
            Vec3 offset = offset(player, event.getPartialTick());
            if (offset != Vec3.ZERO) {
                event.getPoseStack().translate(offset.x, offset.y, offset.z);
            }
        }
    }

    private static Vec3 offset(RemotePlayer player, float partialTick) {
        Sample sample = samples.get(player.getId());
        if (sample == null) {
            return Vec3.ZERO;
        }
        Entity carriage = player.level().getEntity(sample.carriage());
        if (!(carriage instanceof CreateContraptionMotionAccess motion) || !carriage.isAlive()) {
            return Vec3.ZERO;
        }
        float progress = Mth.clamp(player.level().getGameTime() - sample.tick() + partialTick, 0, 1);
        Vec3 feet = sample.previous().lerp(sample.feet(), progress);
        Vec3 position = motion.neoforgeCarpet$toGlobal(feet, partialTick)
                .add(carriage.getPosition(partialTick).subtract(carriage.position()));
        Vec3 offset = position.subtract(
                Mth.lerp(partialTick, player.xOld, player.getX()),
                Mth.lerp(partialTick, player.yOld, player.getY()),
                Mth.lerp(partialTick, player.zOld, player.getZ()));
        return offset.lengthSqr() <= 64 ? offset : Vec3.ZERO;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (samples.isEmpty()) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            samples.clear();
        } else {
            long now = level.getGameTime();
            samples.entrySet().removeIf(entry -> now - entry.getValue().tick() > EXPIRY_TICKS
                    || !(level.getEntity(entry.getKey()) instanceof RemotePlayer player) || player.isPassenger());
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            samples.clear();
        }
    }
}
