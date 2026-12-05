package neoforge_carpet.mixin.client;

import net.minecraft.client.model.ShulkerModel;
import net.minecraft.client.renderer.blockentity.ShulkerBoxRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShulkerBoxRenderer.class)
public interface ScarpetShulkerRendererAccess {
    @Accessor("model")
    ShulkerModel<?> neoforgeCarpet$model();
}
