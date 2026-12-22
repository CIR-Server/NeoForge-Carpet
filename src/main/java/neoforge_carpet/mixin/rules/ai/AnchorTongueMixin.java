package neoforge_carpet.mixin.rules.ai;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import neoforge_carpet.rules.ai.AnchorChunk;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.ShootTongue;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ShootTongue.class)
abstract class AnchorTongueMixin {
    // Vanilla uses a discarded path to check whether a tongue can reach prey.
    // A denied path would blacklist edible magma cubes, including for seated frogs.
    @WrapMethod(method = "canPathfindToTarget")
    private boolean carpet$tongueProbe(Frog frog, LivingEntity target, Operation<Boolean> original) {
        if (!CarpetSettings.ae2SpatialAnchorNoSpawning.value()) return original.call(frog, target);
        var probe = (AnchorChunk.Probe) frog.getNavigation();
        probe.carpet$tongueCheck(true);
        try {
            return original.call(frog, target);
        } finally {
            probe.carpet$tongueCheck(false);
        }
    }
}
