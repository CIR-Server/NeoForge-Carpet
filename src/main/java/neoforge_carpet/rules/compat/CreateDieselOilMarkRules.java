package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * On a new pumpjack hole, calls CDG's own "/cdg oil set infinity" command and
 * records the chunk plus its original amount. Breaking the last pumpjack hole
 * in a recorded chunk calls "/cdg oil set <original>" to remove the infinity.
 */
public final class CreateDieselOilMarkRules {
    private static final String PUMPJACK_HOLE = "createdieselgenerators:pumpjack_hole";

    private CreateDieselOilMarkRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CreateDieselOilMarkRules::onPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CreateDieselOilMarkRules::onBreak);
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!CarpetSettings.createDieselUndergroundOilInfinite.value()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!PUMPJACK_HOLE.equals(BuiltInRegistries.BLOCK.getKey(event.getPlacedBlock().getBlock()).toString())) {
            return;
        }
        ChunkPos pos = new ChunkPos(event.getPos());
        DieselOilInfinityData data = DieselOilInfinityData.get(level.getServer());
        if (data.contains(level.dimension(), pos)) {
            return;
        }
        int amount = DieselOilChunks.amount(level, pos);
        if (amount <= 0 || amount == Integer.MAX_VALUE
                || amount < DieselOilChunks.highOilThreshold()) {
            return;
        }
        runCdg(level, event.getPos(), "cdg oil set infinity");
        data.mark(level.dimension(), pos, amount);
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!PUMPJACK_HOLE.equals(BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString())) {
            return;
        }
        ChunkPos pos = new ChunkPos(event.getPos());
        DieselOilInfinityData data = DieselOilInfinityData.get(level.getServer());
        if (!data.contains(level.dimension(), pos) || hasAnotherHole(level, pos, event.getPos())) {
            return;
        }
        Integer original = data.remove(level.dimension(), pos);
        if (original != null) {
            runCdg(level, event.getPos(), "cdg oil set " + original);
        }
    }

    private static boolean hasAnotherHole(ServerLevel level, ChunkPos pos, BlockPos brokenPos) {
        LevelChunk chunk = level.getChunk(pos.x, pos.z);
        for (BlockPos other : chunk.getBlockEntities().keySet()) {
            if (!other.equals(brokenPos)
                    && PUMPJACK_HOLE.equals(BuiltInRegistries.BLOCK.getKey(
                    chunk.getBlockState(other).getBlock()).toString())) {
                return true;
            }
        }
        return false;
    }

    private static void runCdg(ServerLevel level, BlockPos pos, String command) {
        String positioned = "execute in " + level.dimension().location()
                + " positioned " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + " run " + command;
        CommandSourceStack source = level.getServer().createCommandSourceStack()
                .withLevel(level)
                .withPosition(Vec3.atCenterOf(pos))
                .withPermission(2)
                .withSuppressedOutput();
        level.getServer().getCommands().performPrefixedCommand(source, positioned);
    }
}
