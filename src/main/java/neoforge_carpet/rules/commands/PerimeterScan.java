package neoforge_carpet.rules.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.Tags;

/** Resumable inspection. The tick budget is shared by all dimensions, never per chunk. */
final class PerimeterScan {
    private static final int SURFACE_COLUMNS = 32;
    private static final int CAVITY_STEPS = 512;
    private static final int SURFACE_LIMIT = 30;
    static final short[] LIGHT_ONLY = new short[0];
    final LevelChunk chunk;
    final boolean adjacent;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final int minX, minZ, bottom;
    private int column;
    private int y, top, clearance;
    private boolean roof, started;
    private Stage stage = Stage.STRUCTURE;
    private enum Stage { STRUCTURE, SURFACE, CAVITY, GUARDS }
    enum Result { PENDING, PROTECTED, CLEAR }
    short[] surfaces = LIGHT_ONLY;

    PerimeterScan(LevelChunk chunk, boolean adjacent) {
        this.chunk = chunk;
        this.adjacent = adjacent;
        minX = chunk.getPos().getMinBlockX();
        minZ = chunk.getPos().getMinBlockZ();
        bottom = chunk.getMinBuildHeight();
    }

    Result step() {
        return switch (stage) {
            case STRUCTURE -> {
                // Use already loaded references, including pieces whose start is in a
                // different chunk. No structure searches or neighboring chunk loads.
                for (var refs : chunk.getAllReferences().values()) if (!refs.isEmpty()) yield Result.PROTECTED;
                for (var start : chunk.getAllStarts().values()) if (start.isValid()) yield Result.PROTECTED;
                stage = adjacent ? Stage.CAVITY : Stage.SURFACE;
                yield Result.PENDING;
            }
            case SURFACE -> surface();
            case CAVITY -> cavities();
            case GUARDS -> PerimeterMobEvents.containsGuard((ServerLevel) chunk.getLevel(), chunk.getPos())
                    ? Result.PROTECTED : Result.CLEAR;
        };
    }

    private Result surface() {
        for (int left = SURFACE_COLUMNS; left > 0; left--, column++) {
            int x = column & 15;
            int z = column >> 4;
            int height = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (height < bottom) continue;
            if (height >= SURFACE_LIMIT) return Result.PROTECTED;
            pos.set(minX + x, height, minZ + z);
            if (usableFloor(chunk, chunk.getBlockState(pos), pos)) {
                if (darkAbove(chunk, pos)) return Result.PROTECTED;
            } else {
                if (surfaces == LIGHT_ONLY) surfaces = new short[256];
                surfaces[column] = (short) (height - bottom + 1);
            }
        }
        if (column == 256) {
            stage = Stage.CAVITY;
            column = 0;
        }
        return Result.PENDING;
    }

    private Result cavities() {
        var sections = chunk.getSections();
        for (int left = CAVITY_STEPS; left > 0 && column < 256; left--) {
            int x = column & 15;
            int z = column >> 4;
            if (!started) {
                y = top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                clearance = 2;
                roof = false;
                started = true;
            }
            if (y < bottom) {
                column++;
                started = false;
                continue;
            }
            int height = y--;
            var section = sections[chunk.getSectionIndex(height)];
            if (section.hasOnlyAir()) {
                clearance += (height & 15) + 1;
                y = (height & ~15) - 1;
                continue;
            }
            BlockState state = section.getBlockState(x, height & 15, z);
            if (state.isAir()) {
                clearance++;
                continue;
            }
            pos.set(minX + x, height, minZ + z);
            if (adjacent && (state.is(BlockTags.PORTALS) || state.is(Blocks.NETHER_PORTAL)
                    || state.getBlock() instanceof SpawnerBlock || state.getBlock() instanceof TrialSpawnerBlock)) {
                return Result.PROTECTED;
            }
            // Neighbors protect roofed platforms even under artificial light.
            // Full inspections depend exclusively on block light at foot level.
            if (height != top && clearance >= 2 && (!adjacent || roof)
                    && usableFloor(chunk, state, pos) && (adjacent || darkAbove(chunk, pos))) {
                return Result.PROTECTED;
            }
            if (adjacent && !roof && !state.propagatesSkylightDown(chunk, pos)) roof = true;
            clearance = NaturalSpawner.isValidEmptySpawnBlock(chunk, pos, state,
                    state.getFluidState(), EntityType.ZOMBIE)
                    && state.getCollisionShape(chunk, pos).isEmpty() ? clearance + 1 : 0;
        }
        if (column < 256) return Result.PENDING;
        if (!adjacent) return Result.CLEAR;
        stage = Stage.GUARDS;
        return Result.PENDING;
    }

    private static boolean usableFloor(LevelChunk chunk, BlockState state, BlockPos pos) {
        // Use a common ground mob as the surface predicate, without a biome,
        // mobcap or slime-chunk test. Top and double slabs support spawning.
        return !state.is(Blocks.BEDROCK) && !state.is(Blocks.BARRIER)
                && !state.is(Tags.Blocks.GLASS_BLOCKS) && !state.is(Blocks.TINTED_GLASS)
                && !state.is(BlockTags.BUTTONS) && !state.is(BlockTags.WOOL_CARPETS)
                && state.isValidSpawn(chunk, pos, EntityType.ZOMBIE);
    }

    private static boolean darkAbove(LevelChunk chunk, BlockPos pos) {
        // Block light at the mob's feet, never sky light or combined brightness.
        return chunk.getLevel().getBrightness(LightLayer.BLOCK, pos.above()) == 0;
    }
}
