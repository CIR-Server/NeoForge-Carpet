package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import neoforge_carpet.compat.CreateIdleRetry;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity", remap = false)
abstract class CreateArmSearchMixin {
    @Shadow ArmBlockEntity.Phase phase;
    @Shadow protected boolean redstoneLocked;
    @Shadow protected int lastInputIndex;
    @Unique private CreateIdleRetry carpet$search;

    // Do not delay collection, delivery, redstone callbacks or a round-robin wraparound.
    @WrapOperation(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/mechanicalArm/ArmBlockEntity;searchForItem()V"))
    private void carpet$searchIdleArm(ArmBlockEntity arm, Operation<Void> original) {
        if (redstoneLocked || !CarpetSettings.createBetterMechanicalArm.value()
                || !(arm.getLevel() instanceof ServerLevel level) || arm.isVirtual()) {
            carpet$search = null;
            original.call(arm);
            return;
        }
        if (carpet$search == null) carpet$search = new CreateIdleRetry();
        if (carpet$search.defer(level.getGameTime(), arm.getBlockState())) return;
        int before = lastInputIndex;
        original.call(arm);
        carpet$search.record(lastInputIndex == before && (phase == ArmBlockEntity.Phase.SEARCH_INPUTS
                || phase == ArmBlockEntity.Phase.DANCING));
    }
}
