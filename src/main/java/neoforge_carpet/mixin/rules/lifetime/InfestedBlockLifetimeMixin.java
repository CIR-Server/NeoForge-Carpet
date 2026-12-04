package neoforge_carpet.mixin.rules.lifetime;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.metrics.lifetime.SpawnSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.InfestedBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(InfestedBlock.class)
abstract class InfestedBlockLifetimeMixin {
    @ModifyArg(method = "spawnInfestation", index = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private Entity neoforgeCarpet$recordMobSource(Entity entity) {
        LifetimeTracker.markMobSpawn(entity, SpawnSource.INFESTED_BLOCK_BREAK);
        return entity;
    }
}
