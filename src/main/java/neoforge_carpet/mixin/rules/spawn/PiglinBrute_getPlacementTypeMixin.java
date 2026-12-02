// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * piglinsSpawningInBastions: piglin brutes have no placement type of their own, so the structure
 * spawn override added by {@code MediumRulesSpawn} could never place them. Force ON_GROUND while the
 * rule is on. Vanilla 1.21.1 {@code SpawnPlacements.getPlacementType} is a plain map lookup, so a
 * HEAD injection with a live rule read keeps toggle behaviour identical to upstream.
 */
@Mixin(SpawnPlacements.class)
public class PiglinBrute_getPlacementTypeMixin {
    @Inject(method = "getPlacementType", at = @At("HEAD"), cancellable = true)
    private static void carpet$getPlacementType(EntityType<?> entityType,
                                                CallbackInfoReturnable<SpawnPlacementType> cir) {
        if (CarpetSettings.piglinsSpawningInBastions.value() && entityType == EntityType.PIGLIN_BRUTE) {
            cir.setReturnValue(SpawnPlacementTypes.ON_GROUND);
        }
    }
}
