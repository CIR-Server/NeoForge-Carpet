package neoforge_carpet.rules.commands;

import java.util.ArrayList;
import neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

public final class PerimeterMobEvents {
    private static final ResourceLocation GUARD = ResourceLocation.fromNamespaceAndPath("guardvillagers", "guard");
    private static final EntityTypeTest<Entity, Mob> MOBS = EntityTypeTest.forClass(Mob.class);

    private PerimeterMobEvents() {}

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, PerimeterMobEvents::placement);
        bus.addListener(EventPriority.LOWEST, PerimeterMobEvents::position);
        bus.addListener(EventPriority.HIGHEST, PerimeterMobEvents::finalizeSpawn);
        bus.addListener(PerimeterMobEvents::moving);
        bus.addListener((EntityJoinLevelEvent event) -> updateGuard(event.getEntity()));
        bus.addListener((EntityLeaveLevelEvent event) -> updateGuard(event.getEntity()));
    }

    private static boolean guard(Entity entity) {
        return entity instanceof IronGolem || entity instanceof SnowGolem
                || entity instanceof Mob && GUARD.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }

    static boolean containsGuard(ServerLevel level, ChunkPos pos) {
        var area = new AABB(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(),
                pos.getMaxBlockX() + 1, level.getMaxBuildHeight(), pos.getMaxBlockZ() + 1);
        var found = new ArrayList<Mob>(1);
        level.getEntities(MOBS, area, mob -> guard(mob) && mob.isAlive() && pos.equals(mob.chunkPosition()), found, 1);
        return !found.isEmpty();
    }

    private static void updateGuard(Entity entity) {
        if (!CarpetSettings.adjacentChunkOptimization.value() || !CarpetSettings.perimeterSpawnOptimization.value()
                || !(entity.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !guard(entity) || !level.getServer().isSameThread()) return;
        ChunkPos pos = entity.chunkPosition();
        PerimeterSpawning.guardChanged(level, pos.x, pos.z);
    }

    private static void moving(EntityEvent.EnteringSection event) {
        if (!CarpetSettings.adjacentChunkOptimization.value() || !event.didChunkChange()
                || !CarpetSettings.perimeterSpawnOptimization.value()
                || !(event.getEntity().level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !guard(event.getEntity())
                || !level.getServer().isSameThread()) return;
        long from = event.getPackedOldPos(), to = event.getPackedNewPos();
        PerimeterSpawning.guardChanged(level, SectionPos.x(from), SectionPos.z(from));
        PerimeterSpawning.guardChanged(level, SectionPos.x(to), SectionPos.z(to));
    }

    public static boolean automatic(MobSpawnType reason) {
        return reason != null && switch (reason) {
            case STRUCTURE -> false;
            case NATURAL, CHUNK_GENERATION, EVENT, PATROL, REINFORCEMENT, JOCKEY, MOB_SUMMONED, TRIGGERED -> true;
            default -> false;
        };
    }

    // Do not cancel entity joins: loads from disk, transfers, eggs, commands and
    // spawners must still work. Check the actual target, including border offsets.
    public static boolean blocked(ServerLevel level, BlockPos pos, EntityType<?> type,
                                  boolean hostile, MobSpawnType reason) {
        // Pack offsets can cross chunk borders. Only NATURAL is suppressed by an anchor.
        if (reason == MobSpawnType.NATURAL && Ae2AnchorSpawning.blocked(level, ChunkPos.asLong(pos))) return true;
        if (!CarpetSettings.perimeterSpawnOptimization.value() || !hostile || !automatic(reason)
                || "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace())
                || !level.getServer().isSameThread()) return false;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && PerimeterSpawning.optimized(chunk);
    }

    private static void placement(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getLevel() instanceof ServerLevel level && blocked(level, event.getPos(), event.getEntityType(),
                event.getEntityType().getCategory() == MobCategory.MONSTER, event.getSpawnType())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    private static boolean hostile(Mob mob) {
        return mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER;
    }

    private static void position(MobSpawnEvent.PositionCheck event) {
        var mob = event.getEntity();
        if (event.getLevel() instanceof ServerLevel level && blocked(level, mob.blockPosition(),
                mob.getType(), hostile(mob), event.getSpawnType())) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    private static void finalizeSpawn(FinalizeSpawnEvent event) {
        var mob = event.getEntity();
        if (event.getLevel() instanceof ServerLevel level && blocked(level, mob.blockPosition(),
                mob.getType(), hostile(mob), event.getSpawnType())) {
            event.setSpawnCancelled(true);
            event.setCanceled(true);
        }
    }
}
