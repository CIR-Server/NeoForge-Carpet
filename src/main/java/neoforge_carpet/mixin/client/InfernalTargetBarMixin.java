package neoforge_carpet.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.client.InfernalBossOverlay;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "atomicstryker.infernalmobs.client.OverlayBossBar$InfernalMobsHealthBarGuiOverlay", remap = false)
abstract class InfernalTargetBarMixin {
    @ModifyExpressionValue(method = "render", require = 0, at = @At(value = "INVOKE",
            target = "Latomicstryker/infernalmobs/common/InfernalMobsCore;getIsHealthBarDisabled()Z"))
    private boolean neoforgeCarpet$respectLocalConfig(boolean disabled) {
        InfernalBossOverlay.setNativeBarsEnabled(!disabled);
        return disabled;
    }

    // Filter both the crosshair and its three-second fallback before the temporary
    // bar can be inserted. All non-boss targets continue down the normal path.
    @ModifyExpressionValue(method = "render", require = 0, at = {
            @At(value = "INVOKE", target = "Latomicstryker/infernalmobs/client/OverlayBossBar;getEntityCrosshairOver(FLnet/minecraft/client/Minecraft;)Lnet/minecraft/world/entity/LivingEntity;"),
            @At(value = "FIELD", ordinal = 0, target = "Latomicstryker/infernalmobs/client/OverlayBossBar;retainedTarget:Lnet/minecraft/world/entity/LivingEntity;")
    })
    private LivingEntity neoforgeCarpet$avoidDuplicate(LivingEntity target) {
        return InfernalBossOverlay.replaces(target) ? null : target;
    }
}
