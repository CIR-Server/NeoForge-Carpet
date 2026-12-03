package neoforge_carpet_test;

import java.util.ArrayList;
import java.util.List;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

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
            test.assertTrue(report.contains("started 5 · ended 3 · unfinished 2")
                    && report.contains("Create belt intake ×1") && report.contains("Create funnel intake ×1")
                    && report.contains("Create fan processing destroyed item ×1"),
                    "Unexpected Create compatibility report " + report);
            iron.discard();
            remainder.discard();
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
        } finally {
            console.run("lifetime tracking stop");
        }
        test.succeed();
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

    private static ItemEntity drop(GameTestHelper test, Vec3 position, ItemStack stack) {
        var item = new ItemEntity(test.getLevel(), position.x, position.y, position.z, stack, 0, 0, 0);
        test.assertTrue(test.getLevel().addFreshEntity(item), "Could not spawn a tracked item");
        return item;
    }

    private static final class TestConsole implements CommandSource {
        private final GameTestHelper test;
        private final List<String> messages = new ArrayList<>();

        private TestConsole(GameTestHelper test) {
            this.test = test;
        }

        private String run(String command) {
            messages.clear();
            var server = test.getLevel().getServer();
            var source = server.createCommandSourceStack().withSource(this).withLevel(test.getLevel());
            server.getCommands().performPrefixedCommand(source, command);
            return String.join("\n", messages);
        }

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message.getString());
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
