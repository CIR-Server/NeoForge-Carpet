package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.rules.medium.MediumRulesSpawn;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MobActivityGameTests {
    @GameTest(template = "hopper_counter", batch = "mob_idle")
    public static void actualAiTicksAndDamage(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 3, 1));
        var passive = CarpetSettings.passiveMobOptimization;
        var hostile = CarpetSettings.hostileMobOptimization;
        boolean p = passive.value(), h = hostile.value();
        class CountPig extends Pig {
            int calls;
            CountPig() { super(EntityType.PIG, level); }
            @Override protected void customServerAiStep() { calls++; }
        }
        class CountZombie extends Zombie {
            int calls;
            CountZombie() { super(level); }
            @Override protected void customServerAiStep() { calls++; }
        }
        var pig = new CountPig();
        var zombie = new CountZombie();
        var fake = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AiBot"));
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "AiTester"),
                ClientInformation.createDefault());
        pig.setPos(pos.getCenter());
        zombie.setPos(pos.getCenter());
        pig.setNoGravity(true);
        zombie.setNoGravity(true);
        fake.setPos(pos.getCenter());
        try {
            passive.applyForSession(true);
            hostile.applyForSession(true);
            level.players().add(fake);
            for (int i = 1; i <= 100; i++) {
                pig.tickCount = i;
                pig.aiStep();
            }
            test.assertTrue(pig.calls == 20 && pig.getNoActionTime() == 100, "Passive AI duty cycle or despawn time "
                    + pig.calls + "/" + pig.getNoActionTime() + "/" + pig.getHealth() + "/" + pig.position());
            level.players().remove(fake);
            player.setPos(pos.offset(16, 0, 16).getCenter());
            level.players().add(player);
            test.assertTrue(MobActivity.playerInChunks(level, pig.chunkPosition(), true), "Diagonal chunk did not wake mob");
            player.setPos(pos.offset(32, 0, 0).getCenter());
            test.assertTrue(!MobActivity.playerInChunks(level, pig.chunkPosition(), true), "Two chunks away counted");
            level.players().remove(player);
            zombie.tickCount = 100;
            zombie.aiStep();
            zombie.tickCount++;
            zombie.setZza(1);
            zombie.aiStep();
            test.assertTrue(zombie.calls == 1 && zombie.zza == 0 && !zombie.isNoAi(), "100-tick spawn window");
            zombie.hurt(level.damageSources().cactus(), 1);
            zombie.tickCount++;
            zombie.aiStep();
            test.assertTrue(zombie.calls == 1, "Environmental damage woke hostile AI");
            zombie.invulnerableTime = 0;
            zombie.hurt(level.damageSources().mobAttack(pig), 2);
            zombie.tickCount++;
            zombie.aiStep();
            test.assertTrue(zombie.calls == 2, "Attack failed to wake actual AI");
            player.setPos(zombie.position().add(64, 0, 0));
            level.players().add(player);
            zombie.tickCount = 300;
            zombie.aiStep();
            test.assertTrue(zombie.calls == 3, "64 block wake boundary");
            level.players().remove(player);
            hostile.applyForSession(false);
            zombie.tickCount++;
            zombie.aiStep();
            test.assertTrue(zombie.calls == 4, "Turning rule off left AI sleeping");
        } finally {
            level.players().remove(player);
            level.players().remove(fake);
            passive.applyForSession(p);
            hostile.applyForSession(h);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "mob_interactions")
    public static void targetsAndBlocks(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 3, 1));
        Mob sheep = EntityType.SHEEP.create(level);
        Mob bee = EntityType.BEE.create(level);
        Mob zombie = EntityType.ZOMBIE.create(level);
        for (Mob m : new Mob[]{sheep, bee, zombie}) {
            m.setPos(pos.getBottomCenter());
            m.tickCount = 200;
        }
        level.setBlockAndUpdate(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        test.assertTrue(!idle(sheep), "Grass was ignored");
        level.setBlockAndUpdate(pos, Blocks.DANDELION.defaultBlockState());
        long old = level.getDayTime();
        try {
            level.setDayTime(4000);
            level.updateSkyBrightness();
            test.assertTrue(!idle(bee), "Nearby flower missed");
        } finally {
            level.setDayTime(old);
            level.updateSkyBrightness();
        }
        level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos.above(2), Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(pos, Blocks.TURTLE_EGG.defaultBlockState());
        var state = new MobActivity(MobActivity.Mode.HOSTILE);
        test.assertTrue(!state.skip(zombie, level, false), "Exposed turtle egg missed " + level.getBlockState(pos)
                + " " + level.getBlockState(pos.above()) + " " + level.getBlockState(pos.above(2))
                + " " + zombie.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD));
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        zombie.tickCount += 11;
        test.assertTrue(state.skip(zombie, level, false), "Removed egg kept AI awake");
        checkPair(test, pos, EntityType.ZOMBIE, EntityType.SNOW_GOLEM);
        checkPair(test, pos, EntityType.ZOMBIE, EntityType.IRON_GOLEM);
        checkPair(test, pos, EntityType.ZOMBIE, EntityType.VILLAGER);
        checkPair(test, pos, EntityType.SNOW_GOLEM, EntityType.ZOMBIE);
        checkPair(test, pos, EntityType.ENDERMAN, EntityType.ENDERMITE);
        checkPair(test, pos, EntityType.FROG, EntityType.MAGMA_CUBE);
        checkPair(test, pos, EntityType.FROG, EntityType.SLIME);
        var frog = EntityType.FROG.create(level);
        frog.setPos(pos.getCenter());
        var cube = EntityType.MAGMA_CUBE.create(level);
        cube.setSize(2, true);
        cube.setPos(pos.east().getCenter());
        level.addFreshEntity(cube);
        try {
            test.assertTrue(idle(frog), "large cube counted as edible");
            cube.setSize(1, true);
            test.assertTrue(!idle(frog), "size change did not wake seated frog");
            cube.setPos(pos.above(32).getCenter());
            test.assertTrue(idle(frog), "distant prey still counted");
            cube.setPos(pos.east().getCenter());
            test.assertTrue(!idle(frog), "returning prey missed");
        } finally {
            cube.discard();
        }
        test.assertTrue(idle(frog), "removed prey still counted");
        test.succeed();
    }

    private static boolean idle(Mob mob) {
        return new MobActivity(MobActivity.Mode.SEAT).skip(mob, (net.minecraft.server.level.ServerLevel) mob.level(), false);
    }

    private static void checkPair(GameTestHelper test, BlockPos pos, EntityType<? extends Mob> type, EntityType<? extends Mob> target) {
        var level = test.getLevel();
        Mob mob = type.create(level), other = target.create(level);
        mob.setPos(pos.getCenter());
        other.setPos(pos.east().getCenter());
        if (other instanceof net.minecraft.world.entity.monster.Slime slime) slime.setSize(1, true);
        level.addFreshEntity(other);
        try {
            test.assertTrue(!idle(mob), "Missed interaction " + type + " / " + target);
        } finally {
            other.discard();
        }
    }

    @GameTest(template = "hopper_counter", batch = "mob_villager_schedule")
    public static void restockOnlyAtWork(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 2, 1));
        var villager = EntityType.VILLAGER.create(level);
        villager.setPos(pos.west().getBottomCenter());
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        level.setBlockAndUpdate(pos, Blocks.COMPOSTER.defaultBlockState());
        var poi = level.getPoiManager();
        if (poi.getType(pos).isEmpty()) poi.add(pos, level.registryAccess().registryOrThrow(
                net.minecraft.core.registries.Registries.POINT_OF_INTEREST_TYPE)
                .getHolderOrThrow(net.minecraft.world.entity.ai.village.poi.PoiTypes.FARMER));
        villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), pos));
        var offer = new MerchantOffer(new ItemCost(Items.WHEAT), Items.EMERALD.getDefaultInstance(), 1, 1, 0f);
        villager.getOffers().add(offer);
        var state = new MobActivity(MobActivity.Mode.PASSIVE);
        long old = level.getDayTime();
        try {
            for (int t : new int[]{2500, 5500, 8500}) {
                offer.increaseUses();
                villager.tickCount = t;
                level.setDayTime(t);
                state.skip(villager, level, false);
                test.assertTrue(offer.getUses() == 0, "No restock at " + t);
                offer.increaseUses();
                state.skip(villager, level, false);
                test.assertTrue(offer.getUses() > 0, "Restocked twice while clock frozen");
                offer.resetUses();
            }
            offer.increaseUses();
            level.setDayTime(26500);
            villager.setPos(pos.west(5).getCenter());
            state.skip(villager, level, false);
            test.assertTrue(offer.getUses() > 0, "Remote restock");
        } finally {
            level.setDayTime(old);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "mob_trader_party")
    public static void merchantApproachExpires(GameTestHelper test) {
        var level = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2, 3, 1));
        var trader = EntityType.WANDERING_TRADER.create(level);
        var llama = EntityType.TRADER_LLAMA.create(level);
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "TradeTest"),
                ClientInformation.createDefault());
        var rule = CarpetSettings.passiveMobOptimization;
        boolean previous = rule.value();
        try {
            rule.applyForSession(true);
            trader.setPos(pos.getCenter());
            llama.setPos(pos.getCenter());
            llama.setLeashedTo(trader, false);
            trader.setNoGravity(true);
            trader.setDespawnDelay(1200);
            player.setPos(pos.east(45).getCenter());
            level.players().add(player);
            trader.tickCount = 1;
            trader.aiStep();
            var first = new net.minecraft.nbt.CompoundTag();
            trader.addAdditionalSaveData(first);
            test.assertTrue(first.contains("wander_target"), "No initial player approach");
            player.setPos(pos.west(45).getCenter());
            trader.tickCount = 600;
            trader.aiStep();
            var end = new net.minecraft.nbt.CompoundTag();
            trader.addAdditionalSaveData(end);
            test.assertTrue(first.get("wander_target").equals(end.get("wander_target")), "Retargeted player");
            trader.tickCount = 601;
            trader.aiStep();
            end = new net.minecraft.nbt.CompoundTag();
            trader.addAdditionalSaveData(end);
            test.assertTrue(!end.contains("wander_target") && trader.getDespawnDelay() == 1197, "Trader timeout/despawn");
            var state = new MobActivity(MobActivity.Mode.PASSIVE);
            int active = 0;
            for (int i = 601; i <= 650; i++) {
                llama.tickCount = i;
                if (!state.skip(llama, level, false)) active++;
            }
            test.assertTrue(active == 10, "Llama did not follow passive schedule " + active);
        } finally {
            level.players().remove(player);
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "mob_structure_guard")
    public static void disabledStructureQueries(GameTestHelper test) {
        var husk = CarpetSettings.huskSpawningInTemples;
        var end = CarpetSettings.shulkerSpawningInEndCities;
        var piglin = CarpetSettings.piglinsSpawningInBastions;
        boolean h = husk.value(), e = end.value(), p = piglin.value();
        try {
            husk.applyForSession(false);
            end.applyForSession(false);
            piglin.applyForSession(false);
            test.assertTrue(!MediumRulesSpawn.hasStructureOverrides(MobCategory.MONSTER), "Disabled override queried structures");
            for (var rule : java.util.List.of(husk, end, piglin)) {
                rule.applyForSession(true);
                test.assertTrue(MediumRulesSpawn.hasStructureOverrides(MobCategory.MONSTER)
                        && !MediumRulesSpawn.hasStructureOverrides(MobCategory.CREATURE), "Incorrect spawn category");
                rule.applyForSession(false);
            }
        } finally {
            husk.applyForSession(h);
            end.applyForSession(e);
            piglin.applyForSession(p);
        }
        test.succeed();
    }
}
