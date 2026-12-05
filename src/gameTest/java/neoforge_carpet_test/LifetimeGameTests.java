package neoforge_carpet_test;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.lifetime.LifetimePresentation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WitherSkullBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LifetimeGameTests {
    @GameTest(template = "hopper_counter", batch = "lifetime_vanilla")
    public static void observesOnlyTheCurrentLifetimeSession(GameTestHelper test) {
        LifetimeTracker.clear(test.getLevel().getServer());
        var console = new TestConsole(test);
        test.assertTrue(console.run("lifetime tracking").contains("No lifetime session"), "Lifetime ran before start");
        Vec3 position = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 2)));
        ItemEntity existing = drop(test, position, new ItemStack(Items.PAPER));
        test.assertTrue(console.run("lifetime tracking start").contains("started"), "Could not start Lifetime");
        try {
            existing.discard();

            ItemEntity taken = drop(test, position, new ItemStack(Items.IRON_INGOT, 2));
            var target = new SimpleContainer(1);
            test.assertTrue(HopperBlockEntity.addItem(target, taken) && taken.isRemoved()
                    && target.getItem(0).getCount() == 2, "The hopper did not take the tracked item");

            ItemEntity pickedUp = drop(test, position, new ItemStack(Items.GOLD_INGOT));
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            pickedUp.playerTouch(player);
            test.assertTrue(pickedUp.isRemoved(), "The player did not take the tracked item");

            ItemEntity expired = drop(test, position, new ItemStack(Items.CLAY_BALL));
            expired.lifespan = 1;
            expired.tick();
            test.assertTrue(expired.isRemoved(), "The tracked item did not expire");

            ItemEntity unloaded = drop(test, position, new ItemStack(Items.COAL));
            unloaded.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            drop(test, position, new ItemStack(Items.CHARCOAL)).discard();

            var zombie = EntityType.ZOMBIE.create(test.getLevel());
            zombie.setPos(position);
            test.assertTrue(test.getLevel().addFreshEntity(zombie), "The test mob did not spawn");
            zombie.remove(Entity.RemovalReason.KILLED);
            test.assertTrue(console.run("lifetime minecraft:zombie removal").contains("death ×1"),
                    "The mob's removal was not tracked");

            String iron = console.run("lifetime minecraft:item minecraft:iron_ingot removal realtime");
            test.assertTrue(iron.contains("started 1 · ended 1 · unfinished 0")
                    && iron.contains("hopper collection ×1") && !iron.contains("player pickup"),
                    "The item ID report mixed iron ingots with other drop types");
            String gold = console.run("lifetime item gold_ingot removal");
            test.assertTrue(gold.contains("started 1 · ended 1 · unfinished 0") && gold.contains("player pickup ×1"),
                    "The short item ID command did not report gold's pickup");
            test.assertTrue(console.run("lifetime minecraft:item minecraft:not_a_real_item").contains("Unknown item ID"),
                    "The lifetime command accepted an invalid item ID");
            String report = console.run("lifetime minecraft:item removal");
            test.assertTrue(report.contains("started 5 · ended 5 · unfinished 0")
                    && report.contains("hopper collection ×1") && report.contains("player pickup ×1")
                    && report.contains("item expired ×1") && report.contains("unload (observation ended) ×1")
                    && report.contains("other discard ×1"), "Unexpected item removal report " + report);
            test.assertTrue(console.run("lifetime minecraft:item life_time").contains("(4 samples)"),
                    "A chunk unload was counted as a completed lifetime");

            console.run("lifetime tracking stop");
            drop(test, position, new ItemStack(Items.PAPER)).discard();
            String stopped = console.run("lifetime minecraft:item realtime");
            test.assertTrue(stopped.contains("real time") && stopped.contains("started 5 · ended 5"),
                    "A stopped session accepted new events");
            console.run("lifetime tracking restart");
            test.assertTrue(console.run("lifetime").contains("No observed entities"), "Restart kept past observations");
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_damage")
    public static void lifetimeReportsLethalItemCausesAndColors(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var pos = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 2)));
        var console = new TestConsole(test);
        console.run("lifetime tracking restart");
        try {
            var damage = level.damageSources();
            drop(test, pos, new ItemStack(Items.STICK)).hurt(damage.explosion(null, null), 10);
            var star = drop(test, pos, new ItemStack(Items.NETHER_STAR));
            star.hurt(damage.explosion(null, null), 10);
            test.assertTrue(!star.isRemoved(), "Explosion destroyed an explosion-resistant item");
            star.hurt(damage.cactus(), 4.5f);
            drop(test, pos, new ItemStack(Items.PAPER)).hurt(damage.onFire(), 10);
            drop(test, pos, new ItemStack(Items.LEATHER)).hurt(damage.lava(), 10);
            var fallen = drop(test, pos, new ItemStack(Items.ARROW));
            var belowWorld = Entity.class.getDeclaredMethod("onBelowWorld");
            belowWorld.setAccessible(true);
            belowWorld.invoke(fallen);
            var cleaned = drop(test, pos, new ItemStack(Items.STRING));
            cleaned.addTag("lifetime_test_cleanup");
            console.run("kill @e[type=item,tag=lifetime_test_cleanup]");

            test.assertTrue(console.run("lifetime item stick removal").contains("explosion destroyed item ×1")
                            && console.hasColor("explosion destroyed item", 0xFF5555),
                    "Explosion report did not render in red");
            test.assertTrue(console.run("lifetime item nether_star removal").contains("cactus destroyed item ×1")
                            && console.hasColor("cactus destroyed item", 0x55FF55),
                    "Lethal cactus damage was not classified or rendered in green");
            test.assertTrue(console.run("lifetime item paper removal").contains("fire destroyed item ×1"),
                    "The vanilla on-fire damage type was not attributed to fire");
            test.assertTrue(console.run("lifetime item leather removal").contains("lava destroyed item ×1"),
                    "Lava damage was not attributed to lava");
            test.assertTrue(console.run("lifetime item arrow removal").contains("void destroyed item ×1"),
                    "Falling out of the world did not register a void removal");
            test.assertTrue(console.run("lifetime item string removal").contains("command cleanup ×1"),
                    "The vanilla kill command did not register a cleanup removal");

            Block.popResource(level, test.absolutePos(new BlockPos(3, 2, 2)), new ItemStack(Items.COPPER_INGOT));
            test.assertTrue(console.run("lifetime item copper_ingot spawning").contains("block drop ×1")
                            && console.hasColor("block drop", 0xD1E6F0),
                    "A generated item did not receive its source color");
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_advanced")
    public static void lifetimeFiltersRecordsAndDisplays(GameTestHelper test) throws IOException {
        var level = test.getLevel();
        var server = level.getServer();
        var console = new TestConsole(test);
        var pos = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 2)));
        boolean mobcap = CarpetSettings.lifeTimeTrackerConsidersMobcap.value();
        console.run("lifetime filter global set @e[type=minecraft:item,tag=tracked]");
        console.run("lifetime filter minecraft:item set @e[tag=keep]");
        console.run("lifetime tracking restart");
        try {
            test.assertTrue(console.run("lifetime filter global").contains("@e[type=minecraft:item,tag=tracked]"),
                    "The selector did not survive restarting Lifetime");
            test.assertTrue(console.run("lifetime filter global set @e[limit=1]").contains("without a result limit"),
                    "The filter silently accepted a result limit");
            console.run("lifetime recorder enable");
            var item = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(Items.AMETHYST_SHARD));
            item.addTag("tracked");
            item.addTag("keep");
            level.addFreshEntity(item);
            item.hurt(level.damageSources().cactus(), 10);
            var ignored = new ItemEntity(level, pos.x, pos.y, pos.z, new ItemStack(Items.AMETHYST_SHARD));
            ignored.addTag("tracked");
            level.addFreshEntity(ignored);
            ignored.discard();
            test.assertTrue(console.run("lifetime item amethyst_shard removal").contains("started 1 · ended 1"),
                    "Global and entity selectors did not combine on entry");
            test.assertTrue(MetricsHud.kindByName("lifetime").isHud()
                            && LifetimePresentation.tabFooter(level, CarpetLanguage.byCode("en_us")).getString()
                                    .contains("cactus destroyed item ×1"),
                    "The Lifetime Tab footer omitted the latest item removal");

            test.assertTrue(console.run("lifetime recorder disable").contains("Saved Lifetime CSV"),
                    "The recorder did not close and return its path");
            var directory = server.getWorldPath(LevelResource.ROOT).resolve("neoforge_carpet").resolve("lifetime");
            try (var files = Files.list(directory)) {
                var output = Files.readAllLines(files.filter(file -> file.toString().endsWith(".csv")).findFirst().orElseThrow());
                test.assertTrue(output.size() == 3 && output.get(1).startsWith("spawn,")
                                && output.get(2).contains(",minecraft:item,minecraft:amethyst_shard,")
                                && output.get(2).contains(",cactus,"),
                        "The CSV omitted an event or recorded a filtered item");
            }

            console.run("lifetime filter global clear");
            console.run("lifetime filter minecraft:item clear");
            console.run("carpet lifeTimeTrackerConsidersMobcap true");
            console.run("lifetime tracking restart");
            var persistent = EntityType.ZOMBIE.create(level);
            persistent.setPersistenceRequired();
            persistent.setPos(pos);
            level.addFreshEntity(persistent);
            var ordinary = EntityType.ZOMBIE.create(level);
            ordinary.setPos(pos);
            level.addFreshEntity(ordinary);
            persistent.discard();
            ordinary.discard();
            test.assertTrue(console.run("lifetime minecraft:zombie").contains("started 1 · ended 1"),
                    "Counting only mobs that contribute to mobcaps did not exclude persistent mobs");
        } finally {
            console.run("lifetime filter global clear");
            console.run("lifetime filter minecraft:item clear");
            console.run("lifetime tracking stop");
            CarpetSettings.lifeTimeTrackerConsidersMobcap.applyForSession(mobcap);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_create", timeoutTicks = 100)
    public static void reportsCreateItemIntakeAndDestruction(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        BlockPos first = test.absolutePos(new BlockPos(2, 2, 2));
        BlockPos last = first.east(3);
        var shaft = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "shaft"));
        var shaftState = shaft.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        level.setBlockAndUpdate(first, shaftState);
        level.setBlockAndUpdate(last, shaftState);
        Class.forName("com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem")
                .getMethod("createBelts", Level.class, BlockPos.class, BlockPos.class).invoke(null, level, first, last);

        BlockPos funnelPos = test.absolutePos(new BlockPos(9, 2, 2));
        BlockPos chestPos = funnelPos.west();
        level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
        var funnel = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "andesite_funnel"));
        var extracting = (BooleanProperty) funnel.getStateDefinition().getProperty("extracting");
        var funnelState = funnel.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST)
                .setValue(extracting, false);
        level.setBlockAndUpdate(funnelPos, funnelState);
        BlockPos partialFunnel = funnelPos.east(4);
        level.setBlockAndUpdate(partialFunnel.west(), Blocks.CHEST.defaultBlockState());
        level.setBlockAndUpdate(partialFunnel, funnelState);

        test.runAfterDelay(12, () -> verifyCreateDestinations(test, first, last, funnelPos, partialFunnel));
    }

    private static void verifyCreateDestinations(GameTestHelper test, BlockPos first, BlockPos last, BlockPos funnelPos,
                                                  BlockPos partialFunnel) {
        var level = test.getLevel();
        var console = new TestConsole(test);
        console.run("lifetime tracking restart");
        try {
            for (BlockPos pos : BlockPos.betweenClosed(first, last)) {
                var segment = level.getBlockEntity(pos);
                test.assertTrue(segment != null, "Create did not build a belt segment");
                segment.getClass().getMethod("setSpeed", float.class).invoke(segment, 32.0F);
            }
            BlockPos belt = first.east();
            ItemEntity onBelt = drop(test, Vec3.atCenterOf(belt).add(0, 0.3125, 0), new ItemStack(Items.BRICK));
            level.getBlockState(belt).entityInside(level, belt, onBelt);
            test.assertTrue(onBelt.isRemoved(), "Create's belt did not accept the dropped item");

            ItemEntity atFunnel = drop(test, Vec3.atCenterOf(funnelPos).add(0.25, -0.25, 0),
                    new ItemStack(Items.COPPER_INGOT, 2));
            level.getBlockState(funnelPos).entityInside(level, funnelPos, atFunnel);
            var chest = (net.minecraft.world.Container) level.getBlockEntity(funnelPos.west());
            test.assertTrue(atFunnel.isRemoved() && chest.countItem(Items.COPPER_INGOT) == 2,
                    "Create's funnel did not transfer the item into the chest");

            var almostFull = (net.minecraft.world.Container) level.getBlockEntity(partialFunnel.west());
            for (int slot = 0; slot < almostFull.getContainerSize(); slot++) {
                almostFull.setItem(slot, new ItemStack(Items.COPPER_INGOT, slot == 0 ? 63 : 64));
            }
            ItemEntity remainder = drop(test, Vec3.atCenterOf(partialFunnel).add(0.25, -0.25, 0),
                    new ItemStack(Items.COPPER_INGOT, 2));
            level.getBlockState(partialFunnel).entityInside(level, partialFunnel, remainder);
            test.assertTrue(!remainder.isRemoved() && remainder.getItem().getCount() == 1
                    && almostFull.getItem(0).getCount() == 64, "Create's funnel did not leave a tracked remainder");

            Vec3 fanSpot = Vec3.atCenterOf(test.absolutePos(new BlockPos(15, 2, 2)));
            ItemEntity paper = drop(test, fanSpot, new ItemStack(Items.PAPER));
            ItemEntity iron = drop(test, fanSpot, new ItemStack(Items.RAW_IRON));
            blast(test, paper);
            blast(test, iron);
            test.assertTrue(paper.isRemoved(), "Create's blasting did not destroy the paper");
            test.assertTrue(!iron.isRemoved() && iron.getItem().is(Items.IRON_INGOT),
                    "A successful transformation should keep the existing item entity");

            String report = console.run("lifetime minecraft:item removal");
            String fanProcessing = "Create fan airflow conversion (bulk processing)";
            test.assertTrue(report.contains("started 6 · ended 4 · unfinished 2")
                    && report.contains("Create belt intake ×1") && report.contains("Create funnel intake ×1")
                    && report.contains(fanProcessing + " ×2"),
                    "Unexpected Create compatibility report " + report);
            assertSource(test, console, "minecraft:item minecraft:raw_iron removal", fanProcessing + " ×1");
            assertSource(test, console, "minecraft:item minecraft:iron_ingot spawning", "Create fan processing output ×1");
            iron.discard();
            remainder.discard();
            verifyCreateOutputs(test, console, first, funnelPos, chest);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not exercise Create 6.0.10's item transport and processing", error);
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_create_crusher")
    public static void reportsCrushingWheelOutcomes(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var position = test.absolutePos(new BlockPos(3, 2, 2));
        var controller = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "crushing_wheel_controller"));
        level.setBlockAndUpdate(position, controller.defaultBlockState());
        var crusher = level.getBlockEntity(position);
        test.assertTrue(crusher != null, "Missing Create crushing wheel controller");
        var intake = crusher.getClass().getDeclaredMethod("intakeItem", ItemEntity.class);
        var apply = crusher.getClass().getDeclaredMethod("applyRecipe");
        var inventory = (IItemHandler) crusher.getClass().getField("inventory").get(crusher);
        intake.setAccessible(true);
        apply.setAccessible(true);

        var console = new TestConsole(test);
        console.run("lifetime tracking restart");
        try {
            ItemEntity noRecipeItem = drop(test, Vec3.atCenterOf(position), new ItemStack(Items.WRITABLE_BOOK));
            intake.invoke(crusher, noRecipeItem);
            String pending = console.run("lifetime minecraft:item removal");
            test.assertTrue(noRecipeItem.isRemoved() && pending.contains("Create crushing wheel intake ×1")
                    && !pending.contains("destroyed item without a recipe"), "Crusher intake was not recorded at discard");
            apply.invoke(crusher);
            String noRecipe = console.run("lifetime minecraft:item removal");
            test.assertTrue(inventory.getStackInSlot(0).isEmpty() && noRecipe.contains("destroyed item without a recipe ×1")
                    && !noRecipe.contains("Create crushing wheel intake"), "No-recipe destruction did not replace the intake cause");

            ItemEntity obsidian = drop(test, Vec3.atCenterOf(position), new ItemStack(Items.OBSIDIAN));
            intake.invoke(crusher, obsidian);
            apply.invoke(crusher);
            String withRecipe = console.run("lifetime minecraft:item removal");
            test.assertTrue(!inventory.getStackInSlot(1).isEmpty() && withRecipe.contains("Create crushing wheel intake ×1")
                    && withRecipe.contains("destroyed item without a recipe ×1"), "A valid crusher recipe was counted as destruction");
            assertSource(test, console, "minecraft:item minecraft:writable_book removal", "destroyed item without a recipe ×1");
            Object processed = crusher.getClass().getField("inventory").get(crusher);
            crusher.getClass().getField("crushingspeed").setFloat(crusher, 16);
            processed.getClass().getField("appliedRecipe").setBoolean(processed, true);
            processed.getClass().getField("remainingTime").setFloat(processed, 0);
            crusher.getClass().getMethod("tick").invoke(crusher);
            assertSource(test, console, "minecraft:item spawning", "Create crushing wheel output");
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_vanilla_output")
    public static void reportsVanillaDropSourcesByItem(GameTestHelper test) throws ReflectiveOperationException {
        var console = new TestConsole(test);
        var level = test.getLevel();
        BlockPos position = test.absolutePos(new BlockPos(3, 2, 2));
        console.run("lifetime tracking restart");
        try {
            level.setBlockAndUpdate(position, Blocks.DIRT.defaultBlockState());
            test.assertTrue(level.destroyBlock(position, true), "The test block was not broken");
            Containers.dropItemStack(level, position.getX(), position.getY(), position.getZ(),
                    new ItemStack(Items.MAGENTA_SHULKER_BOX));
            console.run("summon minecraft:item ~ ~1 ~ {Item:{id:\"minecraft:iron_ingot\",count:1}}");
            var zombie = test.spawn(EntityType.ZOMBIE, 3, 2, 3);
            if (ModList.get().isLoaded("infernalmobs")) {
                // The ordinary-loot fixture must also work when the optional mod rolls an elite.
                Class.forName("atomicstryker.infernalmobs.common.InfernalMobsCore")
                        .getMethod("removeEntFromElites", LivingEntity.class).invoke(null, zombie);
            }
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            zombie.setDropChance(EquipmentSlot.HEAD, 2.0F);
            var killer = test.makeMockPlayer(GameType.SURVIVAL);
            zombie.hurt(level.damageSources().playerAttack(killer), 1000.0F);
            test.assertTrue(zombie.isDeadOrDying(), "The vanilla loot fixture did not reach its death event");
            assertSource(test, console, "minecraft:item minecraft:dirt spawning", "block break drop ×1");
            assertSource(test, console, "minecraft:item minecraft:iron_helmet spawning", "mob loot ×1");
            assertSource(test, console, "minecraft:item minecraft:magenta_shulker_box spawning", "container contents spilled ×1");
            assertSource(test, console, "minecraft:item minecraft:iron_ingot spawning", "summon command ×1");
            String total = console.run("lifetime minecraft:item spawning");
            test.assertTrue(!total.contains("unspecified entry"), total);
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_infernal_loot")
    public static void attributesInfernalBonusLoot(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("infernalmobs")) {
            test.succeed();
            return;
        }
        var console = new TestConsole(test);
        var mob = test.spawn(EntityType.SILVERFISH, 3, 2, 2);
        var coreType = Class.forName("atomicstryker.infernalmobs.common.InfernalMobsCore");
        Object core = coreType.getMethod("instance").invoke(null);
        var removeElite = coreType.getMethod("removeEntFromElites", LivingEntity.class);
        // The mod can make the mob an elite while it spawns, before the fixture assigns its modifier.
        removeElite.invoke(null, mob);
        coreType.getMethod("addEntityModifiersByString", LivingEntity.class, String.class).invoke(core, mob, "Fiery");
        test.assertTrue(coreType.getMethod("getMobModifiers", LivingEntity.class).invoke(null, mob) != null,
                "The fixture did not become an Infernal Mobs elite");
        try {
            console.run("lifetime tracking restart");
            var killer = test.makeMockPlayer(GameType.SURVIVAL);
            mob.hurt(test.getLevel().damageSources().playerAttack(killer), 1000.0F);
            test.assertTrue(mob.isDeadOrDying(), "The elite did not reach its death loot event");
            String items = console.run("lifetime minecraft:item spawning");
            test.assertTrue(items.contains("mob loot ×1") && !items.contains("unspecified entry"),
                    "Infernal Mobs bonus items were not classified as loot: " + items);
            assertSource(test, console, "minecraft:experience_orb spawning", "mob loot");
        } finally {
            removeElite.invoke(null, mob);
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    private static void verifyCreateOutputs(GameTestHelper test, TestConsole console, BlockPos first, BlockPos funnelPos,
                                            net.minecraft.world.Container chest) throws ReflectiveOperationException {
        var level = test.getLevel();
        var funnel = level.getBlockEntity(funnelPos);
        chest.setItem(0, new ItemStack(Items.PAPER));
        var extract = funnel.getClass().getDeclaredMethod("activateExtractor");
        extract.setAccessible(true);
        extract.invoke(funnel);
        assertSource(test, console, "minecraft:item minecraft:paper spawning", "Create funnel output ×1");

        BlockPos chutePos = funnelPos.above(3);
        var chuteBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "chute"));
        level.setBlockAndUpdate(chutePos, chuteBlock.defaultBlockState());
        var chute = level.getBlockEntity(chutePos);
        chute.getClass().getMethod("setItem", ItemStack.class).invoke(chute, new ItemStack(Items.STICK));
        var output = chute.getClass().getDeclaredMethod("handleDownwardOutput", boolean.class);
        output.setAccessible(true);
        test.assertTrue((boolean) output.invoke(chute, false), "Create chute did not release the item");
        assertSource(test, console, "minecraft:item minecraft:stick spawning", "Create chute output ×1");

        var belt = level.getBlockEntity(first);
        Object inventory = belt.getClass().getMethod("getInventory").invoke(belt);
        Class<?> beltStack = Class.forName("com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack");
        Object transported = beltStack.getConstructor(ItemStack.class).newInstance(new ItemStack(Items.CLAY_BALL));
        inventory.getClass().getMethod("eject", beltStack).invoke(inventory, transported);
        assertSource(test, console, "minecraft:item minecraft:clay_ball spawning", "Create belt output ×1");

        BlockPos sawPos = chutePos.east(3);
        var sawBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "mechanical_saw"));
        level.setBlockAndUpdate(sawPos, sawBlock.defaultBlockState());
        var saw = level.getBlockEntity(sawPos);
        var breakingPos = Class.forName("com.simibubi.create.content.kinetics.base.BlockBreakingKineticBlockEntity")
                .getDeclaredField("breakingPos");
        breakingPos.setAccessible(true);
        breakingPos.set(saw, sawPos.above());
        saw.getClass().getMethod("dropItemFromCutTree", BlockPos.class, ItemStack.class)
                .invoke(saw, sawPos.above(), new ItemStack(Items.OAK_LOG));
        assertSource(test, console, "minecraft:item minecraft:oak_log spawning", "Create mechanical saw output ×1");
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_cei_output")
    public static void reportsCeiOpenPipeExperience(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create_enchantment_industry")) {
            test.succeed();
            return;
        }
        var console = new TestConsole(test);
        console.run("lifetime tracking restart");
        try {
            var fluid = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("create_enchantment_industry", "experience"));
            var handler = Class.forName("plus.dragons.createenchantmentindustry.common.fluids.experience.ExperienceEffectHandler");
            BlockPos pos = test.absolutePos(new BlockPos(3, 2, 2));
            Object consumer = handler.getConstructor().newInstance();
            int used = (int) handler.getMethod("consume", Level.class, AABB.class, FluidStack.class)
                    .invoke(consumer, test.getLevel(), new AABB(pos), new FluidStack(fluid, 100));
            test.assertTrue(used == 100, "CEI did not consume the liquid experience");
            assertSource(test, console, "minecraft:experience_orb spawning", "CEI open pipe experience");
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_sable_structures")
    public static void reportsPhysicalStructures(GameTestHelper test) throws Throwable {
        var console = new TestConsole(test);
        if (!ModList.get().isLoaded("sable")) {
            test.assertTrue(console.run("lifetime sable").contains("Sable is not installed"), "Missing Sable feedback");
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var before = SableSubLevels.population(level);
        var subLevelType = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
        var containerType = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
        var lookup = MethodHandles.publicLookup();
        Class<?> holder = Class.forName("dev.ryanhcode.sable.mixinterface.plot.SubLevelContainerHolder");
        Object container = lookup.findVirtual(holder, "sable$getPlotContainer", MethodType.methodType(containerType)).invoke(level);
        Class<?> reasons = Class.forName("dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason");
        var remove = lookup.findVirtual(containerType, "removeSubLevel", MethodType.methodType(void.class, subLevelType, reasons));
        BlockPos pos = test.absolutePos(new BlockPos(3, 2, 2));
        level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        var boxType = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
        Object bounds = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i")
                .getConstructor(BlockPos.class, BlockPos.class).newInstance(pos, pos);
        var assembly = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");
        var assemble = assembly.getMethod("assembleBlocks", ServerLevel.class, BlockPos.class, Iterable.class, boxType);
        Object structure = null;
        console.run("lifetime tracking restart");
        try {
            structure = assemble.invoke(null, level, pos, List.of(pos), bounds);
            String added = console.run("lifetime sable");
            test.assertTrue(added.contains("existing " + (before.existing() + 1))
                    && added.contains("loaded " + (before.loaded() + 1))
                    && added.contains("added 1 · removed 0"), added);
            if (ModList.get().isLoaded("create")) {
                verifySablePhysicalOutput(test, console, subLevelType, structure, pos);
            }
            remove.invoke(container, structure, reasons.getField("REMOVED").get(null));
            structure = null;
            String removed = console.run("lifetime sable");
            test.assertTrue(removed.contains("existing " + before.existing())
                    && removed.contains("loaded " + before.loaded())
                    && removed.contains("added 1 · removed 1"), removed);
        } finally {
            if (structure != null) {
                remove.invoke(container, structure, reasons.getField("REMOVED").get(null));
            }
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    private static void assertSource(GameTestHelper test, TestConsole console, String query, String expected) {
        String reply = console.run("lifetime " + query);
        test.assertTrue(reply.contains(expected), "Expected " + expected + " in " + reply);
    }

    private static void blast(GameTestHelper test, ItemEntity item) throws ReflectiveOperationException {
        String base = "com.simibubi.create.content.kinetics.fan.processing.";
        Class<?> type = Class.forName(base + "FanProcessingType");
        Class<?> processing = Class.forName(base + "FanProcessing");
        Object blasting = Class.forName(base + "AllFanProcessingTypes").getField("BLASTING").get(null);
        var canProcess = processing.getMethod("canProcess", ItemEntity.class, type);
        test.assertTrue((boolean) canProcess.invoke(null, item, blasting), "The item was not eligible for blasting");
        var tick = processing.getMethod("applyProcessing", ItemEntity.class, type);
        for (int i = 0; i < 600; i++) {
            if ((boolean) tick.invoke(null, item, blasting) || item.isRemoved()) {
                return;
            }
        }
        test.fail("Blasting did not finish");
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_mob_spawning")
    public static void reportsMobSpawnReasons(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var console = new TestConsole(test);
        console.run("lifetime tracking restart");
        try {
            BlockPos spawn = test.absolutePos(new BlockPos(3, 2, 2));
            test.assertTrue(EntityType.ZOMBIE.spawn(level, spawn, MobSpawnType.NATURAL) != null,
                    "The natural spawn candidate was not added");
            test.assertTrue(EntityType.ZOMBIE.spawn(level, spawn.east(), MobSpawnType.REINFORCEMENT) != null,
                    "The reinforcement candidate was not added");

            BlockPos spawnerPos = new BlockPos(5, 2, 2);
            test.setBlock(spawnerPos, Blocks.SPAWNER);
            SpawnerBlockEntity spawner = (SpawnerBlockEntity) level.getBlockEntity(test.absolutePos(spawnerPos));
            var customMob = EntityType.ZOMBIE.create(level);
            customMob.setPos(Vec3.atBottomCenterOf(spawn.east(3)));
            // A spawner with custom entity NBT fires the event without calling Mob.finalizeSpawn.
            EventHooks.finalizeMobSpawnSpawner(customMob, level, level.getCurrentDifficultyAt(customMob.blockPosition()),
                    MobSpawnType.SPAWNER, null, spawner.getSpawner(), false);
            test.assertTrue(customMob.getSpawnType() == null && level.addFreshEntity(customMob),
                    "The spawner fixture could not exercise the event-only path");
            String zombies = console.run("lifetime minecraft:zombie spawning");
            test.assertTrue(zombies.contains("natural spawning ×1") && zombies.contains("zombie reinforcement ×1")
                    && zombies.contains("spawner ×1") && !zombies.contains("unspecified entry"),
                    "Unexpected zombie sources " + zombies);

            var raid = new Raid(45678, level, spawn);
            var raider = EntityType.PILLAGER.create(level);
            raid.joinRaid(1, raider, spawn, false);
            test.assertTrue(EntityType.PILLAGER.spawn(level, spawn.east(), MobSpawnType.EVENT) != null,
                    "Could not spawn the non-raid event pillager");
            String pillagers = console.run("lifetime minecraft:pillager spawning");
            test.assertTrue(pillagers.contains("raid ×1") && pillagers.contains("game event ×1"),
                    "A general event was attributed to a raid " + pillagers);
            raid.stop();

            BlockPos infested = new BlockPos(7, 2, 2);
            test.setBlock(infested, Blocks.INFESTED_STONE);
            level.destroyBlock(test.absolutePos(infested), true);
            var unknown = EntityType.SILVERFISH.create(level);
            unknown.setPos(Vec3.atBottomCenterOf(spawn));
            test.assertTrue(level.addFreshEntity(unknown), "Could not add the direct-spawn control silverfish");
            String silverfish = console.run("lifetime minecraft:silverfish spawning");
            test.assertTrue(silverfish.contains("infested block broken ×1") && silverfish.contains("unspecified entry ×1")
                    && console.hasColor("infested block broken", 0xC6A179), "Unexpected silverfish sources " + silverfish);

            BlockPos ironBase = new BlockPos(10, 2, 2);
            test.setBlock(ironBase, Blocks.IRON_BLOCK);
            for (int offset = -1; offset <= 1; offset++) {
                test.setBlock(ironBase.above().offset(offset, 0, 0), Blocks.IRON_BLOCK);
            }
            test.setBlock(ironBase.above(2), Blocks.CARVED_PUMPKIN);
            assertSource(test, console, "minecraft:iron_golem spawning", "summoning ×1");

            BlockPos witherBase = new BlockPos(15, 2, 2);
            test.setBlock(witherBase, Blocks.SOUL_SAND);
            for (int offset = -1; offset <= 1; offset++) {
                test.setBlock(witherBase.above().offset(offset, 0, 0), Blocks.SOUL_SAND);
                test.setBlock(witherBase.above(2).offset(offset, 0, 0), Blocks.WITHER_SKELETON_SKULL);
            }
            WitherSkullBlock.checkSpawn(level, test.absolutePos(witherBase.above(2).east()));
            assertSource(test, console, "minecraft:wither spawning", "summoning ×1");
            level.getEntities(EntityType.WITHER, new AABB(test.absolutePos(witherBase)).inflate(4), entity -> true)
                    .forEach(Entity::discard);
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_cataclysm_respawn")
    public static void reportsCataclysmBossRespawn(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("cataclysm")) {
            test.succeed();
            return;
        }
        ServerLevel level = test.getLevel();
        var console = new TestConsole(test);
        BlockPos relative = new BlockPos(3, 2, 2);
        BlockPos pos = test.absolutePos(relative);
        var respawnerBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "boss_respawner"));
        var boss = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "ignis"));
        test.setBlock(relative, respawnerBlock);
        var respawner = level.getBlockEntity(pos);
        test.assertTrue(respawner != null, "The Cataclysm boss respawner was not placed");
        respawner.getClass().getMethod("setEntityId", EntityType.class).invoke(respawner, boss);
        var summon = respawner.getClass().getDeclaredMethod("spawnMyBoss", ServerLevel.class, BlockPos.class);
        summon.setAccessible(true);

        console.run("lifetime tracking restart");
        try {
            test.assertTrue((boolean) summon.invoke(respawner, level, pos.above()),
                    "The Cataclysm boss respawner did not add a boss");
            String report = console.run("lifetime cataclysm:ignis spawning");
            test.assertTrue(report.contains("summoning ×1") && !report.contains("spawner ×"),
                    "The respawned boss was classified as a regular spawner mob " + report);
            level.getEntities(boss, new AABB(pos).inflate(5), entity -> true).forEach(Entity::discard);
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "lifetime_create_contraption")
    public static void reportsMovingFunnelIntakeAndOutput(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var console = new TestConsole(test);
        ServerLevel level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(3, 3, 2));
        Vec3 point = Vec3.atCenterOf(pos);

        var contraptionType = Class.forName("com.simibubi.create.content.contraptions.Contraption");
        var frame = Class.forName("com.simibubi.create.content.contraptions.bearing.BearingContraption")
                .getConstructor(boolean.class, Direction.class).newInstance(false, Direction.UP);
        var storage = contraptionType.getMethod("getStorage").invoke(frame);
        storage.getClass().getMethod("initialize").invoke(storage);
        var inventory = new ItemStackHandler(1);
        storage.getClass().getMethod("attachExternal", IItemHandlerModifiable.class).invoke(storage, inventory);

        var context = Class.forName("com.simibubi.create.content.contraptions.behaviour.MovementContext");
        var constructContext = context.getConstructor(Level.class, StructureTemplate.StructureBlockInfo.class, contraptionType);
        var funnel = Class.forName("com.simibubi.create.content.logistics.funnel.FunnelMovementBehaviour");
        var visit = funnel.getMethod("visitNewPosition", context, BlockPos.class);
        var behavior = funnel.getMethod("andesite").invoke(null);
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "andesite_funnel"));
        var extracting = (BooleanProperty) block.getStateDefinition().getProperty("extracting");
        var state = block.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN);
        var collector = constructContext.newInstance(level,
                new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, state.setValue(extracting, false), new CompoundTag()), frame);
        var emitter = constructContext.newInstance(level,
                new StructureTemplate.StructureBlockInfo(BlockPos.ZERO, state.setValue(extracting, true), new CompoundTag()), frame);
        context.getField("position").set(collector, point);
        context.getField("position").set(emitter, point);

        console.run("lifetime tracking restart");
        try {
            inventory.setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 63));
            ItemEntity drop = drop(test, point, new ItemStack(Items.IRON_INGOT, 3));
            visit.invoke(behavior, collector, pos);
            test.assertTrue(!drop.isRemoved() && drop.getItem().getCount() == 2,
                    "The contraption did not leave a partially transferred drop in the world");
            assertSource(test, console, "minecraft:item minecraft:iron_ingot removal", "ended 0 · unfinished 1");

            inventory.setStackInSlot(0, ItemStack.EMPTY);
            visit.invoke(behavior, collector, pos);
            test.assertTrue(drop.isRemoved() && inventory.getStackInSlot(0).getCount() == 2,
                    "The moving funnel did not collect the remainder");
            assertSource(test, console, "minecraft:item minecraft:iron_ingot removal", "Create contraption intake ×1");

            visit.invoke(behavior, emitter, pos);
            assertSource(test, console, "minecraft:item minecraft:iron_ingot spawning", "Create contraption output ×1");
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
    }

    private static void verifySablePhysicalOutput(GameTestHelper test, TestConsole console, Class<?> subLevelType,
                                                  Object structure, BlockPos original) throws ReflectiveOperationException {
        Level level = test.getLevel();
        var plot = subLevelType.getMethod("getPlot").invoke(structure);
        var center = (BlockPos) plot.getClass().getMethod("getCenterBlock").invoke(plot);
        BlockPos dropPos = new BlockPos(center.getX(), original.getY() + 1, center.getZ());
        test.assertTrue(SableSubLevels.contains(level, dropPos), "The output fixture must emit from a Sable plot");
        var frameType = Class.forName("com.simibubi.create.content.contraptions.Contraption");
        Object frame = Class.forName("com.simibubi.create.content.contraptions.bearing.BearingContraption")
                .getConstructor(boolean.class, Direction.class).newInstance(false, Direction.UP);
        Object storage = frameType.getMethod("getStorage").invoke(frame);
        storage.getClass().getMethod("initialize").invoke(storage);
        var contextType = Class.forName("com.simibubi.create.content.contraptions.behaviour.MovementContext");
        Object context = contextType.getConstructor(Level.class, StructureTemplate.StructureBlockInfo.class, frameType)
                .newInstance(level, new StructureTemplate.StructureBlockInfo(BlockPos.ZERO,
                        Blocks.OAK_PLANKS.defaultBlockState(), new CompoundTag()), frame);
        contextType.getField("position").set(context, Vec3.atCenterOf(dropPos));
        contextType.getField("motion").set(context, Vec3.ZERO);
        var behavior = Class.forName("com.simibubi.create.content.logistics.funnel.FunnelMovementBehaviour")
                .getMethod("andesite").invoke(null);
        var movementBehavior = Class.forName("com.simibubi.create.api.behaviour.movement.MovementBehaviour");
        movementBehavior.getMethod("collectOrDropItem", contextType, ItemStack.class)
                .invoke(behavior, context, new ItemStack(Items.WHEAT));
        assertSource(test, console, "minecraft:item minecraft:wheat spawning", "Create physics structure output ×1");
    }

    private static ItemEntity drop(GameTestHelper test, Vec3 position, ItemStack stack) {
        var item = new ItemEntity(test.getLevel(), position.x, position.y, position.z, stack, 0, 0, 0);
        test.assertTrue(test.getLevel().addFreshEntity(item), "Could not spawn a tracked item");
        return item;
    }

    private static final class TestConsole implements CommandSource {
        private final GameTestHelper test;
        private final List<Component> messages = new ArrayList<>();

        private TestConsole(GameTestHelper test) {
            this.test = test;
        }

        private String run(String command) {
            messages.clear();
            var server = test.getLevel().getServer();
            var source = server.createCommandSourceStack().withSource(this).withLevel(test.getLevel());
            server.getCommands().performPrefixedCommand(source, command);
            return String.join("\n", messages.stream().map(Component::getString).toList());
        }

        private boolean hasColor(String phrase, int rgb) {
            return messages.stream().anyMatch(message -> message.visit((style, text) ->
                    text.contains(phrase) && style.getColor() != null && style.getColor().getValue() == rgb
                            ? Optional.of(true) : Optional.empty(), Style.EMPTY).orElse(false));
        }

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message);
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }
}
