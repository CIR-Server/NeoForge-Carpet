package neoforge_carpet.mixin.client;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(BossHealthOverlay.class)
public interface BossHealthOverlayAccess {
    @Accessor("events")
    Map<UUID, LerpingBossEvent> neoforgeCarpet$events();

    @Invoker("drawBar")
    void neoforgeCarpet$drawBar(GuiGraphics graphics, int x, int y, BossEvent event);
}
