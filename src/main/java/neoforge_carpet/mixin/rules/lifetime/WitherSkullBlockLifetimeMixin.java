package neoforge_carpet.mixin.rules.lifetime;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.metrics.lifetime.SpawnSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.WitherSkullBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(WitherSkullBlock.class)
abstract class WitherSkullBlockLifetimeMixin {
    @ModifyArg(method = "checkSpawn(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/SkullBlockEntity;)V", index = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private static Entity neoforgeCarpet$recordMobSource(Entity entity) {
        LifetimeTracker.markMobSpawn(entity, SpawnSource.SUMMONED);
        return entity;
    }
}
