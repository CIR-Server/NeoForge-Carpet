package neoforge_carpet_test;

import com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

import static com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult.HOLD;
import static com.simibubi.create.content.kinetics.belt.behaviour.BeltProcessingBehaviour.ProcessingResult.PASS;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CeiPrinterGameTests {
    @GameTest(template = "hopper_counter", batch = "cei_printer")
    public static void enchantedBookCopies(GameTestHelper test) throws ReflectiveOperationException {
        var rule = CarpetSettings.ceiPrinterNoExperienceCost;
        test.assertTrue(!rule.defaultValue && rule.minimumPermission() == 4, "Printer rule defaults or permissions changed");
        test.assertTrue(!CarpetSettings.physicsStructureBedsDisabled.defaultValue, "Physical structure beds disabled by default");
        if (ModList.get().isLoaded("create_enchantment_industry")) {
            boolean old = rule.value();
            try {
                Printer.run(test);
            } finally {
                rule.applyForSession(old);
            }
        }
        test.succeed();
    }

    private static final class Printer {
        static void run(GameTestHelper test) throws ReflectiveOperationException {
            var rule = CarpetSettings.ceiPrinterNoExperienceCost;
            var level = test.getLevel();
            var pos = test.absolutePos(new BlockPos(1, 2, 1));
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create_enchantment_industry:printer"));
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            var be = (SmartBlockEntity) level.getBlockEntity(pos);
            var processing = be.getBehaviour(BeltProcessingBehaviour.TYPE);
            var field = be.getClass().getDeclaredField("printer");
            field.setAccessible(true);
            var template = (FilteringBehaviour) field.get(be);
            var timer = be.getClass().getField("processingTicks");
            var tank = (IFluidHandler) be.getClass().getMethod("getFluidHandler", Direction.class).invoke(be, Direction.UP);
            var xp = BuiltInRegistries.FLUID.get(ResourceLocation.parse("create_enchantment_industry:experience"));
            int capacity = tank.getTankCapacity(0);
            var sharpness = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS);
            var master = new ItemStack(Items.ENCHANTED_BOOK);
            master.enchant(sharpness, 20);
            var input = new TransportedItemStack(new ItemStack(Items.BOOK, 2));
            var copies = new ArrayList<TransportedItemStack>();
            var belt = new TransportedItemStackHandlerBehaviour(be, (distance, callback) ->
                    copies.addAll(callback.apply(input).getOutputs()));

            rule.applyForSession(false);
            test.assertTrue(template.setFilter(master), "CEI rejected the template before checking capacity");
            test.assertTrue(tank.fill(new FluidStack(xp, capacity), EXECUTE) == capacity, "Could not fill CEI tank");
            test.assertTrue(processing.handleReceivedItem(input, belt) == PASS, "Expected a book above tank capacity");
            for (int amount : new int[]{0, 1, capacity}) {
                tank.drain(capacity, EXECUTE);
                if (amount > 0) tank.fill(new FluidStack(xp, amount), EXECUTE);
                rule.applyForSession(true);
                timer.setInt(be, -1);
                input.stack = new ItemStack(Items.BOOK, 2);
                copies.clear();
                var paper = new TransportedItemStack(new ItemStack(Items.PAPER));
                test.assertTrue(processing.handleReceivedItem(paper, belt) == PASS, "Wrong input accepted");
                test.assertTrue(processing.handleReceivedItem(input, belt) == HOLD, "Valid book skipped");
                processing.handleHeldItem(input, belt);
                test.assertTrue(timer.getInt(be) == 50, "Print did not start at " + amount + " mB");
                timer.setInt(be, 5);
                processing.handleHeldItem(input, belt);
                test.assertTrue(copies.size() == 1 && ItemStack.matches(copies.getFirst().stack, master), "Invalid copy");
                test.assertTrue(input.stack.getCount() == 1 && ItemStack.matches(template.getFilter(), master), "Book counts changed");
                test.assertTrue(tank.getFluidInTank(0).getAmount() == amount, "Fluid changed during free print");
            }

            timer.setInt(be, -1);
            processing.handleHeldItem(input, belt);
            timer.setInt(be, 5);
            rule.applyForSession(false);
            processing.handleHeldItem(input, belt);
            test.assertTrue(copies.size() == 1 && input.stack.getCount() == 1, "Disabled mid-print but copied anyway");
            test.assertTrue(processing.handleReceivedItem(input, belt) == PASS, "Cached override after disabling");
            var cheap = new ItemStack(Items.ENCHANTED_BOOK);
            cheap.enchant(sharpness, 1);
            test.assertTrue(template.setFilter(cheap), "Low cost book rejected");
            timer.setInt(be, -1);
            processing.handleHeldItem(input, belt);
            test.assertTrue(timer.getInt(be) == 50, "Paid print did not start");
            timer.setInt(be, 5);
            processing.handleHeldItem(input, belt);
            test.assertTrue(copies.size() == 2 && tank.getFluidInTank(0).getAmount() < capacity, "Paid print failed");

            rule.applyForSession(true);
            tank.drain(capacity, EXECUTE);
            var ink = BuiltInRegistries.FLUID.get(ResourceLocation.parse("create_dragons_plus:black_dye"));
            tank.fill(new FluidStack(ink, capacity), EXECUTE);
            var written = new ItemStack(Items.WRITTEN_BOOK);
            written.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Ink"),
                    "Test", 0, List.of(Filterable.passThrough(Component.literal("One page"))), true));
            test.assertTrue(template.setFilter(written), "Written book template rejected");
            input.stack = new ItemStack(Items.BOOK);
            timer.setInt(be, -1);
            processing.handleHeldItem(input, belt);
            timer.setInt(be, 5);
            processing.handleHeldItem(input, belt);
            test.assertTrue(copies.size() == 3 && copies.getLast().stack.is(Items.WRITTEN_BOOK)
                    && tank.getFluidInTank(0).getAmount() < capacity, "Written book did not consume ink");
        }
    }
}
