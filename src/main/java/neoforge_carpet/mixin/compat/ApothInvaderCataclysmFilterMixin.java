package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drops Cataclysm invader entries while Apotheosis' dynamic registry is being
 * populated. This avoids wrapping the optional Invader return type and removes
 * the candidates before any spawn or boss-spawner selection can see them.
 */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.placebo.reload.DynamicRegistry", remap = false)
abstract class ApothInvaderCataclysmFilterMixin {
    @Shadow
    public abstract String getPath();

    @Inject(method = "register", at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$dropCataclysmInvader(ResourceLocation id, @Coerce Object value,
                                                      CallbackInfo ci) {
        if (!CarpetSettings.apotheosisInvaderCataclysmDisabled.value()
                || !getPath().equals("apothic_invaders")) {
            return;
        }
        try {
            Object entity = value.getClass().getMethod("entity").invoke(value);
            if (entity instanceof EntityType<?> type
                    && BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("cataclysm")) {
                ci.cancel();
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
    }
}
