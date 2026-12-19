package neoforge_carpet.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.Collection;
import neoforge_carpet.client.InfernalBossOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BossHealthOverlay.class)
abstract class InfernalBossOverlayMixin {
    @Unique private InfernalBossOverlay.Frame neoforgeCarpet$frame;

    @WrapMethod(method = "render")
    private void neoforgeCarpet$renderGroup(GuiGraphics graphics, Operation<Void> render) {
        if (!InfernalBossOverlay.enabled() || neoforgeCarpet$frame != null) {
            render.call(graphics);
            return;
        }
        try (var frame = new InfernalBossOverlay.Frame()) {
            neoforgeCarpet$frame = frame;
            render.call(graphics);
            frame.draw(graphics);
        } finally {
            neoforgeCarpet$frame = null;
        }
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;values()Ljava/util/Collection;"))
    private Collection<LerpingBossEvent> neoforgeCarpet$order(Collection<LerpingBossEvent> bars) {
        return neoforgeCarpet$frame == null ? bars : neoforgeCarpet$frame.arrange(bars);
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/client/ClientHooks;onCustomizeBossEventProgress("
                    + "Lnet/minecraft/client/gui/GuiGraphics;Lcom/mojang/blaze3d/platform/Window;"
                    + "Lnet/minecraft/client/gui/components/LerpingBossEvent;III)"
                    + "Lnet/neoforged/neoforge/client/event/CustomizeGuiOverlayEvent$BossEventProgress;"))
    private BossEventProgress neoforgeCarpet$trackRow(BossEventProgress event) {
        if (neoforgeCarpet$frame != null) neoforgeCarpet$frame.record(event);
        return event;
    }
}
