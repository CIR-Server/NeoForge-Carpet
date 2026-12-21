package neoforge_carpet_test;

import com.simibubi.create.content.logistics.chute.ChuteBlockEntity;
import com.simibubi.create.content.logistics.chute.SmartChuteBlock;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlockEntity;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.CapManipulationBehaviourBase;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.InvManipulationBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.inventory.VersionedInventoryWrapper;
import com.simibubi.create.foundation.item.ItemHelper;
import com.simibubi.create.foundation.utility.SameSizeCombinedInvWrapper;
import neoforge_carpet.compat.CreateInputSlots;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateInventoryGameTests {
    @GameTest(template = "hopper_counter", batch = "create_vault_consumers")
    public static void vaultConsumers(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("create")) Storage.consumers(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_vault_rebuild")
    public static void vaultReassembly(GameTestHelper test) {
        if (ModList.get().isLoaded("create")) Storage.reassemble(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_cdg_inputs")
    public static void sharedFermenterInputs(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("createdieselgenerators")) Storage.fermenter(test);
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "create_smart_chute")
    public static void smartChuteAndTwoFunnels(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("create")) Storage.competition(test);
        test.succeed();
    }

    private static class Storage {
        private static BlockState state(String id) {
            return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
        }

        private static CreateInputSlots index(IItemHandler inventory) {
            return ((CreateInputSlots.Source) inventory).carpet$inputs();
        }

        // Delegate to real vault storage but count visits before they reach the
        // physical slots. Like CDG, this facade has no version number of its own.
        private static final class Meter implements IItemHandler, CreateInputSlots.Source {
            private final IItemHandler delegate;
            int reads;
            int indexChecks;
            Runnable afterWrite;

            Meter(IItemHandler delegate) { this.delegate = delegate; }
            public CreateInputSlots carpet$inputs() { indexChecks++; return index(delegate); }
            public int getSlots() { return delegate.getSlots(); }
            public ItemStack getStackInSlot(int slot) { reads++; return delegate.getStackInSlot(slot); }
            public ItemStack extractItem(int slot, int count, boolean simulate) {
                var stack = delegate.extractItem(slot, count, simulate);
                if (!simulate && afterWrite != null) {
                    Runnable action = afterWrite;
                    afterWrite = null;
                    action.run();
                }
                return stack;
            }
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return delegate.insertItem(slot, stack, simulate);
            }
            public int getSlotLimit(int slot) { return delegate.getSlotLimit(slot); }
            public boolean isItemValid(int slot, ItemStack stack) { return delegate.isItemValid(slot, stack); }
        }

        static void sparse(GameTestHelper test, FunnelBlockEntity funnel, Meter meter, ItemStackHandler raw) {
            int last = meter.getSlots() - 1;
            raw.setStackInSlot(0, new ItemStack(Items.COAL, 4));
            raw.setStackInSlot(last, new ItemStack(Items.COAL, 4));
            var view = CreateInputSlots.window(funnel, meter);
            var exact = ItemHelper.ExtractionCountMode.EXACTLY;
            test.assertTrue(CreateInputSlots.nextSlot(view, 1) == last, "did not skip middle gap");
            meter.indexChecks = 0;
            var simulated = ItemHelper.extract(view, s -> true, exact, 8, true);
            test.assertTrue(simulated.getCount() == 8 && raw.getStackInSlot(0).getCount() == 4
                    && raw.getStackInSlot(last).getCount() == 4, "sparse simulation changed inventory");
            // Count visits to the gap itself, not just delegate reads (already sparse before this change).
            test.assertTrue(meter.indexChecks <= 10, "Create still walked empty slots " + meter.indexChecks);
            meter.afterWrite = () -> {
                raw.setStackInSlot(0, new ItemStack(Items.COAL, 2));
                raw.setStackInSlot(2, new ItemStack(Items.COAL, 4));
            };
            var sent = ItemHelper.extract(view, s -> true, exact, 8, false);
            test.assertTrue(sent.getCount() == 8 && raw.getStackInSlot(0).getCount() == 2
                    && raw.getStackInSlot(2).isEmpty() && raw.getStackInSlot(last).getCount() == 4,
                    "insertion before/after cursor changed physical order");
            raw.setStackInSlot(0, ItemStack.EMPTY);
            int[] calls = {0};
            var changed = ItemHelper.extract(view, s -> {
                if (calls[0]++ == 0) raw.setStackInSlot(0, new ItemStack(Items.COAL, 4));
                return true;
            }, exact, 4, false);
            test.assertTrue(changed.getCount() == 4 && raw.getStackInSlot(0).isEmpty()
                    && raw.getStackInSlot(last).getCount() == 4, "exact commit did not rewind after simulation");
            raw.setStackInSlot(0, new ItemStack(Items.APPLE, 1));
            var retry = ItemHelper.extract(view, s -> true, exact, 4, false);
            test.assertTrue(retry.is(Items.COAL) && retry.getCount() == 4 && raw.getStackInSlot(last).isEmpty()
                    && raw.getStackInSlot(0).is(Items.APPLE), "exact alternate product retry lost order");
            raw.setStackInSlot(0, ItemStack.EMPTY);
        }

        static void consumers(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            var funnelState = state("create:brass_belt_funnel")
                    .setValue(BeltFunnelBlock.HORIZONTAL_FACING, Direction.EAST)
                    .setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.PUSHING);
            level.setBlock(pos, state("create:item_vault"), flags);
            level.setBlock(pos.east().below(), state("create:depot"), flags);
            level.setBlock(pos.east(), funnelState, flags);
            level.setBlock(pos.below(), state("create:chute"), flags);
            var vault = (ItemVaultBlockEntity) level.getBlockEntity(pos);
            var raw = vault.getInventoryOfBlock();
            var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN);
            var meter = new Meter(inventory);
            var chute = (ChuteBlockEntity) level.getBlockEntity(pos.below());
            var funnel = (FunnelBlockEntity) level.getBlockEntity(pos.east());
            var depot = (DepotBlockEntity) level.getBlockEntity(pos.east().below());
            var input = funnel.getBehaviour(InvManipulationBehaviour.TYPE);
            var capability = CapManipulationBehaviourBase.class.getDeclaredField("targetCapability");
            capability.setAccessible(true);
            capability.set(input, meter);
            var pull = ChuteBlockEntity.class.getDeclaredMethod("handleInput", IItemHandler.class, float.class);
            var push = FunnelBlockEntity.class.getDeclaredMethod("activateExtractingBeltFunnel");
            pull.setAccessible(true);
            push.setAccessible(true);
            var f = CarpetSettings.createBetterFunnel;
            var c = CarpetSettings.createBetterChute;
            boolean oldF = f.value(), oldC = c.value();
            try {
                f.applyForSession(false);
                c.applyForSession(false);
                int slots = meter.getSlots();
                push.invoke(funnel);
                pull.invoke(chute, meter, 1f);
                test.assertTrue(meter.reads == slots * 2, "missing baseline " + meter.reads + "/" + slots);
                f.applyForSession(true);
                c.applyForSession(true);
                meter.reads = 0;
                for (int i = 0; i < 100; i++) {
                    push.invoke(funnel);
                    pull.invoke(chute, meter, 1f);
                }
                test.assertTrue(meter.reads == 0, "empty vault rescanned " + meter.reads);
                sparse(test, funnel, meter, raw);
                var eggs = CarpetSettings.compressedEggs;
                boolean oldEggs = eggs.value();
                try {
                    eggs.applyForSession(true);
                    raw.setStackInSlot(0, new ItemStack(Items.EGG, 16));
                    raw.setStackInSlot(slots - 1, new ItemStack(Items.EGG, 16));
                    var actual = ItemHelper.extract(CreateInputSlots.window(funnel, inventory),
                            s -> true, ItemHelper.ExtractionCountMode.EXACTLY, 32, false);
                    test.assertTrue(actual.is(Items.EGG) && actual.getCount() == 32 && index(inventory).empty(),
                            "sparse window lost physical stack limit");
                } finally {
                    eggs.applyForSession(oldEggs);
                }
                meter.reads = 0;
                raw.setStackInSlot(slots - 1, new ItemStack(Items.IRON_INGOT, 40));
                pull.invoke(chute, meter, 1f);
                test.assertTrue(meter.reads == 1 && chute.getItem().getCount() == 16, "late slot not found immediately");
                // A blocked destination must retry on release even if the source never changed.
                depot.setHeldItem(new ItemStack(Items.STONE, 64));
                push.invoke(funnel);
                test.assertTrue(raw.getStackInSlot(slots - 1).getCount() == 24, "took items into a full depot");
                depot.clearContent();
                meter.reads = 0;
                push.invoke(funnel);
                test.assertTrue(meter.reads == 1 && depot.getHeldItem().getCount() == 24 && index(inventory).empty(),
                        "did not resume after output cleared " + meter.reads + " " + depot.getHeldItem());
                depot.clearContent();
                var filter = funnel.getBehaviour(FilteringBehaviour.TYPE);
                filter.setFilter(new ItemStack(Items.APPLE));
                filter.count = 32;
                filter.upTo = false;
                capability.set(input, inventory);
                raw.setStackInSlot(0, new ItemStack(Items.STONE, 8));
                raw.setStackInSlot(3, new ItemStack(Items.APPLE, 31));
                push.invoke(funnel);
                test.assertTrue(depot.getHeldItem().isEmpty() && raw.getStackInSlot(3).getCount() == 31,
                        "partial exact extraction");
                raw.setStackInSlot(slots - 1, new ItemStack(Items.APPLE, 1));
                push.invoke(funnel);
                test.assertTrue(depot.getHeldItem().is(Items.APPLE) && depot.getHeldItem().getCount() == 32
                        && raw.getStackInSlot(0).getCount() == 8, "raw edit did not wake exact filter");
                chute.setItem(ItemStack.EMPTY);
                pull.invoke(chute, meter, 0f);
                test.assertTrue(index(inventory).empty() && chute.getItem().getCount() == 8, "shared stock lost or duplicated");
                var untracked = new ItemStackHandler(12);
                untracked.setStackInSlot(8, new ItemStack(Items.COAL, 4));
                chute.setItem(ItemStack.EMPTY);
                pull.invoke(chute, untracked, 1f);
                test.assertTrue(chute.getItem().is(Items.COAL), "replacement inventory slept");
                // Non-empty input, no matching product. Changing only the filter
                // must immediately release the wait. A later write must do so too.
                capability.set(input, meter);
                depot.clearContent();
                raw.setStackInSlot(1, new ItemStack(Items.COAL, 32));
                meter.reads = 0;
                for (int i = 0; i < 100; i++) push.invoke(funnel);
                test.assertTrue(meter.reads == 1 && depot.getHeldItem().isEmpty(), "rechecked irrelevant stock " + meter.reads);
                filter.setFilter(new ItemStack(Items.COAL));
                push.invoke(funnel);
                test.assertTrue(depot.getHeldItem().getCount() == 32 && index(inventory).empty(), "missed filter change");
                depot.clearContent();
                raw.setStackInSlot(2, new ItemStack(Items.STONE, 16));
                push.invoke(funnel);
                raw.setStackInSlot(slots - 1, new ItemStack(Items.COAL, 32));
                push.invoke(funnel);
                test.assertTrue(depot.getHeldItem().is(Items.COAL) && raw.getStackInSlot(2).getCount() == 16,
                        "missed matching product or stole wrong stack");
                // Chutes use the same tracker in both directions. An empty destination must accept output.
                level.setBlock(pos.below(2), state("create:item_vault"), flags);
                var output = ChuteBlockEntity.class.getDeclaredMethod("handleDownwardOutput", boolean.class);
                output.setAccessible(true);
                output.invoke(chute, false);
                var receiver = (ItemVaultBlockEntity) level.getBlockEntity(pos.below(2));
                test.assertTrue(chute.getItem().isEmpty() && receiver.getInventoryOfBlock().getStackInSlot(0).getCount() == 4,
                        "empty output vault was mistaken for an idle input");
            } finally {
                f.applyForSession(oldF);
                c.applyForSession(oldC);
            }
        }

        static void competition(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(pos, state("create:item_vault"), flags);
            var open = state("create:smart_chute").setValue(SmartChuteBlock.POWERED, false);
            level.setBlock(pos.below(), open, flags);
            var vault = (ItemVaultBlockEntity) level.getBlockEntity(pos);
            var raw = vault.getInventoryOfBlock();
            var chute = (ChuteBlockEntity) level.getBlockEntity(pos.below());
            var filter = chute.getBehaviour(FilteringBehaviour.TYPE);
            filter.setFilter(new ItemStack(Items.APPLE));
            filter.count = 32;
            filter.upTo = false;
            var f = CarpetSettings.createBetterFunnel;
            var c = CarpetSettings.createBetterChute;
            boolean oldF = f.value(), oldC = c.value();
            try {
                f.applyForSession(true);
                c.applyForSession(true);
                chute.tick();
                raw.setStackInSlot(0, new ItemStack(Items.APPLE, 17));
                chute.tick();
                test.assertTrue(chute.getItem().isEmpty() && raw.getStackInSlot(0).getCount() == 17, "smart chute split batch");
                level.setBlock(pos.below(), open.setValue(SmartChuteBlock.POWERED, true), flags);
                raw.setStackInSlot(raw.getSlots() - 1, new ItemStack(Items.APPLE, 15));
                chute.tick();
                test.assertTrue(chute.getItem().isEmpty(), "locked smart chute took stock");
                level.setBlock(pos.below(), open, flags);
                chute.tick();
                test.assertTrue(chute.getItem().getCount() == 32, "smart chute did not wake on exact batch");

                var push = FunnelBlockEntity.class.getDeclaredMethod("activateExtractingBeltFunnel");
                push.setAccessible(true);
                for (var side : new Direction[]{Direction.EAST, Direction.WEST}) {
                    var at = pos.relative(side);
                    level.setBlock(at.below(), state("create:depot"), flags);
                    level.setBlock(at, state("create:brass_belt_funnel")
                            .setValue(BeltFunnelBlock.HORIZONTAL_FACING, side)
                            .setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.PUSHING), flags);
                    var funnel = (FunnelBlockEntity) level.getBlockEntity(at);
                    funnel.getBehaviour(InvManipulationBehaviour.TYPE).findNewCapability();
                    var limit = funnel.getBehaviour(FilteringBehaviour.TYPE);
                    limit.count = 16;
                    limit.upTo = false;
                    push.invoke(funnel);
                }
                var left = (FunnelBlockEntity) level.getBlockEntity(pos.west());
                var right = (FunnelBlockEntity) level.getBlockEntity(pos.east());
                var leftDepot = (DepotBlockEntity) level.getBlockEntity(pos.west().below());
                var rightDepot = (DepotBlockEntity) level.getBlockEntity(pos.east().below());
                raw.setStackInSlot(4, new ItemStack(Items.COAL, 16));
                push.invoke(left);
                push.invoke(right);
                test.assertTrue(leftDepot.getHeldItem().getCount() == 16 && rightDepot.getHeldItem().isEmpty(),
                        "two funnels spent one batch twice");
                level.setBlock(pos.west(), Blocks.AIR.defaultBlockState(), flags);
                raw.setStackInSlot(0, new ItemStack(Items.GOLD_INGOT, 16));
                push.invoke(right);
                test.assertTrue(rightDepot.getHeldItem().is(Items.GOLD_INGOT) && raw.getStackInSlot(0).isEmpty(),
                        "remaining funnel missed slot zero");
                var inventory = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.EAST);
                right.markVirtual();
                test.assertTrue(CreateInputSlots.window(right, inventory) == inventory, "virtual machine used world index");
            } finally {
                f.applyForSession(oldF);
                c.applyForSession(oldC);
            }
        }

        static void reassemble(GameTestHelper test) {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            level.setBlockAndUpdate(pos, state("create:item_vault"));
            level.setBlockAndUpdate(pos.east(), state("create:item_vault"));
            var first = (ItemVaultBlockEntity) level.getBlockEntity(pos);
            var second = (ItemVaultBlockEntity) level.getBlockEntity(pos.east());
            var a = first.getInventoryOfBlock();
            var b = second.getInventoryOfBlock();
            var original = new VersionedInventoryWrapper(SameSizeCombinedInvWrapper.create(a, b));
            var otherSide = new VersionedInventoryWrapper(SameSizeCombinedInvWrapper.create(a, b));
            var slots = index(original);
            test.assertTrue(slots != null && slots.empty() && index(otherSide) == slots, "split index across faces");
            otherSide.insertItem(original.getSlots() - 1, new ItemStack(Items.APPLE, 6), false);
            test.assertTrue(slots.end() == original.getSlots(), "other face did not signal");
            var saved = b.serializeNBT(level.registryAccess());
            second.clearContent();
            test.assertTrue(index(original).empty(), "clear did not invalidate");
            b.deserializeNBT(level.registryAccess(), saved);
            test.assertTrue(!index(original).empty(), "loaded NBT slept");
            var before = index(original);
            var reordered = new VersionedInventoryWrapper(SameSizeCombinedInvWrapper.create(b, a));
            test.assertTrue(index(reordered).end() == b.getSlots() && !before.valid(), "stale multiblock layout");
            reordered.extractItem(b.getSlots() - 1, 6, false);
            test.assertTrue(index(reordered).empty(), "moved inventory not updated");
            var synthetic = new VersionedInventoryWrapper(SameSizeCombinedInvWrapper.create(a, new ItemStackHandler(a.getSlots())));
            test.assertTrue(index(synthetic) == null, "unobserved part entered the cache");
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(pos, state("create:item_vault"));
            var next = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.UP);
            test.assertTrue(index(next) != null && index(next).empty(), "replacement vault retained state");
            a.setStackInSlot(0, new ItemStack(Items.DIAMOND));
            test.assertTrue(index(next).empty(), "removed storage woke replacement");
        }

        static void fermenter(GameTestHelper test) throws ReflectiveOperationException {
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            level.setBlockAndUpdate(pos, state("createdieselgenerators:bulk_fermenter"));
            var storage = level.getBlockEntity(pos);
            var outside = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.NORTH);
            var slots = index(outside);
            test.assertTrue(slots != null && slots.empty(), "missing fermenter input index");
            var raw = (ItemStackHandler) storage.getClass().getField("inventory").get(storage);
            var rebound = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.SOUTH);
            raw.setStackInSlot(4, new ItemStack(Items.DIAMOND, 5));
            test.assertTrue(index(rebound) == slots && slots.end() == 5, "CDG direct write or rebind missed");
            test.assertTrue(outside.extractItem(4, 5, false).getCount() == 5 && slots.empty(), "CDG did not empty");
        }
    }
}
