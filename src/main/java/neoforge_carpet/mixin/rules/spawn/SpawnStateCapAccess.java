package neoforge_carpet.mixin.rules.spawn;

import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(NaturalSpawner.SpawnState.class)
public interface SpawnStateCapAccess {
    @Invoker("canSpawnForCategory")
    boolean neoforgeCarpet$canSpawnForCategory(MobCategory category, ChunkPos chunk);
}
