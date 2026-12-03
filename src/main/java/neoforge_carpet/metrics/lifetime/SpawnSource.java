package neoforge_carpet.metrics.lifetime;

import java.lang.StackWalker.StackFrame;
import java.util.Iterator;

/** Attributes a newly added drop to the producer that reached ServerLevel. */
enum SpawnSource {
    PLAYER_DROP, PLAYER_DEATH, MOB_DEATH, MOB_PRODUCTION, MOB_THROW, SHEARING,
    BLOCK_DROP, CONTAINER_SPILL, EXPLOSION, DISPENSER, DROPPER, FISHING, FALLING_BLOCK,
    VEHICLE_BREAK, DECORATION_BREAK, LOOT_COMMAND, SUMMON_COMMAND, GIVE_COMMAND, DIMENSION_ARRIVAL,
    BREEDING_XP, TRADING_XP, SMELTING_XP, BLOCK_XP, DRAGON_XP, BOTTLE_XP, EXPERIENCE_AWARD,
    CREATE_FUNNEL, CREATE_CHUTE, CREATE_BELT, CREATE_CRUSHER, CREATE_SAW, CREATE_FAN, CREATE_PRESS,
    CREATE_DEPLOYER, CREATE_BLOCK_BREAKER, CREATE_MILLSTONE, CREATE_CRAFTER, CREATE_ARM, CREATE_BASIN,
    CREATE_EJECTOR, CREATE_DEPOT, CREATE_TUNNEL, CREATE_CHAIN, CREATE_DRAIN, CREATE_PACKAGE, CREATE_TRAIN,
    CREATE_XP_NUGGET, CREATE_CONTRAPTION, CREATE_OTHER,
    CEI_PIPE_XP, CEI_FLUID_XP, CEI_OTHER;

    private static final StackWalker WALKER = StackWalker.getInstance();
    private static final String CREATE = "com.simibubi.create.content.";
    private static final String CEI = "plus.dragons.createenchantmentindustry.";

    static SpawnSource forDrop(boolean experience) {
        return WALKER.walk(frames -> trace(frames.iterator(), experience));
    }

    private static SpawnSource trace(Iterator<StackFrame> frames, boolean experience) {
        SpawnSource fallback = null;
        boolean reachedWorld = false;
        while (frames.hasNext()) {
            StackFrame frame = frames.next();
            String owner = frame.getClassName();
            String method = frame.getMethodName();
            if (owner.equals("net.minecraft.server.level.ServerLevel")) {
                if (method.equals("addDuringTeleport")) {
                    return DIMENSION_ARRIVAL;
                }
                reachedWorld = reachedWorld || method.startsWith("add") || method.startsWith("tryAdd");
                if (method.equals("tick")) {
                    break;
                }
                continue;
            }
            if (!reachedWorld) {
                continue;
            }
            if (owner.startsWith("net.neoforged.bus.") || owner.equals(LifetimeTracker.class.getName())) {
                // A listener can spawn another entity during a join. Stop at the enclosing event.
                break;
            }
            SpawnSource source = source(owner, method, experience);
            if (source == null) {
                continue;
            }
            switch (source) {
                case BLOCK_DROP, CONTAINER_SPILL, PLAYER_DROP, MOB_PRODUCTION, DISPENSER, EXPERIENCE_AWARD -> {
                    if (fallback == null) {
                        fallback = source;
                    }
                }
                case CREATE_OTHER, CEI_OTHER -> {
                    if (fallback == null || fallback == BLOCK_DROP || fallback == CONTAINER_SPILL
                            || fallback == EXPERIENCE_AWARD) {
                        fallback = source;
                    }
                }
                default -> {
                    return source;
                }
            }
        }
        return fallback;
    }

    private static SpawnSource source(String owner, String method, boolean experience) {
        if (owner.startsWith(CREATE)) {
            return createSource(owner);
        }
        if (owner.startsWith(CEI)) {
            return switch (owner.substring(CEI.length())) {
                case "common.fluids.experience.ExperienceEffectHandler" -> experience ? CEI_PIPE_XP : null;
                case "common.fluids.experience.ExperienceFluidType" -> experience ? CEI_FLUID_XP : null;
                default -> owner.startsWith("common.", CEI.length()) ? CEI_OTHER : null;
            };
        }
        return switch (owner) {
            case "net.minecraft.world.entity.player.Player", "net.minecraft.server.level.ServerPlayer" -> switch (method) {
                case "die", "dropEquipment", "dropAllDeathLoot", "dropExperience" -> PLAYER_DEATH;
                case "drop" -> PLAYER_DROP;
                default -> null;
            };
            case "net.minecraft.world.entity.LivingEntity" -> method.contains("DeathLoot") || method.equals("dropExperience")
                    ? MOB_DEATH : null;
            case "net.minecraft.world.entity.Entity" -> method.equals("spawnAtLocation") ? MOB_PRODUCTION : null;
            case "net.minecraft.world.level.block.Block" -> experience && method.equals("popExperience") ? BLOCK_XP
                    : method.startsWith("popResource") || method.equals("dropResources") ? BLOCK_DROP : null;
            case "net.minecraft.world.Containers", "net.minecraft.world.inventory.AbstractContainerMenu" ->
                    method.startsWith("drop") || method.equals("clearContainer") ? CONTAINER_SPILL : null;
            case "net.minecraft.world.level.Explosion" -> EXPLOSION;
            case "net.minecraft.core.dispenser.DefaultDispenseItemBehavior", "net.minecraft.world.level.block.DispenserBlock" -> DISPENSER;
            case "net.minecraft.world.level.block.DropperBlock" -> DROPPER;
            case "net.minecraft.world.entity.projectile.FishingHook" -> FISHING;
            case "net.minecraft.world.entity.item.FallingBlockEntity" -> FALLING_BLOCK;
            case "net.minecraft.world.entity.vehicle.Boat", "net.minecraft.world.entity.vehicle.AbstractMinecart",
                 "net.minecraft.world.entity.vehicle.ContainerEntity" -> VEHICLE_BREAK;
            case "net.minecraft.world.entity.decoration.ItemFrame", "net.minecraft.world.entity.decoration.Painting",
                 "net.minecraft.world.entity.decoration.ArmorStand" -> DECORATION_BREAK;
            case "net.minecraft.world.entity.animal.Sheep", "net.minecraft.world.entity.animal.MushroomCow",
                 "net.minecraft.world.entity.monster.Bogged", "net.minecraft.world.entity.animal.SnowGolem" ->
                    method.equals("shear") ? SHEARING : null;
            case "net.minecraft.world.entity.ai.behavior.BehaviorUtils",
                 "net.minecraft.world.entity.monster.piglin.PiglinAi" ->
                    (method.equals("throwItem") || method.startsWith("throwItems")) ? MOB_THROW : null;
            case "net.minecraft.server.commands.LootCommand" -> LOOT_COMMAND;
            case "net.minecraft.server.commands.SummonCommand" -> SUMMON_COMMAND;
            case "net.minecraft.server.commands.GiveCommand" -> GIVE_COMMAND;
            case "net.minecraft.world.entity.animal.Animal" -> experience && method.equals("spawnChildFromBreeding") ? BREEDING_XP : null;
            case "net.minecraft.world.entity.npc.Villager" -> experience && method.equals("rewardTradeXp") ? TRADING_XP : null;
            case "net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity" -> experience ? SMELTING_XP : null;
            case "net.minecraft.world.entity.boss.enderdragon.EnderDragon" -> experience ? DRAGON_XP : null;
            case "net.minecraft.world.entity.projectile.ThrownExperienceBottle" -> experience ? BOTTLE_XP : null;
            case "net.minecraft.world.entity.ExperienceOrb" -> method.equals("award") ? EXPERIENCE_AWARD : null;
            default -> null;
        };
    }

    private static SpawnSource createSource(String owner) {
        if (owner.equals(CREATE + "materials.ExperienceNuggetItem")) {
            return CREATE_XP_NUGGET;
        }
        int section = owner.indexOf('.', CREATE.length());
        int family = section < 0 ? -1 : owner.indexOf('.', section + 1);
        if (family < 0) {
            return CREATE_OTHER;
        }
        return switch (owner.substring(CREATE.length(), family)) {
            case "logistics.funnel" -> CREATE_FUNNEL;
            case "logistics.chute" -> CREATE_CHUTE;
            case "kinetics.belt" -> CREATE_BELT;
            case "kinetics.crusher" -> CREATE_CRUSHER;
            case "kinetics.saw" -> CREATE_SAW;
            case "kinetics.fan" -> CREATE_FAN;
            case "kinetics.press" -> CREATE_PRESS;
            case "kinetics.deployer" -> CREATE_DEPLOYER;
            case "kinetics.drill", "kinetics.base" -> CREATE_BLOCK_BREAKER;
            case "kinetics.millstone" -> CREATE_MILLSTONE;
            case "kinetics.crafter" -> CREATE_CRAFTER;
            case "kinetics.mechanicalArm" -> CREATE_ARM;
            case "processing.basin" -> CREATE_BASIN;
            case "logistics.depot" -> owner.endsWith(".EjectorBlockEntity") ? CREATE_EJECTOR : CREATE_DEPOT;
            case "logistics.tunnel" -> CREATE_TUNNEL;
            case "kinetics.chainConveyor" -> CREATE_CHAIN;
            case "fluids.drain" -> CREATE_DRAIN;
            case "logistics.packager", "logistics.box", "logistics.packagePort" -> CREATE_PACKAGE;
            default -> owner.startsWith("trains.", CREATE.length()) ? CREATE_TRAIN
                    : owner.startsWith("contraptions.", CREATE.length()) ? CREATE_CONTRAPTION : CREATE_OTHER;
        };
    }
}
