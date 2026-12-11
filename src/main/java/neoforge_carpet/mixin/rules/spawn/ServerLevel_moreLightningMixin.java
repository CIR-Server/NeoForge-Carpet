package neoforge_carpet.mixin.rules.spawn;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.rules.compat.ThunderstormCreeperRules;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ServerLevel.class)
abstract class ServerLevel_moreLightningMixin {
    @Unique
    private long carpet$lightningChunkTick = Long.MIN_VALUE;
    @Unique
    private LongOpenHashSet carpet$lightningChunks;

    @ModifyExpressionValue(method = "tickChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;findLightningTargetAround(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos carpet$naturalStrikeTarget(BlockPos original) {
        return ThunderstormCreeperRules.naturalStrikeTarget((ServerLevel) (Object) this, original);
    }

    @ModifyConstant(method = "tickChunk", constant = @Constant(intValue = 100_000))
    private int carpet$nearbyThunderstormChance(int vanilla, LevelChunk chunk, int randomTickSpeed) {
        if (!CarpetSettings.moreLightning.value()) {
            return vanilla;
        }
        ServerLevel level = (ServerLevel) (Object) this;
        long tick = level.getGameTime();
        if (carpet$lightningChunkTick != tick) {
            carpet$lightningChunkTick = tick;
            carpet$collectLightningChunks(level);
        }
        return carpet$lightningChunks.contains(chunk.getPos().toLong()) ? vanilla / 10 : vanilla;
    }

    @Unique
    private void carpet$collectLightningChunks(ServerLevel level) {
        if (carpet$lightningChunks == null) {
            carpet$lightningChunks = new LongOpenHashSet();
        }
        carpet$lightningChunks.clear();
        for (var player : level.players()) {
            if (player instanceof CarpetPlayer || player.isFakePlayer() || player.isSpectator() || !player.isAlive()) {
                continue;
            }
            ChunkPos center = player.chunkPosition();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    carpet$lightningChunks.add(ChunkPos.asLong(center.x + dx, center.z + dz));
                }
            }
        }
    }
}
