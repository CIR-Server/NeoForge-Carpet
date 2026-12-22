package neoforge_carpet.mixin.rules.spawn;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.commands.NaturalSpawnCollision;
import neoforge_carpet.rules.commands.FastTravelSpawning;
import neoforge_carpet.rules.commands.PerimeterMobEvents;
import neoforge_carpet.rules.commands.PerimeterSpawning;
import neoforge_carpet.rules.commands.SpawnCandidate;
import neoforge_carpet.rules.commands.SpawnControls;
import neoforge_carpet.rules.commands.SpawnTracking;
import neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.class)
abstract class NaturalSpawnerControlsMixin {
    private static final String SPAWN_POSITION = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V";

    @Inject(method = "spawnForChunk", at = @At("HEAD"), cancellable = true)
    private static void carpet$skipNaturalPass(ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState state,
            boolean enemies, boolean friendlies, boolean periodic, CallbackInfo ci) {
        if (SpawnControls.isMocking()) return;
        if (Ae2AnchorSpawning.blocked(level, chunk.getPos().toLong())) {
            ci.cancel();
            return;
        }
        // Visit the travel check first so a cooled-down mountain is still observed.
        if (CarpetSettings.noSpawningWhileMovingFast.value() && FastTravelSpawning.skip(level, chunk)) {
            ci.cancel();
            return;
        }
        if (CarpetSettings.perimeterSpawnOptimization.value() && PerimeterSpawning.coolingDown(chunk, level.getGameTime())
                && !SpawnTracking.isActive(level.getServer())) ci.cancel();
    }

    @Inject(method = "isValidSpawnPostitionForType", at = @At("HEAD"), cancellable = true)
    private static void carpet$automaticHostiles(ServerLevel level, MobCategory category, StructureManager structures,
            ChunkGenerator generator, MobSpawnSettings.SpawnerData data, BlockPos.MutableBlockPos pos,
            double distance, CallbackInfoReturnable<Boolean> cir) {
        if (category == MobCategory.MONSTER && PerimeterMobEvents.blocked(level, pos, data.type, true, MobSpawnType.NATURAL)) {
            cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = SPAWN_POSITION, at = @At(value = "NEW", target = "()Lnet/minecraft/core/BlockPos$MutableBlockPos;"))
    private static BlockPos.MutableBlockPos carpet$spawnCandidate(Operation<BlockPos.MutableBlockPos> original) {
        return CarpetSettings.lagFreeSpawning.value() ? new SpawnCandidate() : original.call();
    }

    @ModifyExpressionValue(method = "getRandomSpawnMobAt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"))
    private static Holder<Biome> carpet$sampledBiome(Holder<Biome> biome, @Local(argsOnly = true) ServerLevel level,
                                                       @Local(argsOnly = true) BlockPos pos) {
        if (pos instanceof SpawnCandidate sample) sample.remember(level, biome);
        return biome;
    }

    // Vanilla accepts an optional biome. Reuse only this lookup, never spawn lists, mod events or caps.
    @ModifyArg(method = "canSpawnMobAt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;mobsAt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/chunk/ChunkGenerator;Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Holder;)Lnet/minecraft/util/random/WeightedRandomList;"), index = 5)
    private static Holder<Biome> carpet$validationBiome(Holder<Biome> original, @Local(argsOnly = true) ServerLevel level,
                                                         @Local(argsOnly = true) BlockPos pos) {
        if (!(pos instanceof SpawnCandidate sample)) return original;
        Holder<Biome> current = sample.take(level);
        return original != null ? original : current;
    }

    @WrapOperation(method = "isValidSpawnPostitionForType", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;noCollision(Lnet/minecraft/world/phys/AABB;)Z"))
    private static boolean neoforgeCarpet$checkSpawnCollision(ServerLevel level, AABB box, Operation<Boolean> original) {
        if (CarpetSettings.lagFreeSpawning.value() && NaturalSpawnCollision.canSkipBlockScan(level, box)) {
            return level.getEntityCollisions(null, box).isEmpty();
        }
        return original.call(level, box);
    }

    @WrapOperation(method = "spawnForChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner$SpawnState;canSpawnForCategory(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/world/level/ChunkPos;)Z"))
    private static boolean neoforgeCarpet$trackCapCheck(NaturalSpawner.SpawnState state, MobCategory category,
                                                        ChunkPos chunk, Operation<Boolean> original,
                                                        @Local(argsOnly = true) ServerLevel level) {
        int rounds = SpawnControls.rounds(category);
        if (rounds == 0) {
            return false;
        }
        boolean allowed = original.call(state, category, chunk);
        if (!allowed) {
            var stats = SpawnTracking.forChunk(level, category, chunk);
            if (stats != null) {
                stats.blockedRounds(rounds);
            }
        }
        return allowed;
    }

    @WrapOperation(method = "spawnForChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/NaturalSpawner;spawnCategoryForChunk(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V"))
    private static void neoforgeCarpet$runSpawnRounds(MobCategory category, ServerLevel level, LevelChunk chunk,
                                                    NaturalSpawner.SpawnPredicate predicate,
                                                    NaturalSpawner.AfterSpawnCallback callback, Operation<Void> original,
                                                    @Local(argsOnly = true) NaturalSpawner.SpawnState state) {
        int rounds = SpawnControls.rounds(category);
        if (CarpetSettings.perimeterSpawnOptimization.value() && !SpawnControls.isMocking()
                && !PerimeterSpawning.allow(chunk, level.getGameTime(), category)) return;
        if (rounds == 1 && !SpawnTracking.isActive(level.getServer())) {
            original.call(category, level, chunk, predicate, callback);
            return;
        }
        var stats = SpawnTracking.forChunk(level, category, chunk.getPos());
        for (int round = 0; round < rounds; round++) {
            // Each extra round shares the same global and local caps as the first.
            if (round > 0 && !((SpawnStateCapAccess) state).neoforgeCarpet$canSpawnForCategory(category, chunk.getPos())) {
                if (stats != null) {
                    stats.blockedRounds(rounds - round);
                }
                return;
            }
            long before = stats == null ? 0L : stats.spawnCount();
            original.call(category, level, chunk, predicate, callback);
            if (stats != null) {
                stats.finishRound(before);
            }
        }
    }

    @WrapOperation(method = SPAWN_POSITION, at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;"),
            @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/event/EventHooks;finalizeMobSpawn(Lnet/minecraft/world/entity/Mob;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/MobSpawnType;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;", remap = false)
    })
    private static SpawnGroupData neoforgeCarpet$mockFinalization(Mob mob, ServerLevelAccessor level,
                                                                 DifficultyInstance difficulty, MobSpawnType reason,
                                                                 SpawnGroupData data, Operation<SpawnGroupData> original) {
        return SpawnControls.isMocking() ? data : original.call(mob, level, difficulty, reason, data);
    }

    @WrapOperation(method = SPAWN_POSITION, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private static void neoforgeCarpet$recordSpawn(ServerLevel level, Entity entity, Operation<Void> original,
                                                 @Local(argsOnly = true) MobCategory category,
                                                 @Local(argsOnly = true) ChunkAccess origin) {
        boolean mocked = SpawnControls.isMocking();
        if (!mocked) {
            original.call(level, entity);
        }
        boolean tracking = SpawnTracking.isActive(level.getServer());
        boolean perimeter = !mocked && CarpetSettings.perimeterSpawnOptimization.value();
        if ((!tracking && !perimeter) || (!mocked && level.getEntity(entity.getUUID()) != entity)) return;
        if (perimeter) PerimeterSpawning.spawned(level, origin, entity);
        if (tracking) SpawnTracking.record(level, category, entity, mocked);
    }
}
