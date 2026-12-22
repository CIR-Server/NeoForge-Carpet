package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import java.util.List;
import neoforge_carpet.compat.CoveredBelt;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.belt.transport.BeltInventory", remap = false)
abstract class CreateBeltCoverMixin implements CoveredBelt {
    @Shadow @Final private BeltBlockEntity belt;
    @Shadow @Final private List<TransportedItemStack> items;
    @Shadow @Final private List<TransportedItemStack> toInsert;
    @Shadow @Final private List<TransportedItemStack> toRemove;
    @Shadow private boolean beltMovementPositive;
    @Unique private boolean carpet$covered;
    @Unique private long carpet$nextCoverCheck;
    @Unique private int carpet$length;

    // This read gates only the movement loop, after Create flushes its insert/remove queues.
    // Keep the original branch for reversals, which must update ordering and notify even when empty.
    @ModifyExpressionValue(method = "tick", require = 0, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lcom/simibubi/create/content/kinetics/belt/BeltBlockEntity;getSpeed()F"))
    private float carpet$skipEmptyMovement(float speed) {
        if (!CarpetSettings.createCoveredBeltOptimization.value() || speed == 0 || !items.isEmpty()
                || !(belt.getLevel() instanceof ServerLevel) || belt.isVirtual()) return speed;
        return beltMovementPositive == (belt.getDirectionAwareBeltMovementSpeed() > 0) ? 0 : speed;
    }

    // Create only attempts pickup on entity contact. Uncontested belts never pay for a scan.
    @Override
    public boolean carpet$blocksLooseItems() {
        if (!items.isEmpty() || !toInsert.isEmpty() || !toRemove.isEmpty()
                || !(belt.getLevel() instanceof ServerLevel level)
                || !CarpetSettings.createCoveredBeltOptimization.value()) {
            carpet$covered = false;
            carpet$nextCoverCheck = 0;
            return false;
        }
        long now = level.getGameTime();
        if (now >= carpet$nextCoverCheck || carpet$length != belt.beltLength) {
            carpet$covered = CoveredBelt.covered(belt, level);
            carpet$length = belt.beltLength;
            carpet$nextCoverCheck = now + (carpet$covered ? 50 : 1);
        }
        return carpet$covered;
    }

    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void carpet$recheckCoveredBelt(CallbackInfo ci) {
        if (carpet$covered) carpet$blocksLooseItems();
    }
}
