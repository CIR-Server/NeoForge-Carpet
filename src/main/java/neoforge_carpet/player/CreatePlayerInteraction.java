package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.OptionalDouble;

public final class CreatePlayerInteraction {
    private static final String CONTRAPTIONS = "com.simibubi.create.content.contraptions.";

    private CreatePlayerInteraction() {
    }

    static Target find(CarpetPlayer player, EntityHitResult entityHit) {
        Access create = OptionalCreate.ACCESS;
        if (create == null) {
            return null;
        }
        double reach = player.blockInteractionRange();
        Vec3 start = player.getEyePosition();
        Vec3 end = Tracer.rayTraceBlocks(player, 1, reach, false).getLocation();
        if (entityHit != null && !create.entityType.isInstance(entityHit.getEntity())
                && start.distanceToSqr(entityHit.getLocation()) < start.distanceToSqr(end)) {
            end = entityHit.getLocation();
        }
        Target target = null;
        double nearest = start.distanceToSqr(end);
        try {
            for (Entity entity : player.serverLevel().getEntitiesOfClass(create.entityType, new AABB(start, end).inflate(1))) {
                Object contraption = create.getContraption.invoke(entity);
                if (contraption == null || !entity.isAlive()) {
                    continue;
                }
                Vec3 localStart = (Vec3) create.toLocalVector.invoke(entity, start, 1f);
                Vec3 localEnd = (Vec3) create.toLocalVector.invoke(entity, end, 1f);
                BlockHitResult hit = trace(create, contraption, localStart, localEnd);
                if (hit != null) {
                    Vec3 worldHit = (Vec3) create.toGlobalVector.invoke(entity, hit.getLocation(), 1f);
                    double distance = start.distanceToSqr(worldHit);
                    if (distance <= nearest) {
                        nearest = distance;
                        target = new Target(entity, hit);
                    }
                }
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Create contraption raycast failed", ex);
        }
        return target;
    }

    public static OptionalDouble deckFloor(Entity carriage, Vec3 feet, double range) {
        Access create = OptionalCreate.ACCESS;
        if (create == null || !create.entityType.isInstance(carriage)) {
            return OptionalDouble.empty();
        }
        try {
            Object contraption = create.getContraption.invoke(carriage);
            if (contraption == null) {
                return OptionalDouble.empty();
            }
            BlockGetter world = (BlockGetter) create.getWorld.invoke(contraption);
            Vec3 start = (Vec3) create.toLocalVector.invoke(carriage, feet.add(0, range, 0), 1f);
            Vec3 end = (Vec3) create.toLocalVector.invoke(carriage, feet.add(0, -range, 0), 1f);
            BlockHitResult hit = world.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getDirection() != Direction.UP
                    || create.hidden(contraption, hit.getBlockPos())) {
                return OptionalDouble.empty();
            }
            Vec3 floor = (Vec3) create.toGlobalVector.invoke(carriage, hit.getLocation(), 1f);
            return OptionalDouble.of(floor.y);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Create deck collision raycast failed", ex);
        }
    }

    // Mirrors Create's client contraption shape search without loading any client classes.
    private static BlockHitResult trace(Access create, Object contraption, Vec3 start, Vec3 end)
            throws ReflectiveOperationException {
        Map<?, ?> blocks = (Map<?, ?>) create.getBlocks.invoke(contraption);
        BlockGetter world = (BlockGetter) create.getWorld.invoke(contraption);
        return BlockGetter.traverseBlocks(start, end, contraption, (ignored, cell) -> {
            for (Direction direction : Direction.values()) {
                if (direction == Direction.UP) {
                    continue;
                }
                BlockPos pos = direction == Direction.DOWN ? cell : cell.relative(direction);
                if (blocks.get(pos) instanceof StructureBlockInfo block) {
                    var shape = block.state().getShape(world, BlockPos.ZERO.below());
                    if (!shape.isEmpty()) {
                        BlockHitResult hit = shape.clip(start, end, pos);
                        if (hit != null && !create.hidden(contraption, pos)) {
                            return hit;
                        }
                    }
                }
            }
            return null;
        }, ignored -> null);
    }

    record Target(Entity entity, BlockHitResult hit) {
        boolean use(CarpetPlayer player, InteractionHand hand) {
            try {
                boolean handled = (boolean) OptionalCreate.ACCESS.interact.invoke(
                        entity, player, hit.getBlockPos(), hit.getDirection(), hand);
                if (handled) {
                    player.swing(hand, true);
                    player.resetLastActionTime();
                }
                return handled;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Create contraption interaction failed", ex);
            }
        }
    }

    private static final class OptionalCreate {
        private static final Access ACCESS = load();

        private static Access load() {
            if (!ModList.get().isLoaded("create")) {
                return null;
            }
            try {
                return new Access(Class.forName(CONTRAPTIONS + "AbstractContraptionEntity").asSubclass(Entity.class),
                        Class.forName(CONTRAPTIONS + "Contraption"));
            } catch (ReflectiveOperationException ex) {
                NeoForgeCarpet.LOGGER.warn("Create contraption interaction API is unavailable", ex);
                return null;
            }
        }
    }

    private static final class Access {
        private final Class<? extends Entity> entityType;
        private final Method getContraption;
        private final Method toLocalVector;
        private final Method toGlobalVector;
        private final Method getBlocks;
        private final Method getWorld;
        private final Method isHidden;
        private final Method interact;

        private Access(Class<? extends Entity> entityType, Class<?> contraption) throws NoSuchMethodException {
            this.entityType = entityType;
            getContraption = entityType.getMethod("getContraption");
            toLocalVector = entityType.getMethod("toLocalVector", Vec3.class, float.class);
            toGlobalVector = entityType.getMethod("toGlobalVector", Vec3.class, float.class);
            getBlocks = contraption.getMethod("getBlocks");
            getWorld = contraption.getMethod("getContraptionWorld");
            isHidden = contraption.getMethod("isHiddenInPortal", BlockPos.class);
            interact = entityType.getMethod("handlePlayerInteraction", Player.class, BlockPos.class,
                    Direction.class, InteractionHand.class);
        }

        private boolean hidden(Object contraption, BlockPos pos) {
            try {
                return (boolean) isHidden.invoke(contraption, pos);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Create portal visibility check failed", ex);
            }
        }
    }
}
