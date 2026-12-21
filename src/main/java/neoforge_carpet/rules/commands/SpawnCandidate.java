package neoforge_carpet.rules.commands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;

/** A single use of the biome just resolved for species selection, scoped to one spawn attempt. */
public final class SpawnCandidate extends BlockPos.MutableBlockPos {
    private ServerLevel owner;
    private long sampledAt;
    private Holder<Biome> biome;

    @Override
    public BlockPos.MutableBlockPos set(int x, int y, int z) {
        // The next attempt may revisit exactly the same coordinates.
        biome = null;
        return super.set(x, y, z);
    }

    public void remember(ServerLevel level, Holder<Biome> value) {
        owner = level;
        sampledAt = asLong();
        biome = value;
    }

    public Holder<Biome> take(ServerLevel level) {
        var result = biome;
        biome = null;
        return owner == level && sampledAt == asLong() ? result : null;
    }
}
