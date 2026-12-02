// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.helpers.BlockRotator;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Combined Carpet hook for two rules:
 * <ul>
 *     <li>{@code placementRotationFix} - use the body yaw instead of the interpolated head yaw;</li>
 *     <li>{@code flippinCactus} - a cactus in the offhand flips the placement direction
 *     (yaw + 180, pitch inverted).</li>
 * </ul>
 */
@Mixin(Direction.class)
public abstract class DirectionMixin {
    @Redirect(method = "orderedByNearest", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private static float neoforgeCarpet$placementYaw(Entity entity, float partialTicks) {
        float yaw;
        if (!CarpetSettings.placementRotationFix.value()) {
            yaw = entity.getViewYRot(partialTicks);
        } else {
            // Carpet's EntityInterface#getMainYaw: use the body yaw, not the interpolated head yaw.
            yaw = partialTicks == 1.0F ? entity.getYRot() : Mth.lerp(partialTicks, entity.yRotO, entity.getYRot());
        }
        if (BlockRotator.flippinEligibility(entity)) {
            yaw += 180.0F;
        }
        return yaw;
    }

    @Redirect(method = "orderedByNearest", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private static float neoforgeCarpet$placementPitch(Entity entity, float partialTicks) {
        float pitch = entity.getViewXRot(partialTicks);
        return BlockRotator.flippinEligibility(entity) ? -pitch : pitch;
    }
}
