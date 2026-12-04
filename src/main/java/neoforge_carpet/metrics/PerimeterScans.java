package neoforge_carpet.metrics;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.mixin.diagnostics.NaturalSpawnListAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

// Carpet's 24–128 block sampling shell and candidate checks, spread over server ticks.
public final class PerimeterScans {
    private static final int OUTER_RADIUS = 128;
    private static final int OUTER_RADIUS_SQUARED = OUTER_RADIUS * OUTER_RADIUS;
    private static final int INNER_RADIUS_SQUARED = 24 * 24;
    private static final int WIDTH = 2 * OUTER_RADIUS + 1;
    private static final long SLICE_NANOS = 2_000_000L;
    private static Scan running;

    private PerimeterScans() {
    }

    public static boolean isRunning() {
        return running != null;
    }

    public static void start(CommandSourceStack source, BlockPos center, Mob probe) {
        running = new Scan(source, center, probe);
    }

    public static void tick(ServerTickEvent.Post event) {
        Scan scan = running;
        if (scan == null || scan.source.getServer() != event.getServer()) {
            return;
        }
        if (event.getServer().getLevel(scan.level.dimension()) != scan.level) {
            running = null;
            scan.source.sendFailure(CarpetLanguage.forSource(scan.source).text("perimeter.level_unloaded"));
            return;
        }
        try {
            if (scan.advance()) {
                running = null;
                scan.report();
            }
        } catch (RuntimeException ex) {
            running = null;
            NeoForgeCarpet.LOGGER.warn("Perimeter scan failed at {}", scan.center, ex);
            scan.source.sendFailure(CarpetLanguage.forSource(scan.source).text("perimeter.scan_failed"));
        }
    }

    public static void clear(MinecraftServer server) {
        if (running != null && running.source.getServer() == server) {
            running = null;
        }
    }

    private static final class Scan {
        private final CommandSourceStack source;
        private final ServerLevel level;
        private final BlockPos center;
        private final Mob probe;
        private final EntityType<?> type;
        private final RandomSource random;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private final BlockPos.MutableBlockPos below = new BlockPos.MutableBlockPos();
        private final BlockPos.MutableBlockPos above = new BlockPos.MutableBlockPos();
        private final List<BlockPos> samples = new ArrayList<>();
        private int column;
        private int skipped;
        private int ground;
        private int liquid;
        private int specific;

        private Scan(CommandSourceStack source, BlockPos center, Mob probe) {
            this.source = source;
            this.level = source.getLevel();
            this.center = center;
            this.probe = probe;
            this.type = probe == null ? EntityType.ZOMBIE : probe.getType();
            this.random = probe == null ? null : RandomSource.create();
        }

        private boolean advance() {
            long deadline = System.nanoTime() + SLICE_NANOS;
            do {
                int dx = column / WIDTH - OUTER_RADIUS;
                int dz = column % WIDTH - OUTER_RADIUS;
                column++;
                int horizontalDistance = dx * dx + dz * dz;
                if (horizontalDistance <= OUTER_RADIUS_SQUARED) {
                    scanColumn(center.getX() + dx, center.getZ() + dz, horizontalDistance);
                }
            } while (column < WIDTH * WIDTH && System.nanoTime() - deadline < 0);
            return column == WIDTH * WIDTH;
        }

        private void scanColumn(int x, int z, int horizontalDistance) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            if (chunk == null) {
                skipped++;
                return;
            }
            int radiusY = (int) Math.sqrt(OUTER_RADIUS_SQUARED - horizontalDistance);
            int minY = Math.max(level.getMinBuildHeight(), center.getY() - radiusY);
            int maxY = Math.min(center.getY() + radiusY, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 1);
            maxY = Math.min(maxY, level.getMaxBuildHeight() - 1);
            for (int y = minY; y <= maxY; y++) {
                int dy = y - center.getY();
                if (horizontalDistance + dy * dy < INNER_RADIUS_SQUARED) {
                    continue;
                }
                if (candidate(chunk, x, y, z) && probe != null && matchesMob()) {
                    specific++;
                    if (samples.size() < 10) {
                        samples.add(pos.immutable());
                    }
                }
            }
        }

        private boolean candidate(LevelChunk chunk, int x, int y, int z) {
            pos.set(x, y, z);
            var state = chunk.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.WATER)) {
                above.set(x, y + 1, z);
                if (!chunk.getBlockState(above).isRedstoneConductor(level, above)) {
                    liquid++;
                    return true;
                }
                return false;
            }
            below.set(x, y - 1, z);
            var floor = chunk.getBlockState(below);
            if (floor.is(Blocks.BEDROCK) || floor.is(Blocks.BARRIER) || !floor.isRedstoneConductor(level, below)
                    || !NaturalSpawner.isValidEmptySpawnBlock(level, pos, state, state.getFluidState(), type)) {
                return false;
            }
            above.set(x, y + 1, z);
            var upper = chunk.getBlockState(above);
            if (!NaturalSpawner.isValidEmptySpawnBlock(level, above, upper, upper.getFluidState(), type)) {
                return false;
            }
            ground++;
            return true;
        }

        private boolean matchesMob() {
            if (!level.getWorldBorder().isWithinBounds(pos) || !SpawnPlacements.isSpawnPositionOk(type, level, pos)) {
                return false;
            }
            // The same list as natural spawning, including structure overrides and NeoForge's spawn-list event.
            var available = NaturalSpawnListAccess.neoforgeCarpet$mobsAt(level, level.structureManager(),
                    level.getChunkSource().getGenerator(), type.getCategory(), pos, level.getBiome(pos)).unwrap();
            for (var entry : available) {
                if (entry.type == type) {
                    if (!SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, random)) {
                        return false;
                    }
                    probe.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
                    return level.noCollision(probe) && EventHooks.checkSpawnPosition(probe, level, MobSpawnType.NATURAL);
                }
            }
            return false;
        }

        private void report() {
            CarpetLanguage language = CarpetLanguage.forSource(source);
            send(language.text("perimeter.result", center.toShortString(), level.dimension().location().toString()));
            send(language.text("perimeter.ground", ground));
            send(language.text("perimeter.liquid", liquid));
            if (probe != null) {
                send(language.text("perimeter.specific", probe.getType().getDescription(), specific));
                for (BlockPos sample : samples) {
                    String coordinates = sample.getX() + " " + sample.getY() + " " + sample.getZ();
                    String teleport = "/execute in " + level.dimension().location() + " run tp @s " + coordinates;
                    send(Component.literal("  " + coordinates).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                            .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport))));
                }
            }
            if (skipped > 0) {
                send(language.text("perimeter.skipped", skipped).withStyle(ChatFormatting.GRAY));
            }
        }

        private void send(Component line) {
            source.sendSuccess(() -> line, false);
        }
    }
}
