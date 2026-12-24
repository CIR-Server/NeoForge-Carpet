package neoforge_carpet.rules;

import neoforge_carpet.mixin.rules.ProjectileArrowAccess;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Counts simulated flight ticks, including modded rounds that skip Projectile.tick(). */
public final class ProjectileLifetime {
    private static final String AGE = "neoforge_carpet:projectile_flight_ticks";
    private static final TagKey<EntityType<?>> PROJECTILES = tag("flight_projectiles");
    static final TagKey<EntityType<?>> EXEMPT = tag("projectile_lifetime_exempt");
    private static int limitTicks;

    private ProjectileLifetime() {}

    private static TagKey<EntityType<?>> tag(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("neoforge_carpet", path));
    }

    public static void register() {
        // Snapshot once per tick for config reloads, and immediately for in-tick commands.
        CarpetSettings.projectileLifetimeLimit.onChange(ProjectileLifetime::configure);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre event) ->
                configure(CarpetSettings.projectileLifetimeLimit.value()));
        NeoForge.EVENT_BUS.addListener(ProjectileSources::joined);
        NeoForge.EVENT_BUS.addListener(ProjectileLifetime::afterTick);
    }

    private static void configure(String value) {
        limitTicks = switch (value) {
            case "30s" -> 600;
            case "60s" -> 1200;
            case "120s" -> 2400;
            default -> 0;
        };
    }

    static boolean isRound(Entity entity) {
        return entity instanceof Projectile || (!(entity instanceof LivingEntity) && entity.getType().is(PROJECTILES));
    }

    private static void afterTick(EntityTickEvent.Post event) {
        if (limitTicks == 0) return;
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || entity.isRemoved()
                || !isRound(entity) || entity.isPassenger() || entity.onGround()) return;
        if (entity.getType().is(EXEMPT) || entity.getGravity() != 0.0 || ProjectileSources.exempt(level, entity)) return;
        if (entity instanceof AbstractArrow arrow &&
                (arrow.isNoPhysics() || ((ProjectileArrowAccess) arrow).carpet$embedded())) return;
        if (inBubbleColumn(level, entity.blockPosition())) return;

        // The server saves this per-entity counter in NeoForgeData. No wall clock, entity
        // scan or scheduled removal. Deflections and chunk unloads cannot reset it.
        var data = entity.getPersistentData();
        int spent = data.getInt(AGE);
        if (spent >= limitTicks - 1) {
            entity.discard();
        } else {
            data.putInt(AGE, Math.max(0, spent) + 1);
        }
    }

    private static boolean inBubbleColumn(ServerLevel level, BlockPos pos) {
        // A fast projectile can cross into an unloaded chunk on this tick. Never load it here.
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return false;
        var state = chunk.getBlockState(pos);
        // A trapped projectile can bob into the air block above the column.
        return state.is(Blocks.BUBBLE_COLUMN)
                || (state.isAir() && chunk.getBlockState(pos.below()).is(Blocks.BUBBLE_COLUMN));
    }
}
