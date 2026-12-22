package neoforge_carpet.rules.ai;

import neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.Villager;

/** Transient state owned by the loaded chunk. No saved flags, global maps or forced loads. */
public final class AnchorChunk {
    public interface Holder {
        AnchorChunk carpet$anchorChunk();
    }

    public interface Probe {
        void carpet$tongueCheck(boolean active);
    }

    private long availableAt = Long.MIN_VALUE;
    private int owner;
    private boolean villagerTrade;
    private boolean piglinBarter;

    // A player can trade before leaving an anchor behind. Record successful trades even
    // during overlapping player tickets, and forget them when the chunk is unloaded.
    public static void traded(Mob trader) {
        if (!CarpetSettings.ae2SpatialAnchorNoSpawning.value()
                || !(trader.level() instanceof ServerLevel level) || !level.getServer().isSameThread()) return;
        var chunk = current(trader, level);
        if (chunk == null) return;
        if (trader instanceof Villager) chunk.villagerTrade = true;
        if (trader instanceof Piglin) chunk.piglinBarter = true;
    }

    static boolean trading(Mob mob, ServerLevel level) {
        var chunk = current(mob, level);
        return chunk != null && (mob instanceof Villager ? chunk.villagerTrade : chunk.piglinBarter);
    }

    public boolean acquire(long now, int id) {
        if (now < availableAt) return false;
        availableAt = now + 2400L;
        owner = id;
        return true;
    }

    private static AnchorChunk current(Mob mob, ServerLevel level) {
        var pos = mob.chunkPosition();
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        return chunk instanceof Holder holder ? holder.carpet$anchorChunk() : null;
    }

    public static boolean limited(Mob mob, ServerLevel level) {
        return !(mob instanceof Villager) && Ae2AnchorSpawning.blocked(level, mob.chunkPosition().toLong())
                && MobActivity.passive(mob);
    }

    public static boolean allow(Mob mob, ServerLevel level, boolean claim) {
        var paths = current(mob, level);
        // Never synchronously request a missing chunk to check its allowance.
        if (paths == null) return true;
        long now = level.getGameTime();
        return claim ? paths.acquire(now, mob.getId()) : now >= paths.availableAt;
    }

    static void stopOldPath(Mob mob, ServerLevel level) {
        if (mob.getNavigation().isDone()) return;
        var paths = current(mob, level);
        if (paths != null && (paths.owner != mob.getId() || level.getGameTime() >= paths.availableAt)) {
            mob.getNavigation().stop();
        }
    }
}
