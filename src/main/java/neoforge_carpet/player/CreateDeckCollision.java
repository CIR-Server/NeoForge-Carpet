package neoforge_carpet.player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Uses Create's carriage colliders for the displacement passed to Entity.move. */
public final class CreateDeckCollision {
    private static final double EPSILON = 1.0E-5;
    private static final Access CREATE = Access.find();

    private CreateDeckCollision() {
    }

    public static Vec3 clip(CarpetPlayer bot, Entity carriage, Vec3 movement) {
        if (CREATE == null || !Double.isFinite(movement.lengthSqr())) {
            return movement;
        }
        try {
            return CREATE.clip(bot, carriage, movement);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Create carriage movement collision failed", ex);
        }
    }

    private record Access(Method contraption, Method anchor, Method rotation, Method matrix, Method yaw,
                          Method tilted, Method translation, Method toLocal, Method toGlobal, Method colliders,
                          Method collect, Constructor<?> list, Constructor<?> populate, Constructor<?> box,
                          Method setRotation, Method solve, Field time, Field normal, Field separation) {
        static Access find() {
            var lookupPrefix = "com.simibubi.create.";
            try {
                var entity = Class.forName(lookupPrefix + "content.contraptions.AbstractContraptionEntity");
                var contraption = Class.forName(lookupPrefix + "content.contraptions.Contraption");
                var rotation = Class.forName(entity.getName() + "$ContraptionRotationState");
                var collider = Class.forName(lookupPrefix + "content.contraptions.ContraptionCollider");
                var matrix = Class.forName(lookupPrefix + "foundation.collision.Matrix3d");
                var list = Class.forName(lookupPrefix + "foundation.collision.CollisionList");
                var obb = Class.forName(lookupPrefix + "foundation.collision.OrientedBB");
                var solver = Class.forName(lookupPrefix + "foundation.collision.ContinuousOBBCollider");
                var response = Class.forName(solver.getName() + "$CollisionResponse");
                Method collect = collider.getDeclaredMethod("getPotentiallyCollidedShapes",
                        Level.class, contraption, AABB.class, Shapes.DoubleLineConsumer.class);
                collect.setAccessible(true);
                return new Access(entity.getMethod("getContraption"), entity.getMethod("getAnchorVec"),
                        entity.getMethod("getRotationState"), rotation.getMethod("asMatrix"),
                        rotation.getMethod("getYawOffset"), rotation.getMethod("hasVerticalRotation"),
                        collider.getMethod("getWorldToLocalTranslation", Entity.class, Vec3.class, matrix, float.class),
                        matrix.getMethod("transform", Vec3.class), matrix.getMethod("transformTransposed", Vec3.class),
                        contraption.getMethod("getSimplifiedEntityColliders"), collect, list.getConstructor(),
                        Class.forName(list.getName() + "$Populate").getConstructor(list), obb.getConstructor(AABB.class),
                        obb.getMethod("setRotation", matrix),
                        solver.getMethod("collideMany", list, list, obb, Vec3.class, float.class, boolean.class),
                        response.getField("temporalResponse"), response.getField("normal"),
                        response.getField("collisionResponse"));
            } catch (ReflectiveOperationException | LinkageError ex) {
                NeoForgeCarpet.LOGGER.warn("Create carriage movement collision is unavailable", ex);
                return null;
            }
        }

        Vec3 clip(CarpetPlayer bot, Entity carriage, Vec3 movement) throws ReflectiveOperationException {
            Object structure = contraption.invoke(carriage);
            if (structure == null) {
                return movement;
            }
            Object axes = rotation.invoke(carriage);
            Object transform = matrix.invoke(axes);
            Vec3 offset = (Vec3) translation.invoke(null, bot, anchor.invoke(carriage), transform, yaw.invoke(axes));
            AABB bounds = bot.getBoundingBox().move(offset).deflate(EPSILON);
            Vec3 localMotion = (Vec3) toLocal.invoke(transform, movement);

            var frame = new CollisionFrame(bot, structure, colliders.invoke(structure), list.newInstance(),
                    transform, !(boolean) tilted.invoke(axes));
            Vec3 direct = clipInFrame(frame, bounds, localMotion);
            if (direct == localMotion) {
                return movement;
            }
            Vec3 allowed = (Vec3) toGlobal.invoke(transform, direct);
            if (bot.onGround() && movement.y <= EPSILON && bot.maxUpStep() > 0
                    && movement.horizontalDistanceSqr() > allowed.horizontalDistanceSqr() + EPSILON) {
                Vec3 stepped = stepUp(frame, bounds, movement);
                if (stepped.horizontalDistanceSqr() > allowed.horizontalDistanceSqr() + EPSILON) {
                    return stepped;
                }
            }
            return allowed;
        }

        private Vec3 stepUp(CollisionFrame frame, AABB bounds, Vec3 movement) throws ReflectiveOperationException {
            Vec3 up = (Vec3) toLocal.invoke(frame.rotation(), new Vec3(0, frame.bot().maxUpStep(), 0));
            Vec3 lift = up.scale(sweep(frame, bounds, up).fraction());
            Vec3 horizontal = (Vec3) toLocal.invoke(frame.rotation(), movement.multiply(1, 0, 1));
            Vec3 across = clipInFrame(frame, bounds.move(lift), horizontal);
            Vec3 down = ((Vec3) toLocal.invoke(frame.rotation(), new Vec3(0, Math.min(movement.y, 0), 0)))
                    .subtract(lift);
            Vec3 raised = lift.add(across);
            Vec3 settle = down.scale(sweep(frame, bounds.move(raised), down).fraction());
            return (Vec3) toGlobal.invoke(frame.rotation(), raised.add(settle));
        }

        private Vec3 clipInFrame(CollisionFrame frame, AABB bounds, Vec3 motion) throws ReflectiveOperationException {
            // Create's broad phase checks the end of each sweep. Split unusually large moves.
            int steps = Mth.clamp((int) Math.ceil(motion.length() * 2), 1, 32);
            Vec3 step = motion.scale(1.0 / steps);
            Vec3 moved = Vec3.ZERO;
            boolean clipped = false;
            for (int i = 0; i < steps && step.lengthSqr() > EPSILON * EPSILON; i++) {
                AABB start = bounds.move(moved);
                var hit = sweep(frame, start, step);
                if (hit.fraction() == 1) {
                    moved = moved.add(step);
                    continue;
                }
                clipped = true;
                Vec3 advance = step.scale(hit.fraction());
                moved = moved.add(advance);
                step = step.subtract(hit.normal().scale(Math.min(0, step.dot(hit.normal()))));
                Vec3 slide = step.scale(1 - hit.fraction());
                if (slide.lengthSqr() > EPSILON * EPSILON) {
                    var next = sweep(frame, start.move(advance), slide);
                    moved = moved.add(slide.scale(next.fraction()));
                }
            }
            return clipped ? moved : motion;
        }

        private Hit sweep(CollisionFrame frame, AABB start, Vec3 movement) throws ReflectiveOperationException {
            Object shapes = frame.simplified();
            if (shapes == null) {
                shapes = list.newInstance();
                collect.invoke(null, frame.bot().level(), frame.contraption(),
                        start.expandTowards(movement), populate.newInstance(shapes));
            }
            Object body = box.newInstance(start);
            setRotation.invoke(body, frame.rotation());
            Object result = solve.invoke(null, shapes, frame.scratch(), body, movement,
                    frame.bot().maxUpStep(), frame.horizontalPass());
            double fraction = time.getDouble(result);
            Vec3 n = ((Vec3) normal.get(result)).normalize();
            if (fraction < 1 && n.dot(movement) < -EPSILON) {
                return new Hit(Math.max(0, fraction - EPSILON / movement.length()), n);
            }

            // At a touching face the solver may report discrete separation instead of a time of impact.
            Vec3 overlap = ((Vec3) separation.get(result)).normalize();
            if (overlap.dot(movement) < -EPSILON) {
                return new Hit(0, overlap);
            }
            return new Hit(1, Vec3.ZERO);
        }
    }

    private record CollisionFrame(CarpetPlayer bot, Object contraption, Object simplified, Object scratch,
                                  Object rotation, boolean horizontalPass) {
    }

    private record Hit(double fraction, Vec3 normal) {
    }
}
