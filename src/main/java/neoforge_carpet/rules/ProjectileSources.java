package neoforge_carpet.rules;

import neoforge_carpet.compat.MovingDeployer;
import neoforge_carpet.compat.SableSubLevels;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforgespi.language.IModInfo;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Record launch provenance before the shooter unloads or the round leaves the structure. */
public final class ProjectileSources {
    private static final String PROTECTED = "neoforge_carpet:projectile_lifetime_protected";
    private static final ThreadLocal<Boolean> MOUNTED = new ThreadLocal<>();
    private static final Set<String> WEAPON_MODS = structureMods();
    private static final ClassValue<Boolean> CANNON_AMMO =
            subclassesOf("rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile");
    private static final ClassValue<Boolean> CONTRAPTION =
            subclassesOf("com.simibubi.create.content.contraptions.AbstractContraptionEntity");

    // Never resolve optional mod classes or their mixin accessors when the mod is absent.
    private static ClassValue<Boolean> subclassesOf(String name) {
        return new ClassValue<>() {
            @Override
            protected Boolean computeValue(Class<?> type) {
                for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                    if (c.getName().equals(name)) return true;
                }
                return false;
            }
        };
    }

    private ProjectileSources() {}

    public interface TicketOwners {
        boolean carpet$ownsTicket(UUID owner);
    }

    // A dependency on base Create alone does not establish that a weapon belongs to
    // a moving structure. Include dedicated physics and cannon add-ons, even without
    // a traceable shooter. Other integrations can tag their rounds or launchers.
    private static Set<String> structureMods() {
        Set<String> platforms = Set.of("createbigcannons", "sable", "simulated", "aeronautics", "aeronautics_bundled");
        Set<String> result = new HashSet<>(platforms);
        for (var mod : ModList.get().getMods()) {
            for (var dep : mod.getDependencies()) {
                if (dep.getType() == IModInfo.DependencyType.REQUIRED && platforms.contains(dep.getModId())) {
                    result.add(mod.getModId());
                    break;
                }
            }
        }
        return Set.copyOf(result);
    }

    public static <T> T mountedDispense(Supplier<T> call) {
        if (MOUNTED.get() != null) return call.get();
        MOUNTED.set(true);
        try {
            return call.get();
        } finally {
            MOUNTED.remove();
        }
    }

    public static void projected(Entity entity) {
        if (entity.level() instanceof ServerLevel && ProjectileLifetime.isRound(entity)) mark(entity);
    }

    static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Entity round = event.getEntity();
        if (!ProjectileLifetime.isRound(round)) return;
        if (CANNON_AMMO.get(round.getClass()) || fromStructureMod(round) || ownsTicket(level, round)) {
            mark(round);
            return;
        }
        if (event.loadedFromDisk()) return;
        if (MOUNTED.get() != null || protectedSource(level, round.getVehicle())
                || (round instanceof TraceableEntity trace && protectedSource(level, trace.getOwner()))) mark(round);
    }

    private static boolean fromStructureMod(Entity entity) {
        return WEAPON_MODS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace());
    }

    private static boolean protectedSource(ServerLevel level, Entity source) {
        for (Entity e = source; e != null; e = e.getVehicle()) {
            if (CONTRAPTION.get(e.getClass()) || e instanceof MovingDeployer actor && actor.carpet$isMoving()
                    || e.getType().is(ProjectileLifetime.EXEMPT) || ownsTicket(level, e)
                    || SableSubLevels.contains(level, e.blockPosition())
                    || (ProjectileLifetime.isRound(e) && e.getPersistentData().getBoolean(PROTECTED))) return true;
        }
        return false;
    }

    private static boolean ownsTicket(ServerLevel level, Entity entity) {
        return ((TicketOwners) level.getChunkSource().chunkMap.getDistanceManager()).carpet$ownsTicket(entity.getUUID());
    }

    private static void mark(Entity round) {
        round.getPersistentData().putBoolean(PROTECTED, true);
    }

    static boolean exempt(ServerLevel level, Entity round) {
        if (round.getPersistentData().getBoolean(PROTECTED)) return true;
        // A projectile may start loading chunks only after it has begun flying.
        if (ownsTicket(level, round)) {
            mark(round);
            return true;
        }
        return false;
    }
}
