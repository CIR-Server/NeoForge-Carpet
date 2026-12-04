package neoforge_carpet.metrics.lifetime;

import java.lang.StackWalker.StackFrame;
import java.util.Iterator;

/** Sources recorded in addition to the native mob spawn types. */
public enum SpawnSource {
    PLAYER_DROP(0xF8D878), PLAYER_DEATH(0xDCA268), MOB_DEATH(0xF9A07D), MOB_PRODUCTION(0xAAF09D),
    MOB_THROW(0xD0D989), SHEARING(0xE8F1D1), BLOCK_DROP(0xD1E6F0), BLOCK_BREAK(0xD1E6F0), CONTAINER_SPILL(0xC6A58B),
    EXPLOSION(0xFF5555), DISPENSER(0xA3D3D1), DROPPER(0xA4C79E), FISHING(0x73CFFF),
    FALLING_BLOCK(0xE7C08B), VEHICLE_BREAK(0xF9B99B), DECORATION_BREAK(0xDEBFD2), LOOT_COMMAND(0xCAE36E),
    SUMMON_COMMAND(0xD7B7FF), GIVE_COMMAND(0x8BF1C6), DIMENSION_ARRIVAL(0xAD95F2), BREEDING_XP(0xEF8EAB),
    TRADING_XP(0x94E66E), SMELTING_XP(0xFFB263), BLOCK_XP(0xE1F38C), DRAGON_XP(0xEA9AFF),
    BOTTLE_XP(0x93E5E7), EXPERIENCE_AWARD(0xC9F360), CREATE_FUNNEL(0xF0BD61), CREATE_CHUTE(0xA5C2EE),
    CREATE_BELT(0x6CCFEF), CREATE_CRUSHER(0xDF94BC), CREATE_SAW(0xD4AD77), CREATE_FAN(0xF6A66B),
    CREATE_PRESS(0xC4B5E3), CREATE_DEPLOYER(0xC49AEC), CREATE_BLOCK_BREAKER(0xE6C29A), CREATE_MILLSTONE(0xB4BFCC),
    CREATE_CRAFTER(0xDCD17F), CREATE_ARM(0xC8DD90), CREATE_BASIN(0x7ADCDA), CREATE_EJECTOR(0x8FBDD5),
    CREATE_DEPOT(0xB4A0D9), CREATE_TUNNEL(0x70BDB5), CREATE_CHAIN(0x89CBAB), CREATE_DRAIN(0x7FB8EA),
    CREATE_PACKAGE(0xDDAD8F), CREATE_TRAIN(0xBBAC88), CREATE_XP_NUGGET(0xC3F073), CREATE_CONTRAPTION(0xA1BADD),
    CREATE_OTHER(0xB5CED0), CEI_PIPE_XP(0x79EEA8), CEI_FLUID_XP(0x66D58A), CEI_OTHER(0x9BCCB7),
    RAID(0xF5868D), ZOMBIE_REINFORCEMENT(0xE7AE69), INFESTED_BLOCK_BREAK(0xC6A179), SUMMONED(0xB59BFF),
    CREATE_PHYSICAL_STRUCTURE(0x81D5AC);

    final int color;

    SpawnSource(int color) {
        this.color = color;
    }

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
                case BLOCK_BREAK -> {
                    if (fallback == null || fallback == BLOCK_DROP) {
                        fallback = source;
                    }
                }
                case CREATE_OTHER, CEI_OTHER -> {
                    if (fallback == null || fallback == BLOCK_DROP || fallback == BLOCK_BREAK || fallback == CONTAINER_SPILL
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
        if (!experience) {
            SpawnSource output = movingOutput(owner, method);
            if (output != null) {
                return output;
            }
        }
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
            case "atomicstryker.infernalmobs.common.InfernalMobsCore" ->
                    method.equals("dropLootForEnt") || method.equals("dropRandomEnchantedItems") ? MOB_DEATH : null;
            case "net.minecraft.world.entity.Entity" -> method.equals("spawnAtLocation") ? MOB_PRODUCTION : null;
            case "net.minecraft.world.level.block.Block" -> {
                if (experience) {
                    yield method.equals("popExperience") ? BLOCK_XP : null;
                }
                if (method.equals("dropResources")) {
                    yield BLOCK_BREAK;
                }
                yield method.startsWith("popResource") ? BLOCK_DROP : null;
            }
            case "net.neoforged.neoforge.common.CommonHooks" ->
                    !experience && method.equals("handleBlockDrops") ? BLOCK_BREAK : null;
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

    private static SpawnSource movingOutput(String owner, String method) {
        return switch (owner) {
            case "com.simibubi.create.api.behaviour.movement.MovementBehaviour" ->
                    method.equals("collectOrDropItem") ? CREATE_CONTRAPTION : null;
            case "com.simibubi.create.api.contraption.dispenser.DefaultMountedDispenseBehavior" ->
                    method.equals("spawnItem") ? CREATE_CONTRAPTION : null;
            case CREATE + "logistics.funnel.FunnelMovementBehaviour" ->
                    method.equals("extract") ? CREATE_CONTRAPTION : null;
            case CREATE + "kinetics.saw.SawMovementBehaviour" ->
                    method.equals("dropItemFromCutTree") ? CREATE_CONTRAPTION : null;
            case CREATE + "processing.basin.BasinMovementBehaviour" ->
                    method.equals("lambda$dump$1") ? CREATE_CONTRAPTION : null;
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
