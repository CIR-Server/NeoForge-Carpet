package neoforge_carpet.mixin.rules;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import neoforge_carpet.compat.BoilerMember;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class BoilerTickerMixin {
    @Shadow @Final private BlockEntity blockEntity;
    @Shadow @Final private BlockEntityTicker<?> ticker;
    @Unique private BoilerMember carpet$member;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void carpet$bind(CallbackInfo ci) {
        if (blockEntity instanceof BoilerMember member) carpet$member = member;
    }

    // Leave the ticker registered. Re-evaluate dirty flags before the chunk lookup,
    // profiler and NeoForge time tracker, without touching the removal path.
    @ModifyExpressionValue(method = "tick", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;hasLevel()Z"))
    private boolean carpet$needsTick(boolean loaded) {
        return loaded && (carpet$member == null || !carpet$member.carpet$canSleep(ticker));
    }
}
