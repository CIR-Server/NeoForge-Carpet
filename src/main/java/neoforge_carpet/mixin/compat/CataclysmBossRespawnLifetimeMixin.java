package neoforge_carpet.mixin.compat;

import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.metrics.lifetime.SpawnSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.blockentities.Boss_Respawn_Spawner_Block_Entity", remap = false)
abstract class CataclysmBossRespawnLifetimeMixin {
    @ModifyArg(method = "spawnMyBoss", index = 0, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private Entity neoforgeCarpet$recordMobSource(Entity entity) {
        LifetimeTracker.markMobSpawn(entity, SpawnSource.SUMMONED);
        return entity;
    }
}
