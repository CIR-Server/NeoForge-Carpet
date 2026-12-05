package neoforge_carpet.client;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.script.utils.ShapesRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.ListTag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = NeoForgeCarpet.MOD_ID, value = Dist.CLIENT)
public final class ScarpetClientShapes {
    private static ShapesRenderer renderer;

    private ScarpetClientShapes() {
    }

    // Payload handlers run on the client main thread by default.
    public static void receive(ListTag shapes) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        if (renderer == null) {
            renderer = new ShapesRenderer(client);
        }
        renderer.addShapes(shapes);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (renderer != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            renderer.render(event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }

    @SubscribeEvent
    public static void unloadLevel(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) {
            renderer = null;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        renderer = null;
    }
}
