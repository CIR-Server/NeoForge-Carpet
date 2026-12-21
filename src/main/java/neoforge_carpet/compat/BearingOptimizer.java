package neoforge_carpet.compat;

import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.foundation.collision.CollisionList;
import java.util.ArrayList;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/** Used exclusively in Create's server-side entity collision pass. Actor ticks and terrain collisions stay native. */
public final class BearingOptimizer {
    public interface Owner {
        BearingOptimizer carpet$drive(boolean create);
        void carpet$invalidateDrive();
    }

    public interface Shapes {
        CollisionList carpet$workingShapes();
    }

    public static final String KEY = "neoforge_carpet:bearing";
    private static final String CLOSED = "Closed";
    private static final String PRODUCTS = "Products";
    private static final EntityTypeTest<Entity, Mob> MOBS = EntityTypeTest.forClass(Mob.class);
    private final ArrayList<Mob> nearby = new ArrayList<>(1);
    private final Warmup warmup = new Warmup();
    private CompoundTag data = new CompoundTag();
    private long retryAt;
    private final java.util.Set<Block> seenProducts =
            java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private AABB area;
    private long areaChunk;

    public static final class Warmup {
        private static final int STARTUP_TICKS = 1200;
        private static final int SAMPLE_TICKS = 40;
        private static final int REQUIRED_CLEAR = 30;
        private int startup;
        private long lastTick = Long.MIN_VALUE;
        private float lastAngle;
        private boolean rotated;
        private boolean sawMob;
        private int countdown;
        private int clear;
        private boolean ready;

        public boolean sample(long time, float angle, boolean working) {
            boolean contiguous = time == lastTick + 1;
            boolean moved = contiguous && Mth.wrapDegrees(angle - lastAngle) != 0;
            lastTick = time;
            lastAngle = angle;
            // A blocked tool, a zero-speed tick or a replacement carrier cannot invalidate the machine.
            if (ready) return true;
            if (contiguous && !moved && !working) return false;
            rotated |= moved;
            return startup < STARTUP_TICKS || --countdown <= 0;
        }

        public boolean record(boolean occupied) {
            if (ready) return true;
            if (startup < STARTUP_TICKS) {
                sawMob |= occupied;
                if (++startup == STARTUP_TICKS) ready = !sawMob && rotated;
            } else {
                clear = occupied ? 0 : clear + 1;
                ready = clear >= REQUIRED_CLEAR && rotated;
            }
            countdown = SAMPLE_TICKS;
            return ready;
        }
    }

    public CompoundTag save(BlockPos pos) {
        CompoundTag tag = data.copy();
        tag.putLong("Position", pos.asLong());
        tag.putInt("Startup", warmup.startup);
        tag.putInt("Countdown", warmup.countdown);
        tag.putInt("Clear", warmup.clear);
        tag.putBoolean("SawMob", warmup.sawMob);
        tag.putBoolean("Rotated", warmup.rotated);
        tag.putBoolean("Ready", warmup.ready);
        return tag;
    }

    public static BearingOptimizer load(CompoundTag tag) {
        var drive = new BearingOptimizer();
        if (tag.contains(CLOSED)) drive.data.putBoolean(CLOSED, tag.getBoolean(CLOSED));
        if (tag.contains(PRODUCTS)) drive.data.put(PRODUCTS, tag.getCompound(PRODUCTS).copy());
        var timer = drive.warmup;
        timer.startup = Mth.clamp(tag.getInt("Startup"), 0, Warmup.STARTUP_TICKS);
        timer.countdown = Mth.clamp(tag.getInt("Countdown"), 0, Warmup.SAMPLE_TICKS);
        timer.clear = Mth.clamp(tag.getInt("Clear"), 0, Warmup.REQUIRED_CLEAR);
        timer.sawMob = tag.getBoolean("SawMob");
        timer.rotated = tag.getBoolean("Rotated");
        timer.ready = tag.getBoolean("Ready") && timer.rotated && timer.startup == Warmup.STARTUP_TICKS;
        return drive;
    }

    public static CollisionList select(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !(entity instanceof ControlledContraptionEntity controlled)
                || !(controlled.getContraption() instanceof BearingContraption bearing)
                || !CarpetSettings.createBearingCollisionOptimization.value() || bearing.getFacing() == null) return null;
        BlockPos pos = entity.blockPosition().relative(bearing.getFacing().getOpposite());
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof MechanicalBearingBlockEntity controller)
                || !(controller instanceof Owner owner)) return null;
        if (playerNear(level, entity.chunkPosition(), pos, entity.getBoundingBox())) {
            owner.carpet$invalidateDrive();
            return null;
        }
        if (entity.isPassenger() || entity.isVehicle() || !bearing.getSeats().isEmpty()
                || !controller.isRunning() || !controller.isAttachedTo(controlled) || controller.getAngularSpeed() == 0) return null;
        return owner.carpet$drive(true).select(level, controlled, bearing, controller);
    }

    private static boolean playerNear(ServerLevel level, ChunkPos center, BlockPos bearing, AABB sweep) {
        int bx = bearing.getX() >> 4, bz = bearing.getZ() >> 4;
        // An arm can extend beyond both 3x3 neighborhoods. Use the carrier's existing
        // swept volume, with one extra block for the working faces, in the same player pass.
        // Two blocks cover the extra working face and the player's own width.
        int minX = center.getMinBlockX(), minZ = center.getMinBlockZ();
        boolean extended = sweep.minX - 2 < minX - 16 || sweep.maxX + 2 > minX + 32
                || sweep.minZ - 2 < minZ - 16 || sweep.maxZ + 2 > minZ + 32;
        for (var player : level.players()) {
            if (!player.isAlive()) continue;
            ChunkPos at = player.chunkPosition();
            if (Math.abs(at.x - center.x) <= 1 && Math.abs(at.z - center.z) <= 1) return true;
            if ((bx != center.x || bz != center.z) && Math.abs(at.x - bx) <= 1 && Math.abs(at.z - bz) <= 1) return true;
            if (extended && player.getBoundingBox().intersects(sweep.minX - 1, sweep.minY - 1, sweep.minZ - 1,
                    sweep.maxX + 1, sweep.maxY + 1, sweep.maxZ + 1)) return true;
        }
        return false;
    }

    private CollisionList select(ServerLevel level, ControlledContraptionEntity entity, BearingContraption bearing,
                                 MechanicalBearingBlockEntity controller) {
        BlockPos pivot = entity.blockPosition();
        ChunkPos chunk = entity.chunkPosition();
        long now = level.getGameTime();
        AABB sweep = entity.getBoundingBox();
        // Drills stall temporarily to finish breaking blocks even with a powered bearing.
        if (!warmup.sample(now, entity.getAngle(1), entity.isStalled())) return null;
        if (area == null || areaChunk != chunk.toLong()) {
            area = chunkBox(level, chunk);
            areaChunk = chunk.toLong();
        }
        boolean occupied = hasMob(level, area, chunk);
        // Include the actors' forward working faces across chunk borders. Reuse the chunk
        // result for small builds well inside the chunk.
        boolean crosses = sweep.minX < area.minX + 2 || sweep.maxX > area.maxX - 2
                || sweep.minZ < area.minZ + 2 || sweep.maxZ > area.maxZ - 2;
        boolean contact = (occupied || crosses) && hasMob(level, sweep.inflate(1), null);
        if (!contact) {
            for (Entity hit : entity.collidingEntities.keySet()) {
                if (hit instanceof Mob && hit.isAlive()) {
                    contact = true;
                    break;
                }
            }
        }
        boolean previouslyReady = warmup.ready;
        if (!warmup.record(occupied || contact)) return null;
        if (!previouslyReady) controller.setChanged();
        // A working drill stalls the carrier while breaking each block. The actor shapes,
        // including those of the stalled drills, remain valid throughout that interval.
        if (contact) return null;
        if (occupied) {
            if (!data.contains(CLOSED)) {
                if (now < retryAt) return null;
                var result = BearingEnclosure.check(level, sweep, pivot, data.getCompound(PRODUCTS));
                if (result == BearingEnclosure.Result.UNLOADED) {
                    retryAt = now + 20;
                    return null;
                }
                data.putBoolean(CLOSED, result == BearingEnclosure.Result.CLOSED);
                data.remove(PRODUCTS);
                seenProducts.clear();
                controller.setChanged();
            }
            if (!data.getBoolean(CLOSED)) return null;
        }
        return ((Shapes) bearing).carpet$workingShapes();
    }

    private static AABB chunkBox(ServerLevel level, ChunkPos chunk) {
        return new AABB(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                chunk.getMaxBlockX() + 1, level.getMaxBuildHeight(), chunk.getMaxBlockZ() + 1);
    }

    private boolean hasMob(ServerLevel level, AABB area, ChunkPos chunk) {
        level.getEntities(MOBS, area, mob -> mob.isAlive() && (chunk == null || chunk.equals(mob.chunkPosition())), nearby, 1);
        boolean found = !nearby.isEmpty();
        nearby.clear();
        return found;
    }

    public static CollisionList actorShapes(BearingContraption bearing) {
        var list = new CollisionList();
        var add = new CollisionList.Populate(list);
        var world = bearing.getContraptionWorld();
        for (var actor : bearing.getActors()) {
            var pos = actor.getLeft().pos();
            var info = bearing.getBlocks().get(pos);
            if (info == null) continue;
            add.offsetX = pos.getX();
            add.offsetY = pos.getY();
            add.offsetZ = pos.getZ();
            info.state().getCollisionShape(world, pos, CollisionContext.empty()).forAllBoxes(add);
        }
        return list;
    }

    public static void accepted(MovementContext context, ItemStack stack) {
        if (stack.getItem() instanceof BlockItem item) product(context, item.getBlock());
    }

    public static void product(MovementContext context, Block block) {
        if (!(context.world instanceof ServerLevel level) || !CarpetSettings.createBearingCollisionOptimization.value()
                || !(context.contraption instanceof BearingContraption bearing) || bearing.getFacing() == null
                || bearing.entity == null) return;
        var pos = bearing.entity.blockPosition().relative(bearing.getFacing().getOpposite());
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof Owner owner)) return;
        var drive = owner.carpet$drive(false);
        if (drive == null) return;
        var data = drive.data;
        if (data.contains(CLOSED) || !drive.seenProducts.add(block)) return;
        if (!data.contains(PRODUCTS)) data.put(PRODUCTS, new CompoundTag());
        var blocks = data.getCompound(PRODUCTS);
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        if (!blocks.contains(id)) blocks.putBoolean(id, true);
    }

    public static void explosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var pos = new ChunkPos(BlockPos.containing(event.getExplosion().center()));
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        // A stopped machine may be entirely in block form when the explosion occurs.
        for (var block : chunk.getBlockEntities().values()) {
            if (block instanceof Owner owner) owner.carpet$invalidateDrive();
        }
        for (var entity : level.getEntitiesOfClass(ControlledContraptionEntity.class, chunkBox(level, pos))) {
            if (entity.chunkPosition().equals(pos) && entity.getContraption() instanceof BearingContraption bearing
                    && bearing.getFacing() != null) {
                var controller = entity.blockPosition().relative(bearing.getFacing().getOpposite());
                if (ChunkPos.asLong(controller) != pos.toLong() && level.isLoaded(controller)
                        && level.getBlockEntity(controller) instanceof Owner owner) owner.carpet$invalidateDrive();
            }
        }
    }
}
