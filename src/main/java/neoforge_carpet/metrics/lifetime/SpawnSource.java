package neoforge_carpet.metrics.lifetime;

import java.lang.StackWalker.StackFrame;
import java.util.Iterator;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;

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
    CREATE_OTHER(0xB5CED0), CREATE_SUPER_GLUE(0x8FD38F), CREATE_CONTRAPTION_ENTITY(0x7EC8C8),
    CREATE_ADDITION(0xD6B36A), CREATE_ADDITION_MILL(0xC8A85A), CEI_PIPE_XP(0x79EEA8), CEI_FLUID_XP(0x66D58A),
    CEI_SALVAGING(0x9FD8B8), CEI_GRINDSTONE(0xB8C8D8), CEI_CRUSHING_XP(0xA8E8C8), CEI_OTHER(0x9BCCB7),
    AE2_TINY_TNT(0xD98A8A), AE2_OTHER(0x9AA7E8),
    APOTHEOSIS_BOSS(0xE8A1C8), APOTHEOSIS_ELITE(0xC8A8E8), APOTHEOSIS_INVADER(0xD890B8),
    APOTHEOSIS_SALVAGE(0xB8D8A8), APOTHEOSIS_OTHER(0xC8C8A8),
    LIGHTNING_VILLAGER(0xC8A0E8), LIGHTNING_PIG(0xE8A0A0), VILLAGER_INFECTED(0xB8A0C8),
    LIGHTNING_NATURAL(0xD8E070), LIGHTNING_COMMAND(0xB8A0FF), LIGHTNING_CEI(0x9FE8D8),
    LIGHTNING_OVERLOAD_CRYSTAL(0xE8B860), LIGHTNING_AE2LT(0xD8B0E8), LIGHTNING_TRIDENT(0x80D8FF),
    LIGHTNING_OTHER(0xC8C8C8),
    CREATE_STRUCTURE_RESTORE(0x81D5AC), PAINTING_PLACE(0xD8C8A0), ITEM_FRAME_PLACE(0xB8C8A0),
    BREEDING(0xEF8EAB), EGG_HATCH(0xF0D080), FROGSPAWN_HATCH(0x90C890), TADPOLE_GROWTH(0x70B890),
    SLIME_SPLIT(0x90D070), MAGMA_CUBE_SPLIT(0xE07850), SLUDGE_SPLIT(0x8090A0),
    OOZING_POTION(0xA0C860), INFESTED_POTION(0xB090C0),
    RAID(0xF5868D), ZOMBIE_REINFORCEMENT(0xE7AE69), INFESTED_BLOCK_BREAK(0xC6A179), SUMMONED(0xB59BFF),
    CREATE_PHYSICAL_STRUCTURE(0x81D5AC),
    POWER_POINT_THROW(0x88D8FF), MAID_FAIRY_POWER_POINT(0xF2A6C8),
    POWER_POINT_OTHER(0xB8C8E8);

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

    static SpawnSource forContraptionRestore() {
        return WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                if (frame.getClassName().equals("com.simibubi.create.content.contraptions.Contraption")) {
                    String method = frame.getMethodName();
                    if (method.equals("addBlocksToWorld") || method.equals("addPassengersToWorld")) {
                        return CREATE_STRUCTURE_RESTORE;
                    }
                }
            }
            return null;
        });
    }

    static SpawnSource forPowerPointJoin() {
        return WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                String method = frame.getMethodName();
                if (owner.equals("com.github.tartaricacid.touhoulittlemaid.entity.projectile.EntityThrowPowerPoint")
                        && method.equals("onHit")) {
                    return POWER_POINT_THROW;
                }
                if (owner.startsWith("com.github.tartaricacid.touhoulittlemaid.entity.monster.")) {
                    return MAID_FAIRY_POWER_POINT;
                }
                if (owner.startsWith("net.minecraft.server.commands.")
                        || owner.startsWith("net.minecraft.commands.")) {
                    return LOOT_COMMAND;
                }
            }
            return POWER_POINT_OTHER;
        });
    }

    static SpawnSource forLightningJoin() {        return WALKER.walk(frames -> {
            boolean sawAe2lt = false;
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                String method = frame.getMethodName();
                if (owner.equals("net.minecraft.world.entity.projectile.ThrownTrident")) {
                    return LIGHTNING_TRIDENT;
                }
                if (owner.equals("net.minecraft.server.commands.SummonCommand")) {
                    return LIGHTNING_COMMAND;
                }
                if (owner.equals("net.minecraft.server.level.ServerLevel")
                        && (method.equals("tickChunk") || method.equals("tickWeather") || method.equals("advanceWeatherCycle"))) {
                    return LIGHTNING_NATURAL;
                }
                if (owner.equals("plus.dragons.createenchantmentindustry.util.BlazeLightningHelper")
                        || owner.equals("plus.dragons.createenchantmentindustry.common.fluids.experience.BlazeExperienceBlockEntity")) {
                    return LIGHTNING_CEI;
                }
                if (owner.startsWith("com.moakiee.ae2lt.")) {
                    sawAe2lt = true;
                    if (owner.equals("com.moakiee.ae2lt.event.ArtificialLightningHandler")
                            || owner.equals("com.moakiee.ae2lt.entity.OverloadTntEntity")) {
                        return LIGHTNING_OVERLOAD_CRYSTAL;
                    }
                }
            }
            return sawAe2lt ? LIGHTNING_AE2LT : LIGHTNING_OTHER;
        });
    }

    /** Identifies mod-spawned mobs that bypass FinalizeSpawnEvent, such as Apotheosis invaders. */
    static SpawnSource forMobJoin(Entity entity) {
        return WALKER.walk(frames -> {
            for (Iterator<StackFrame> iterator = frames.iterator(); iterator.hasNext(); ) {
                StackFrame frame = iterator.next();
                String owner = frame.getClassName();
                String method = frame.getMethodName();
                if (owner.equals("net.minecraft.world.effect.OozingMobEffect")) {
                    return OOZING_POTION;
                }
                if (owner.equals("net.minecraft.world.effect.InfestedMobEffect")) {
                    return INFESTED_POTION;
                }
                if (owner.equals("net.minecraft.world.entity.animal.Animal")
                        && (method.equals("spawnChildFromBreeding") || method.equals("finalizeSpawnChildFromBreeding"))) {
                    return BREEDING;
                }
                if (owner.equals("net.minecraft.world.entity.projectile.ThrownEgg")
                        && (method.equals("onHit") || method.equals("handleEntityEvent"))) {
                    return EGG_HATCH;
                }
                if (owner.equals("net.minecraft.world.level.block.FrogspawnBlock")
                        && (method.equals("spawnTadpoles") || method.equals("hatchFrogspawn"))) {
                    return FROGSPAWN_HATCH;
                }
                if (owner.equals("net.minecraft.world.entity.animal.frog.Tadpole") && method.equals("ageUp")) {
                    return TADPOLE_GROWTH;
                }
                if (owner.equals("net.minecraft.world.entity.monster.Slime") && method.equals("remove")) {
                    String className = entity.getClass().getName();
                    if (className.equals("com.kyanite.deeperdarker.content.entities.Sludge")) {
                        return SLUDGE_SPLIT;
                    }
                    if (className.equals("net.minecraft.world.entity.monster.MagmaCube")) {
                        return MAGMA_CUBE_SPLIT;
                    }
                    String type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
                    if (type.equals("deeperdarker:sludge")) {
                        return SLUDGE_SPLIT;
                    }
                    if (type.equals("minecraft:magma_cube")) {
                        return MAGMA_CUBE_SPLIT;
                    }
                    return SLIME_SPLIT;
                }
                if (owner.equals("dev.shadowsoffire.apotheosis.mobs.ApothMobEvents")) {
                    String lower = method.toLowerCase(java.util.Locale.ROOT);
                    if (lower.contains("invader")) {
                        return APOTHEOSIS_INVADER;
                    }
                    if (lower.contains("elite")) {
                        return APOTHEOSIS_ELITE;
                    }
                }
                if (owner.equals("dev.shadowsoffire.apotheosis.mobs.types.Invader")) {
                    return APOTHEOSIS_INVADER;
                }
                if (owner.equals("dev.shadowsoffire.apotheosis.mobs.types.Elite")) {
                    return APOTHEOSIS_ELITE;
                }
                if (owner.equals("dev.shadowsoffire.apotheosis.mobs.BossSpawnerBlock$BossSpawnerTile")
                        || owner.equals("dev.shadowsoffire.apotheosis.item.BossSummonerItem")
                        || owner.equals("dev.shadowsoffire.apotheosis.commands.BossCommand")) {
                    return APOTHEOSIS_BOSS;
                }
                if (owner.equals("net.minecraft.world.entity.npc.Villager") && method.equals("thunderHit")) {
                    return LIGHTNING_VILLAGER;
                }
                if (owner.equals("net.minecraft.world.entity.animal.Pig") && method.equals("thunderHit")) {
                    return LIGHTNING_PIG;
                }
                if (owner.equals("net.minecraft.world.entity.monster.Zombie") && method.equals("killedEntity")) {
                    return VILLAGER_INFECTED;
                }
                if (owner.equals("net.minecraft.world.entity.npc.Villager") && method.equals("convertTo")) {
                    return VILLAGER_INFECTED;
                }
            }
            return null;
        });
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
        if (owner.startsWith("com.mrh0.createaddition.")) {
            return owner.contains(".rolling_mill.") ? CREATE_ADDITION_MILL : CREATE_ADDITION;
        }
        if (owner.equals("appeng.entity.TinyTNTPrimedEntity")) {
            return AE2_TINY_TNT;
        }
        if (owner.startsWith("appeng.")) {
            return AE2_OTHER;
        }
        if (owner.startsWith("dev.shadowsoffire.apotheosis.")) {
            return apotheosisSource(owner);
        }
        if (owner.startsWith(CEI)) {
            String path = owner.substring(CEI.length());
            if (path.contains(".kinetics.fan.salvaging.")) {
                return CEI_SALVAGING;
            }
            if (path.contains(".kinetics.grindstone.")) {
                return CEI_GRINDSTONE;
            }
            if (path.equals("common.kinetics.crusher.CrushingWheelExperience")) {
                return CEI_CRUSHING_XP;
            }
            return switch (path) {
                case "common.fluids.experience.ExperienceEffectHandler" -> experience ? CEI_PIPE_XP : null;
                case "common.fluids.experience.ExperienceFluidType" -> experience ? CEI_FLUID_XP : null;
                default -> path.startsWith("common.") ? CEI_OTHER : null;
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

    private static SpawnSource apotheosisSource(String owner) {
        if (owner.equals("dev.shadowsoffire.apotheosis.mobs.BossSpawnerBlock$BossSpawnerTile")
                || owner.equals("dev.shadowsoffire.apotheosis.item.BossSummonerItem")
                || owner.equals("dev.shadowsoffire.apotheosis.commands.BossCommand")) {
            return APOTHEOSIS_BOSS;
        }
        if (owner.equals("dev.shadowsoffire.apotheosis.mobs.types.Invader")) {
            return APOTHEOSIS_INVADER;
        }
        if (owner.equals("dev.shadowsoffire.apotheosis.mobs.types.Elite")
                || owner.equals("dev.shadowsoffire.apotheosis.mobs.ApothMobEvents")) {
            return APOTHEOSIS_ELITE;
        }
        if (owner.equals("dev.shadowsoffire.apotheosis.affix.salvaging.SalvagingMenu")) {
            return APOTHEOSIS_SALVAGE;
        }
        return APOTHEOSIS_OTHER;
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
