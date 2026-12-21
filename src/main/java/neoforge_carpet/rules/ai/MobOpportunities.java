package neoforge_carpet.rules.ai;

import java.util.ArrayList;
import java.util.function.Predicate;
import neoforge_carpet.mixin.rules.ai.AvoidGoalAccess;
import neoforge_carpet.mixin.rules.ai.TargetGoalAccess;
import neoforge_carpet.script.access.MobEntityInterface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.horse.TraderLlama;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.entity.EntityTypeTest;

public final class MobOpportunities {
    private static final Predicate<BlockState> EGG = state -> state.is(Blocks.TURTLE_EGG);
    private static final Predicate<BlockState> FLOWER = state -> state.is(BlockTags.FLOWERS)
            && !state.getOptionalValue(BlockStateProperties.WATERLOGGED).orElse(false)
            && (!state.is(Blocks.SUNFLOWER) || state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER);

    private MobOpportunities() {}

    static boolean present(Mob mob, ServerLevel level, boolean seated) {
        double range = Math.clamp(mob.getAttributeValue(Attributes.FOLLOW_RANGE), 8, 64);
        if (inRange(mob, mob.getTarget(), range) || mob.isUsingItem()
                || mob instanceof Animal animal && animal.isInLove()
                || mob instanceof Creeper creeper && (creeper.isIgnited() || creeper.getSwellDir() > 0)
                || mob.isLeashed() && !(mob instanceof TraderLlama && mob.getLeashHolder() instanceof WanderingTrader)) {
            return true;
        }
        var brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && inRange(mob, brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null), range)) return true;
        if (blockTarget(mob, level)) return true;

        if (seated) {
            for (var player : level.players()) {
                if (!inRange(mob, player, range)) continue;
                if (mob instanceof Animal animal && (animal.isFood(player.getMainHandItem())
                        || animal.isFood(player.getOffhandItem()))) return true;
                if (mob instanceof Enemy && mob.canAttack(player)) return true;
            }
            if (mob instanceof Villager villager
                    && villager.getBrain().getSchedule().getActivityAt(Math.floorMod(level.getDayTime(), 24000)) == Activity.WORK) {
                var site = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
                if (site != null && site.dimension().equals(level.dimension())
                        && site.pos().closerToCenterThan(villager.position(), 1.73)) return true;
            }
        }

        // Ask the section index for the actual prey/predator class. A pen of passive animals
        // with no targeting goals should not scan every other animal in that pen.
        var goals = (MobEntityInterface) mob;
        var attacks = goals.getAI(true).getAvailableGoals();
        var actions = goals.getAI(false).getAvailableGoals();
        boolean specialized = mob instanceof Frog || mob instanceof AbstractVillager || mob instanceof Zombie
                || mob instanceof SnowGolem || mob instanceof EnderMan;
        if (!specialized && attacks.isEmpty() && actions.isEmpty()) return false;
        var area = mob.getBoundingBox().inflate(range, Math.min(8, range), range);
        if (mob instanceof Frog && frogPrey(mob, level, area, range)) return true;
        if (mob instanceof EnderMan && any(level, area,
                Endermite.class, other -> inRange(mob, other, range))) return true;
        if (mob instanceof Zombie && (any(level, area, AbstractGolem.class, other -> inRange(mob, other, range))
                || any(level, area, AbstractVillager.class, other -> inRange(mob, other, range)))) return true;
        if ((mob instanceof AbstractVillager || mob instanceof SnowGolem)
                && any(level, area, Mob.class, other -> other instanceof Enemy && inRange(mob, other, range))) return true;

        // Avoid canUse(): many goals mutate paths, consume random numbers or set targets.
        mob.getSensing().tick();
        for (var wrapped : attacks) {
            if (!(wrapped.getGoal() instanceof TargetGoalAccess goal)) continue;
            var type = goal.carpet$targetType();
            if (Player.class.isAssignableFrom(type) && !seated) continue;
            if (mob instanceof Zombie && (type == AbstractVillager.class || AbstractGolem.class.isAssignableFrom(type))) continue;
            if (any(level, area, type, other -> other != mob && goal.carpet$conditions().test(mob, other))) return true;
        }
        for (var wrapped : actions) {
            if (wrapped.getGoal() instanceof AvoidGoalAccess goal
                    && (seated || !Player.class.isAssignableFrom(goal.carpet$avoidType()))
                    && any(level, area, goal.carpet$avoidType(),
                            other -> other != mob && goal.carpet$avoidConditions().test(mob, other))) return true;
        }
        return false;
    }

    private static boolean frogPrey(Mob mob, ServerLevel level, AABB area, double range) {
        // The section's class index already tracks additions, removals and movement.
        // Restrict the query only if every currently tagged prey type is known
        // to extend Slime. Never cache prey or tag contents between AI checks.
        var food = BuiltInRegistries.ENTITY_TYPE.getTag(EntityTypeTags.FROG_FOOD).orElse(null);
        if (food != null && food.size() > 0 && food.size() <= 3) {
            boolean onlySlimes = true;
            for (int i = 0; i < food.size(); i++) {
                var type = food.get(i).value();
                if (type != EntityType.SLIME && type != EntityType.MAGMA_CUBE && type != MazeSlime.TYPE) {
                    onlySlimes = false;
                    break;
                }
            }
            if (onlySlimes) return any(level, area, Slime.class, other -> inRange(mob, other, range) && Frog.canEat(other));
        }
        return any(level, area, Mob.class, other -> inRange(mob, other, range) && Frog.canEat(other));
    }

    private static final class MazeSlime {
        static final EntityType<?> TYPE = resolve();

        private static EntityType<?> resolve() {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(
                    ResourceLocation.fromNamespaceAndPath("twilightforest", "maze_slime")).orElse(null);
            if (type == null) return null;
            try {
                var maze = Class.forName("twilightforest.entity.monster.MazeSlime", false, MobOpportunities.class.getClassLoader());
                return Slime.class.isAssignableFrom(maze) ? type : null;
            } catch (ClassNotFoundException | LinkageError | SecurityException ignored) {
                return null;
            }
        }
    }

    private static <T extends LivingEntity> boolean any(ServerLevel level, AABB area, Class<T> type, Predicate<T> test) {
        var result = new ArrayList<T>(1);
        level.getEntities(EntityTypeTest.forClass(type), area, test, result, 1);
        return !result.isEmpty();
    }

    private static boolean inRange(Mob mob, LivingEntity target, double range) {
        return target != null && target.isAlive() && !target.isSpectator() && target.level() == mob.level()
                && mob.distanceToSqr(target) <= range * range;
    }

    private static boolean blockTarget(Mob mob, ServerLevel level) {
        BlockPos pos = mob.blockPosition();
        if (mob instanceof Frog && Cake.MATCH != null && nearbyBlock(level, pos, 10, 10, Cake.MATCH)) return true;
        if (mob instanceof Sheep) {
            return level.getBlockState(pos).is(Blocks.SHORT_GRASS) || level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK);
        }
        if (mob instanceof Bee bee) {
            if (bee.hasNectar() || level.isRaining() || level.isNight()) return bee.hasHive() || bee.hasNectar();
            if (bee.hasSavedFlowerPos() && level.isLoaded(bee.getSavedFlowerPos())
                    && FLOWER.test(level.getBlockState(bee.getSavedFlowerPos()))) return true;
            return nearbyBlock(level, pos, 5, 5, FLOWER);
        }
        return mob.getType().is(EntityTypeTags.UNDEAD) && nearbyBlock(level, pos, 24, 4, EGG);
    }

    private static final class Cake {
        static final Predicate<BlockState> MATCH = predicate();

        // Resolve after registries are populated. If another release changes the block, use the original goal.
        private static Predicate<BlockState> predicate() {
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("mynethersdelight", "magma_cake_block"));
            if (block == null || !block.getClass().getName().equals(
                    "com.soytutta.mynethersdelight.common.block.feasts.MagmaCakeBlock")) return null;
            var type = block.getClass();
            return state -> type.isInstance(state.getBlock());
        }
    }

    public static boolean noMagmaCake(ServerLevel level, BlockPos center, int radius, int height) {
        return Cake.MATCH != null && !nearbyBlock(level, center, radius, height, Cake.MATCH, true);
    }

    private static boolean nearbyBlock(ServerLevel level, BlockPos center, int radius, int height, Predicate<BlockState> match) {
        return nearbyBlock(level, center, radius, height, match, false);
    }

    // For a negative proof, a missing chunk or a palette hit is inconclusive. For wakeups,
    // inspect actual blocks in matching sections and never request a chunk load.
    private static boolean nearbyBlock(ServerLevel level, BlockPos center, int radius, int height,
                                       Predicate<BlockState> match, boolean paletteOnly) {
        int x0 = center.getX() - radius, x1 = center.getX() + radius;
        int z0 = center.getZ() - radius, z1 = center.getZ() + radius;
        int y0 = Math.max(level.getMinBuildHeight(), center.getY() - height);
        int y1 = Math.min(level.getMaxBuildHeight() - 1, center.getY() + height);
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    if (paletteOnly) return true;
                    continue;
                }
                for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                    var section = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                    if (section.hasOnlyAir() || !section.maybeHas(match)) continue;
                    if (paletteOnly) return true;
                    for (int y = Math.max(y0, cy << 4); y <= Math.min(y1, (cy << 4) + 15); y++) {
                        for (int z = Math.max(z0, cz << 4); z <= Math.min(z1, (cz << 4) + 15); z++) {
                            for (int x = Math.max(x0, cx << 4); x <= Math.min(x1, (cx << 4) + 15); x++) {
                                if (!match.test(section.getBlockState(x & 15, y & 15, z & 15))) continue;
                                if (match != EGG || chunk.getBlockState(new BlockPos(x, y + 1, z)).isAir()
                                        && chunk.getBlockState(new BlockPos(x, y + 2, z)).isAir()) return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }
}
