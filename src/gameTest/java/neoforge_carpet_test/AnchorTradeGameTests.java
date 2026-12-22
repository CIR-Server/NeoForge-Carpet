package neoforge_carpet_test;

import java.util.List;
import neoforge_carpet.rules.ai.AnchorChunk;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.frog.ShootTongue;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AnchorTradeGameTests {
    @GameTest(template = "hopper_counter", batch = "anchor_trading_floor")
    public static void tradingDepotAtScheduledWork(GameTestHelper test) {
        if (!ModList.get().isLoaded("trading_floor")) {
            test.succeed();
            return;
        }
        depot(test, test.absolutePos(new BlockPos(2, 2, 1)), false);
        test.succeed();
    }

    private static void depot(GameTestHelper test, BlockPos job, boolean anchored) {
        var level = test.getLevel();
        var depot = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("trading_floor:trading_depot"));
        var villager = EntityType.VILLAGER.create(level);
        villager.setPos(job.west().getBottomCenter());
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        villager.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(level.dimension(), job));
        var offer = new MerchantOffer(new ItemCost(Items.WHEAT), Items.EMERALD.getDefaultInstance(), 16, 1, 0f);
        villager.getOffers().clear();
        villager.getOffers().add(offer);
        var state = new MobActivity(MobActivity.Mode.ANCHOR_VILLAGER);
        var neighbor = EntityType.VILLAGER.create(level);
        neighbor.setPos(job.north().getBottomCenter());
        long old = level.getDayTime();
        try {
            level.setBlockAndUpdate(job, Blocks.COMPOSTER.defaultBlockState());
            var poi = level.getPoiManager();
            if (poi.getType(job).isEmpty()) poi.add(job, level.registryAccess()
                    .registryOrThrow(Registries.POINT_OF_INTEREST_TYPE).getHolderOrThrow(PoiTypes.FARMER));
            level.setBlockAndUpdate(job.east(), depot.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
            var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, job.east(), Direction.UP);
            test.assertTrue(inventory != null, "Trading Depot has no item handler");
            if (anchored) {
                level.setDayTime(2500);
                state.skip(villager, level, false);
                test.assertTrue(MobActivity.mode(neighbor) == MobActivity.Mode.ANCHOR_VILLAGER,
                        "Empty depot or piglin barter released villagers");
            }
            for (int t : anchored ? new int[]{5500} : new int[]{2500, 5500, 8500}) {
                test.assertTrue(inventory.insertItem(0, Items.WHEAT.getDefaultInstance(), false).isEmpty(),
                        "Trading Depot rejected wheat at " + t);
                offer.increaseUses();
                level.setDayTime(t - 1);
                villager.tickCount = t - 1;
                state.skip(villager, level, false);
                test.assertTrue(inventory.getStackInSlot(0).is(Items.WHEAT) && offer.getUses() == 1,
                        "Traded or restocked early at " + (t - 1));
                level.setDayTime(t);
                villager.tickCount = t;
                state.skip(villager, level, false);
                test.assertTrue(offer.getUses() == 0, "No restock at " + t);
                // Empty every output, including optional experience nuggets, before the next trade.
                int emeralds = 0;
                for (int slot = inventory.getSlots() - 1; slot > 0; slot--) {
                    var result = inventory.extractItem(slot, 64, false);
                    if (result.is(Items.EMERALD)) emeralds += result.getCount();
                }
                test.assertTrue(inventory.getStackInSlot(0).isEmpty() && emeralds == 1,
                        "Expected one wheat for one emerald at " + t + ", got " + emeralds);
            }
        } finally {
            level.setDayTime(old);
            level.setBlockAndUpdate(job.east(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(job, Blocks.AIR.defaultBlockState());
        }
        if (anchored) {
            test.assertTrue(MobActivity.mode(neighbor) == null && MobActivity.mode(villager) == null,
                    "Successful depot trade did not release villagers");
        }
    }

    @GameTest(template = "hopper_counter", batch = "anchor_trade_ai")
    public static void checkAnchoredMobs(GameTestHelper test) throws Exception {
        if (!ModList.get().isLoaded("ae2")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var chunk = level.getChunkAt(test.absolutePos(new BlockPos(1, 1, 1))).getPos();
        var owner = chunk.getBlockAt(1, 64, 1);
        var service = Class.forName("appeng.server.services.ChunkLoadingService");
        var loader = service.getMethod("getInstance").invoke(null);
        var force = service.getMethod("forceChunk", net.minecraft.server.level.ServerLevel.class, BlockPos.class, ChunkPos.class);
        var release = service.getMethod("releaseChunk", net.minecraft.server.level.ServerLevel.class, BlockPos.class, ChunkPos.class);
        test.assertTrue((boolean) force.invoke(loader, level, owner, chunk), "AE2 test ticket");
        // The arena is already entity-ticking. Replace its vanilla force ticket
        // with AE2 for these synchronous assertions, then restore it before the next tick.
        var rule = CarpetSettings.ae2SpatialAnchorNoSpawning;
        boolean old = rule.value();
        boolean arena = level.setChunkForced(chunk.x, chunk.z, false);
        try {
            rule.applyForSession(true);
            checkMobs(test, chunk);
        } finally {
            rule.applyForSession(old);
            if (arena) level.setChunkForced(chunk.x, chunk.z, true);
            release.invoke(loader, level, owner, chunk);
        }
        test.succeed();
    }

    static void checkVanillaTrade(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var villager = EntityType.VILLAGER.create(level);
        var neighbor = EntityType.VILLAGER.create(level);
        var piglin = EntityType.PIGLIN.create(level);
        for (var mob : List.of(villager, neighbor, piglin)) mob.setPos(pos.getCenter());
        var offer = new MerchantOffer(new ItemCost(Items.WHEAT), Items.EMERALD.getDefaultInstance(), 16, 1, 0f);
        villager.notifyTradeUpdated(Items.EMERALD.getDefaultInstance());
        test.assertTrue(MobActivity.mode(neighbor) == MobActivity.Mode.ANCHOR_VILLAGER, "Trade preview released AI");
        villager.notifyTrade(offer);
        test.assertTrue(MobActivity.mode(villager) == null && MobActivity.mode(neighbor) == null
                && MobActivity.mode(piglin) == MobActivity.Mode.ANCHOR, "Vanilla trade exemption leaked or not applied");
    }

    private static void checkMobs(GameTestHelper test, ChunkPos chunk) {
        var pos = chunk.getBlockAt(3, 64, 7);
        test.assertTrue(neoforge_carpet.rules.compat.ae2.Ae2AnchorSpawning.blocked(test.getLevel(), chunk.toLong()),
                "Overlapping arena tickets");
        checkPassive(test, pos);
        checkVillage(test, pos);
        checkBarter(test, pos);
        if (ModList.get().isLoaded("trading_floor")) depot(test, pos, true);
        var zombie = EntityType.ZOMBIE.create(test.getLevel());
        zombie.setPos(pos.getCenter());
        test.assertTrue(MobActivity.mode(zombie) == MobActivity.Mode.ANCHOR, "Trading released other mobs");
    }

    private static void checkPassive(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var budget = new AnchorChunk();
        test.assertTrue(budget.acquire(0, 1) && !budget.acquire(2399, 2) && budget.acquire(2400, 2),
                "Two minute path search boundary");
        class ProbePig extends Pig {
            int updates;
            ProbePig() { super(EntityType.PIG, level); }
            @Override protected void customServerAiStep() { updates++; }
        }
        var a = new ProbePig();
        var b = new ProbePig();
        var floor = BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(7, -1, 1));
        var rule = CarpetSettings.passiveMobOptimization;
        boolean old = rule.value();
        try {
            rule.applyForSession(true);
            for (var block : floor) level.setBlockAndUpdate(block, Blocks.STONE.defaultBlockState());
            for (var pig : List.of(a, b)) {
                pig.setPos(pos.getBottomCenter());
                pig.setOnGround(true);
                test.assertTrue(MobActivity.mode(pig) == null, "Ordinary passive AI should run");
            }
            test.assertTrue(a.getNavigation().createPath(pos.east(5), 0) != null, "First path request denied");
            test.assertTrue(a.getNavigation().createPath(pos.east(6), 0) == null
                    && b.getNavigation().createPath(pos.east(5), 0) == null, "Path budget not shared");
            var frog = EntityType.FROG.create(level);
            frog.setPos(pos.getBottomCenter());
            frog.setOnGround(true);
            var cube = EntityType.MAGMA_CUBE.create(level);
            cube.setSize(1, false);
            cube.setPos(pos.east().getBottomCenter());
            frog.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, cube);
            var tongue = new ShootTongue(SoundEvents.FROG_TONGUE, SoundEvents.FROG_EAT);
            test.assertTrue(tongue.tryStart(level, frog, level.getGameTime())
                    && frog.getNavigation().createPath(pos.east(6), 0) == null, "Tongue check or frog path cooldown");
            b.aiStep();
            test.assertTrue(b.updates == 1, "Path restriction suppressed non-path AI");
            var anchor = CarpetSettings.ae2SpatialAnchorNoSpawning;
            anchor.applyForSession(false);
            try {
                b.setOnGround(true);
                test.assertTrue(b.getNavigation().createPath(pos.east(5), 0) != null, "Disabled path restriction");
            } finally {
                anchor.applyForSession(true);
            }
        } finally {
            rule.applyForSession(old);
            for (var block : floor) level.setBlockAndUpdate(block, Blocks.AIR.defaultBlockState());
        }
    }

    private static void checkVillage(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        class Stuck extends Villager {
            int paths;
            Stuck() {
                super(EntityType.VILLAGER, level);
                navigation = new GroundPathNavigation(this, level) {
                    @Override public Path createPath(BlockPos target, int reach) { paths++; return null; }
                };
            }
        }
        var v = new Stuck();
        v.setPos(pos.getCenter());
        v.getBrain().setMemory(MemoryModuleType.MEETING_POINT, GlobalPos.of(level.dimension(), pos.east(5)));
        v.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), pos.east(6)));
        var state = new MobActivity(MobActivity.Mode.ANCHOR_VILLAGER);
        long old = level.getDayTime();
        try {
            for (int t : new int[]{9200, 9240, 12000, 13000, 33200}) {
                v.tickCount = t;
                level.setDayTime(t);
                test.assertTrue(state.skip(v, level, false) && v.paths == 1, "Retried failed path at " + t + ": " + v.paths);
            }
            var other = EntityType.VILLAGER.create(level);
            other.setPos(pos.north().getCenter());
            v.getInventory().addItem(Items.BREAD.getDefaultInstance().copyWithCount(4));
            other.getInventory().addItem(Items.BREAD.getDefaultInstance().copyWithCount(4));
            level.addFreshEntity(other);
            try {
                v.tickCount += Math.floorMod(-v.tickCount - v.getId(), 40);
                test.assertTrue(v.canBreed() && other.canBreed() && v.hasLineOfSight(other)
                        && level.getEntity(other.getId()) == other, "Invisible or unwilling breeding fixture");
                test.assertTrue(state.skip(v, level, false), "Food interrupted the meeting phase");
                level.setDayTime(1000);
                test.assertTrue(!state.skip(v, level, false), "Willing pair never starts breeding");
                v.tickCount += 200;
                v.getBrain().setMemory(MemoryModuleType.BREED_TARGET, other);
                test.assertTrue(!state.skip(v, level, false), "Existing breeding task interrupted");
            } finally {
                other.discard();
            }
        } finally {
            level.setDayTime(old);
        }
    }

    private static void checkBarter(GameTestHelper test, BlockPos pos) {
        var level = test.getLevel();
        var first = new Piglin(EntityType.PIGLIN, level);
        var second = new Piglin(EntityType.PIGLIN, level);
        for (var piglin : List.of(first, second)) {
            piglin.setImmuneToZombification(true);
            piglin.setBaby(false);
            piglin.setCanPickUpLoot(true);
            piglin.setNoGravity(true);
            piglin.setPos(pos.getCenter());
            test.assertTrue(MobActivity.mode(piglin) == MobActivity.Mode.ANCHOR, "Idle piglin exemption");
        }
        first.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, Items.GOLDEN_HELMET.getDefaultInstance());
        first.getBrain().setMemoryWithExpiry(MemoryModuleType.ADMIRING_ITEM, true, 2);
        for (int i = 0; i < 10; i++) {
            first.tickCount++;
            first.aiStep();
        }
        test.assertTrue(first.getOffhandItem().isEmpty() && MobActivity.mode(second) == MobActivity.Mode.ANCHOR,
                "Admiring non-currency stalled or counted as barter");
        first.setPos(pos.getCenter());
        var ingot = new ItemEntity(level, first.getX(), first.getY(), first.getZ(), Items.GOLD_INGOT.getDefaultInstance());
        ingot.setNoPickUpDelay();
        level.addFreshEntity(ingot);
        try {
            first.aiStep();
            test.assertTrue(first.getOffhandItem().isPiglinCurrency(), "Frozen piglin missed ingot");
            test.assertTrue(MobActivity.mode(second) == MobActivity.Mode.ANCHOR, "Barter granted before completion");
            for (int i = 0; i < 135 && !first.getOffhandItem().isEmpty(); i++) {
                first.tickCount++;
                first.aiStep();
            }
            test.assertTrue(first.getOffhandItem().isEmpty() && MobActivity.mode(second) == null,
                    "Barter did not finish or did not release the other piglin");
        } finally {
            ingot.discard();
        }
    }
}
