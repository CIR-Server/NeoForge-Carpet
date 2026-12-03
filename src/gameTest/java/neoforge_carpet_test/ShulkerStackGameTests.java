package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.SeededContainerLoot;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShulkerStackGameTests {
    @GameTest(template = "hopper_counter", batch = "shulker_creative")
    public static void creativeInventoryRetainsStackCounts(GameTestHelper test) {
        var rule = CarpetSettings.stackableShulkerBoxes;
        String previous = rule.value();
        var level = test.getLevel();
        var player = creativePlayer(test, "ShulkerTester");
        var box = new ItemStack(Items.WHITE_SHULKER_BOX);
        try {
            rule.apply("true");
            int slot = InventoryMenu.USE_ROW_SLOT_START;
            player.getInventory().setItem(0, box.copyWithCount(6));
            sendCreativeSlot(test, player, slot, box.copyWithCount(3));
            sendCreativeSlot(test, player, slot + 1, box.copyWithCount(3));
            test.assertTrue(player.getInventory().getItem(0).getCount() == 3
                            && player.getInventory().getItem(1).getCount() == 3,
                    "Creative slot updates left server counts at " + player.getInventory().getItem(0).getCount() + "+"
                            + player.getInventory().getItem(1).getCount() + " after splitting six empty white boxes");

            ItemEntity half = throwFromCreativeSlot(test, player, slot + 1, 1, Items.WHITE_SHULKER_BOX, 3);
            test.assertTrue(player.getInventory().getItem(1).isEmpty(), "The source slot still had the thrown half");
            half.setNoPickUpDelay();
            half.playerTouch(player);
            test.assertTrue(half.isRemoved() && player.getInventory().getItem(0).getCount() == 6,
                    "Picking up the thrown half did not give the original six boxes");

            ItemEntity single = throwFromCreativeSlot(test, player, slot, 0, Items.WHITE_SHULKER_BOX, 1);
            test.assertTrue(player.getInventory().getItem(0).getCount() == 5, "A single Q drop did not leave five boxes");
            single.setNoPickUpDelay();
            single.playerTouch(player);

            // Previously stacked boxes can still be moved after the rule has been turned off.
            rule.apply("false");
            ItemEntity all = throwFromCreativeSlot(test, player, slot, 1, Items.WHITE_SHULKER_BOX, 6);
            test.assertTrue(player.getInventory().getItem(0).isEmpty(), "The whole-stack drop did not clear the slot");
            CompoundTag saved = all.saveWithoutId(new CompoundTag());
            all.discard();
            ItemEntity reloaded = new ItemEntity(net.minecraft.world.entity.EntityType.ITEM, level);
            reloaded.load(saved);
            test.assertTrue(reloaded.getItem().getCount() == 6 && reloaded.getItem().is(Items.WHITE_SHULKER_BOX),
                    "Saving a dropped stack lost boxes after the rule was turned off");
            reloaded.setNoPickUpDelay();
            reloaded.playerTouch(player);
            test.assertTrue(player.getInventory().countItem(Items.WHITE_SHULKER_BOX) == 6,
                    "Picking up a legacy stack did not preserve all of its boxes");
            verifyCreativeLimits(test, player, slot);
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "shulker_return_to_inventory")
    public static void returningBoxesToInventoryMakesProgress(GameTestHelper test) {
        var rule = CarpetSettings.stackableShulkerBoxes;
        String previous = rule.value();
        try {
            rule.apply("6");
            var player = test.makeMockPlayer(GameType.SURVIVAL);
            var inventory = new Inventory(player) {
                @Override
                public boolean add(int slot, ItemStack stack) {
                    test.assertTrue(!stack.isEmpty(), "Returning boxes to a partial stack tried to insert zero boxes");
                    return super.add(slot, stack);
                }
            };
            var box = new ItemStack(Items.MAGENTA_SHULKER_BOX);
            inventory.setItem(0, box.copyWithCount(3));
            ItemStack cursor = box.copyWithCount(3);
            inventory.placeItemBackInInventory(cursor, false);
            test.assertTrue(cursor.isEmpty() && inventory.getItem(0).getCount() == 6,
                    "Returning the cursor did not conserve six boxes");
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "shulker_hopper_remainder")
    public static void hopperPreservesBoxesWhenAnEmptySlotHasLessSpace(GameTestHelper test) {
        var rule = CarpetSettings.stackableShulkerBoxes;
        String previous = rule.value();
        var level = test.getLevel();
        Vec3 position = Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 2)));
        var dropped = new ItemEntity(level, position.x, position.y, position.z,
                new ItemStack(Items.MAGENTA_SHULKER_BOX, 6));
        level.addFreshEntity(dropped);
        try {
            rule.apply("2");
            var storage = new SimpleContainer(1);
            HopperBlockEntity.addItem(storage, dropped);
            test.assertTrue(storage.getItem(0).getCount() == 2 && !dropped.isRemoved()
                            && dropped.getItem().getCount() == 4,
                    "Hopper stored " + storage.getItem(0).getCount() + " boxes with "
                            + (dropped.isRemoved() ? 0 : dropped.getItem().getCount()) + " left from six");
        } finally {
            dropped.discard();
            rule.apply(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "shulker_create_transfer")
    public static void createCanExtractAStackOfEmptyBoxes(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var rule = CarpetSettings.stackableShulkerBoxes;
        String previous = rule.value();
        try {
            rule.apply("6");
            var storage = new SimpleContainer(1);
            storage.setItem(0, new ItemStack(Items.MAGENTA_SHULKER_BOX, 6));
            var inventory = new InvWrapper(storage);
            var helper = Class.forName("com.simibubi.create.foundation.item.ItemHelper");
            var countMode = Class.forName(helper.getName() + "$ExtractionCountMode");
            var extract = helper.getMethod("extract", IItemHandler.class, Predicate.class, countMode, int.class, boolean.class);
            Object exact = countMode.getField("EXACTLY").get(null);
            Predicate<ItemStack> allowed = stack -> stack.is(Items.MAGENTA_SHULKER_BOX);
            ItemStack preview = (ItemStack) extract.invoke(null, inventory, allowed, exact, 6, true);
            test.assertTrue(storage.getItem(0).getCount() == 6 && preview.getCount() == 6,
                    "Create's six-box funnel request saw only " + preview.getCount() + " of six boxes");
            ItemStack actual = (ItemStack) extract.invoke(null, inventory, allowed, exact, 6, false);
            test.assertTrue(storage.isEmpty() && actual.getCount() == 6, "Create's extraction did not return all six boxes");

            var split = new SimpleContainer(2);
            split.setItem(0, new ItemStack(Items.MAGENTA_SHULKER_BOX, 3));
            split.setItem(1, new ItemStack(Items.MAGENTA_SHULKER_BOX, 3));
            ItemStack collected = (ItemStack) extract.invoke(null, new InvWrapper(split), allowed, exact, 6, false);
            test.assertTrue(split.isEmpty() && collected.getCount() == 6, "Create did not extract across two three-box slots");
            verifyWorldFunnel(test);
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }

    static ServerPlayer creativePlayer(GameTestHelper test, String name) {
        var level = test.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), name),
                ClientInformation.createDefault());
        player.connection = new CreativeConnection(player);
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        player.setPos(Vec3.atCenterOf(test.absolutePos(new BlockPos(3, 2, 2))));
        return player;
    }

    static ItemEntity throwFromCreativeSlot(GameTestHelper test, ServerPlayer player, int slot, int button,
                                                     Item item, int count) {
        var menu = player.inventoryMenu;
        player.connection.handleContainerClick(new ServerboundContainerClickPacket(menu.containerId, menu.getStateId(),
                slot, button, ClickType.THROW, ItemStack.EMPTY, Int2ObjectMaps.emptyMap()));
        var drops = player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                entity -> entity.getItem().is(item));
        test.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == count,
                "Throwing from the creative inventory " + item + " did not produce a single drop of " + count);
        return drops.getFirst();
    }

    private static void verifyCreativeLimits(GameTestHelper test, ServerPlayer player, int slot) {
        var rule = CarpetSettings.stackableShulkerBoxes;
        var inventory = player.getInventory();
        var boxes = List.of(Items.SHULKER_BOX, Items.WHITE_SHULKER_BOX, Items.ORANGE_SHULKER_BOX,
                Items.MAGENTA_SHULKER_BOX, Items.LIGHT_BLUE_SHULKER_BOX, Items.YELLOW_SHULKER_BOX,
                Items.LIME_SHULKER_BOX, Items.PINK_SHULKER_BOX, Items.GRAY_SHULKER_BOX, Items.LIGHT_GRAY_SHULKER_BOX,
                Items.CYAN_SHULKER_BOX, Items.PURPLE_SHULKER_BOX, Items.BLUE_SHULKER_BOX, Items.BROWN_SHULKER_BOX,
                Items.GREEN_SHULKER_BOX, Items.RED_SHULKER_BOX, Items.BLACK_SHULKER_BOX);
        for (String value : List.of("false", "2", "6", "16", "64", "true")) {
            rule.apply(value);
            int limit = value.equals("false") ? 1 : value.equals("true") ? 64 : Integer.parseInt(value);
            for (Item item : boxes) {
                inventory.setItem(0, ItemStack.EMPTY);
                sendCreativeSlot(test, player, slot, new ItemStack(item, limit));
                test.assertTrue(inventory.getItem(0).getCount() == limit && inventory.getItem(0).is(item),
                        "Creative inventory rejected a valid color at limit " + value);
                sendCreativeSlot(test, player, slot, new ItemStack(item, limit + 1));
                test.assertTrue(inventory.getItem(0).getCount() == limit, "Creative inventory exceeded " + value);
            }
        }
        var filled = new ItemStack(Items.WHITE_SHULKER_BOX, 2);
        filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE))));
        inventory.setItem(0, ItemStack.EMPTY);
        sendCreativeSlot(test, player, slot, filled);
        test.assertTrue(inventory.getItem(0).isEmpty(), "Creative inventory accepted a stack of filled shulker boxes");
    }

    private static void verifyWorldFunnel(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        BlockPos pos = test.absolutePos(new BlockPos(3, 2, 2));
        level.setBlockAndUpdate(pos.west(), Blocks.CHEST.defaultBlockState());
        var chest = (net.minecraft.world.Container) level.getBlockEntity(pos.west());
        var funnel = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "brass_funnel"));
        var extracting = (BooleanProperty) funnel.getStateDefinition().getProperty("extracting");
        var body = funnel.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        level.setBlockAndUpdate(pos, body.setValue(extracting, false));
        var blockEntity = level.getBlockEntity(pos);
        blockEntity.getClass().getMethod("initialize").invoke(blockEntity);
        var manipulation = blockEntity.getClass().getDeclaredField("invManipulation");
        manipulation.setAccessible(true);
        Object inventory = manipulation.get(blockEntity);
        var connectInventory = inventory.getClass().getMethod("findNewCapability");
        connectInventory.invoke(inventory);

        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.MAGENTA_SHULKER_BOX, slot == 0 ? 4 : 6));
        }
        Vec3 center = Vec3.atCenterOf(pos);
        var dropped = new ItemEntity(level, center.x + .25, center.y - .25, center.z, new ItemStack(Items.MAGENTA_SHULKER_BOX, 6));
        level.addFreshEntity(dropped);
        level.getBlockState(pos).entityInside(level, pos, dropped);
        test.assertTrue(chest.getItem(0).getCount() == 6 && !dropped.isRemoved() && dropped.getItem().getCount() == 4,
                "Create funnel intake stored " + chest.getItem(0).getCount() + " in the partial slot and left "
                        + (dropped.isRemoved() ? 0 : dropped.getItem().getCount()) + " of six boxes on the ground");
        dropped.discard();

        chest.clearContent();
        chest.setItem(0, new ItemStack(Items.MAGENTA_SHULKER_BOX, 6));
        level.setBlockAndUpdate(pos, body.setValue(extracting, true));
        connectInventory.invoke(inventory);
        var filtering = blockEntity.getClass().getDeclaredField("filtering");
        filtering.setAccessible(true);
        Object filter = filtering.get(blockEntity);
        filter.getClass().getMethod("setFilter", ItemStack.class).invoke(filter, new ItemStack(Items.MAGENTA_SHULKER_BOX));
        filter.getClass().getField("count").setInt(filter, 6);
        filter.getClass().getField("upTo").setBoolean(filter, false);
        int request = (int) blockEntity.getClass().getMethod("getAmountToExtract").invoke(blockEntity);
        Object mode = blockEntity.getClass().getMethod("getModeToExtract").invoke(blockEntity);
        test.assertTrue(request == 6 && "EXACTLY".equals(mode.toString()),
                "The brass funnel expected an exact six-box request but got " + request + " " + mode);
        var activate = blockEntity.getClass().getDeclaredMethod("activateExtractor");
        activate.setAccessible(true);
        activate.invoke(blockEntity);
        var output = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2),
                entity -> entity.getItem().is(Items.MAGENTA_SHULKER_BOX));
        test.assertTrue(chest.isEmpty() && output.size() == 1 && output.getFirst().getItem().getCount() == 6,
                "Create funnel left " + chest.countItem(Items.MAGENTA_SHULKER_BOX) + " in storage and dropped "
                        + output.stream().mapToInt(entity -> entity.getItem().getCount()).sum() + " boxes");
        output.forEach(ItemEntity::discard);
    }

    static void sendCreativeSlot(GameTestHelper test, ServerPlayer player, int slot, ItemStack stack) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), test.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        try {
            ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(buffer, new ServerboundSetCreativeModeSlotPacket(slot, stack));
            player.connection.handleSetCreativeModeSlot(ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    private static final class CreativeConnection extends ServerGamePacketListenerImpl {
        CreativeConnection(ServerPlayer player) {
            super(player.server, embeddedConnection(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        private static Connection embeddedConnection() {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        @Override
        public void send(Packet<?> packet) {
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
        }
    }

    @GameTest(template = "hopper_counter", batch = "shulker_stacks")
    public static void stackOnlyEmptyShulkerBoxesInPhysicalSlots(GameTestHelper test) throws ReflectiveOperationException {
        var rule = CarpetSettings.stackableShulkerBoxes;
        test.assertTrue(rule.defaultValue.equals("false") && !rule.accepts("1") && !rule.accepts("65")
                && !rule.accepts("invalid"), "Invalid shulker stack limits were permitted");
        String previous = rule.value();
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withSuppressedOutput();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var inventory = player.getInventory();
        var empty = new ItemStack(Items.RED_SHULKER_BOX);
        var chest = new SimpleContainer(9);
        var menu = new ChestMenu(MenuType.GENERIC_9x1, 3, inventory, chest, 1);

        try {
            rule.apply("false");
            test.assertTrue(menu.getSlot(0).getMaxStackSize(empty) == 1, "Empty boxes stack before enabling the rule");
            server.getCommands().performPrefixedCommand(source, "carpet stackableShulkerBoxes 16");
            test.assertTrue(rule.value().equals("16") && menu.getSlot(0).getMaxStackSize(empty) == 16,
                    "The rule or its numeric value was not applied");

            chest.setItem(0, empty.copyWithCount(12));
            menu.setCarried(empty.copyWithCount(4));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            test.assertTrue(chest.getItem(0).getCount() == 16 && menu.getCarried().isEmpty(), "Chest pickup did not merge");

            chest.setItem(0, empty.copyWithCount(4));
            inventory.setItem(8, empty.copyWithCount(12));
            menu.quickMoveStack(player, 0);
            test.assertTrue(chest.getItem(0).isEmpty() && inventory.getItem(8).getCount() == 16,
                    "Shift transfer did not merge into the inventory");
            inventory.setItem(8, empty.copyWithCount(15));
            test.assertTrue(inventory.add(empty.copy()) && inventory.getItem(8).getCount() == 16,
                    "Inventory pickup did not merge with an existing box");

            inventory.clearContent();
            chest.setItem(1, empty.copyWithCount(2));
            chest.setItem(2, empty.copyWithCount(3));
            menu.setCarried(empty.copy());
            menu.clicked(3, 0, ClickType.PICKUP_ALL, player);
            test.assertTrue(menu.getCarried().getCount() == 6, "Double-click did not collect empty boxes");
            menu.setCarried(ItemStack.EMPTY);

            chest.setItem(0, empty.copyWithCount(13));
            test.assertTrue(HopperBlockEntity.addItem(null, chest, empty.copyWithCount(3), Direction.UP).isEmpty()
                    && chest.getItem(0).getCount() == 16, "The hopper did not fill the destination stack");
            var wrapper = new InvWrapper(chest);
            test.assertTrue(wrapper.insertItem(5, empty.copyWithCount(16), false).isEmpty(),
                    "The ordinary container capability rejected a stack of boxes");
            var handler = new ItemStackHandler(1);
            test.assertTrue(handler.insertItem(0, empty.copyWithCount(16), false).isEmpty()
                    && handler.extractItem(0, 16, true).getCount() == 16, "The modded item handler did not stack boxes");

            var filled = empty.copy();
            filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.STONE))));
            var unopened = empty.copy();
            unopened.set(DataComponents.CONTAINER_LOOT, new SeededContainerLoot(ResourceKey.create(Registries.LOOT_TABLE,
                    ResourceLocation.withDefaultNamespace("chests/simple_dungeon")), 0));
            test.assertTrue(menu.getSlot(0).getMaxStackSize(filled) == 1
                    && menu.getSlot(0).getMaxStackSize(unopened) == 1, "A box containing items or loot became stackable");

            BlockPos cauldron = test.absolutePos(new BlockPos(5, 1, 1));
            level.setBlockAndUpdate(cauldron, Blocks.WATER_CAULDRON.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, empty.copyWithCount(3));
            CauldronInteraction.WATER.map().get(Items.RED_SHULKER_BOX).interact(level.getBlockState(cauldron),
                    level, cauldron, player, InteractionHand.MAIN_HAND, player.getMainHandItem());
            test.assertTrue(player.getMainHandItem().is(Items.RED_SHULKER_BOX) && player.getMainHandItem().getCount() == 2
                    && inventory.countItem(Items.SHULKER_BOX) == 1, "Washing a stack did not clean exactly one box");

            rule.apply("true");
            test.assertTrue(menu.getSlot(0).getMaxStackSize(empty) == 64 && !empty.isStackable(),
                    "The 64 limit was missing or changed global item stacking");
            var saved = empty.copyWithCount(64).save(level.registryAccess());
            test.assertTrue(ItemStack.parse(level.registryAccess(), saved).orElseThrow().getCount() == 64,
                    "The inventory stack did not survive serialization");
            if (ModList.get().isLoaded("ae2")) {
                Class<?> itemKey = Class.forName("appeng.api.stacks.AEItemKey");
                Object key = itemKey.getMethod("of", ItemStack.class).invoke(null, empty);
                test.assertTrue(((Integer) itemKey.getMethod("getMaxStackSize").invoke(key)) == 1,
                        "AE2 digital storage inherited the physical stack size");
            }
            rule.apply("false");
            test.assertTrue(handler.getStackInSlot(0).getCount() == 16
                    && handler.insertItem(0, empty.copy(), false).getCount() == 1,
                    "Disabling the rule changed existing stacks or allowed them to grow");
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }
}
