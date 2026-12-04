package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.UUID;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VanillaStackSyncGameTests {
    @GameTest(template = "hopper_counter", batch = "vanilla_stack_sync")
    public static void splitsAndMergesThroughVanillaCreativePackets(GameTestHelper test) {
        var level = test.getLevel();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "PlainCreative"),
                ClientInformation.createDefault());
        var wire = new CaptureConnection(player);
        player.connection = wire;
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        var boxes = CarpetSettings.stackableShulkerBoxes;
        String previousBoxes = boxes.value();
        boolean previousEggs = CarpetSettings.compressedEggs.value();
        boolean previousPearl = CarpetSettings.compressedPearl.value();
        boolean previousBucket = CarpetSettings.compressedBucket.value();
        try {
            boxes.applyForSession("true");
            CarpetSettings.compressedEggs.applyForSession(true);
            CarpetSettings.compressedPearl.applyForSession(true);
            CarpetSettings.compressedBucket.applyForSession(true);
            ItemStack named = new ItemStack(Items.EGG);
            named.set(DataComponents.MAX_STACK_SIZE, 12);
            CompoundTag extra = new CompoundTag();
            extra.putString("preserve", "existing");
            named.set(DataComponents.CUSTOM_DATA, CustomData.of(extra));

            for (ItemStack prototype : List.of(new ItemStack(Items.MAGENTA_SHULKER_BOX),
                    new ItemStack(Items.EGG), new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.BUCKET), named)) {
                verifySplitAndMerge(test, player, wire, prototype);
            }
            ItemStack filled = new ItemStack(Items.MAGENTA_SHULKER_BOX);
            filled.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))));
            player.getInventory().setItem(0, filled);
            player.getInventory().setItem(1, new ItemStack(Items.WATER_BUCKET));
            player.inventoryMenu.broadcastFullState();
            int first = InventoryMenu.USE_ROW_SLOT_START;
            test.assertTrue(ItemStack.matches(wire.content.getItems().get(first), filled)
                            && wire.content.getItems().get(first + 1).getMaxStackSize() == 1,
                    "A filled box or bucket was projected as compressed");

            player.getInventory().setItem(0, new ItemStack(Items.BUCKET, 32));
            player.inventoryMenu.setCarried(new ItemStack(Items.BUCKET, 20));
            player.inventoryMenu.broadcastChanges();
            test.assertTrue(wire.carried != null && wire.carried.getItem().getMaxStackSize() == 64
                            && wire.carried.getItem().getCount() == 20, "Incremental cursor update lost the limit");
            CarpetSettings.compressedBucket.applyForSession(false);
            player.inventoryMenu.broadcastFullState();
            test.assertTrue(wire.content.getItems().get(first).getCount() == 32
                            && wire.content.getItems().get(first).getMaxStackSize() == 16
                            && wire.content.getCarriedItem().getMaxStackSize() == 16,
                    "Turning off compression changed the count or kept its preview");
        } finally {
            player.inventoryMenu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();
            boxes.applyForSession(previousBoxes);
            CarpetSettings.compressedEggs.applyForSession(previousEggs);
            CarpetSettings.compressedPearl.applyForSession(previousPearl);
            CarpetSettings.compressedBucket.applyForSession(previousBucket);
        }
        test.succeed();
    }

    private static void verifySplitAndMerge(GameTestHelper test, ServerPlayer player, CaptureConnection wire, ItemStack prototype) {
        int first = InventoryMenu.USE_ROW_SLOT_START;
        var inventory = player.getInventory();
        inventory.setItem(0, prototype.copyWithCount(64));
        inventory.setItem(1, ItemStack.EMPTY);
        player.initInventoryMenu();
        try (var buffers = new PacketBuffers(test)) {
            ClientboundContainerSetContentPacket.STREAM_CODEC.encode(buffers.buffer, wire.content);
            var packet = ClientboundContainerSetContentPacket.STREAM_CODEC.decode(buffers.buffer);
            ItemStack display = packet.getItems().get(first);
            test.assertTrue(display.getCount() == 64 && display.getMaxStackSize() == 64,
                    "The vanilla packet left " + prototype.getItem() + " capped at " + display.getMaxStackSize());
            test.assertTrue(ItemStack.isSameItemSameComponents(inventory.getItem(0), prototype),
                    "The packet changed the server stack components");

            var view = new SimpleContainer(2);
            view.setItem(0, display);
            Slot right = new Slot(view, 1, 0, 0) {
                @Override
                public int getMaxStackSize(ItemStack stack) {
                    return Math.min(getMaxStackSize(), stack.getMaxStackSize());
                }
            };
            ItemStack half = view.removeItem(0, 32);
            test.assertTrue(right.safeInsert(half).isEmpty() && right.getItem().getCount() == 32,
                    "A vanilla destination could not accept the split half");
            buffers.sendCreative(player, first, view.getItem(0));
            buffers.sendCreative(player, first + 1, view.getItem(1));

            test.assertTrue(inventory.getItem(0).getCount() == 32 && inventory.getItem(1).getCount() == 32
                            && ItemStack.isSameItemSameComponents(inventory.getItem(1), prototype),
                    "The creative split did not preserve counts or original components on the server");
            test.assertTrue(right.safeInsert(view.removeItem(0, 32)).isEmpty() && right.getItem().getCount() == 64,
                    "A vanilla destination could not merge the two halves");
            buffers.sendCreative(player, first, ItemStack.EMPTY);
            buffers.sendCreative(player, first + 1, right.getItem());
            test.assertTrue(inventory.getItem(0).isEmpty() && inventory.getItem(1).getCount() == 64
                            && ItemStack.isSameItemSameComponents(inventory.getItem(1), prototype),
                    "The creative merge did not restore the original components");
        }
    }

    private static final class PacketBuffers implements AutoCloseable {
        private final RegistryFriendlyByteBuf buffer;

        private PacketBuffers(GameTestHelper test) {
            buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), test.getLevel().registryAccess(), ConnectionType.OTHER);
        }

        private void sendCreative(ServerPlayer player, int index, ItemStack stack) {
            buffer.clear();
            ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.encode(buffer, new ServerboundSetCreativeModeSlotPacket(index, stack));
            player.connection.handleSetCreativeModeSlot(ServerboundSetCreativeModeSlotPacket.STREAM_CODEC.decode(buffer));
        }

        @Override
        public void close() {
            buffer.release();
        }
    }

    private static final class CaptureConnection extends ServerGamePacketListenerImpl {
        private ClientboundContainerSetContentPacket content;
        private ClientboundContainerSetSlotPacket carried;

        private CaptureConnection(ServerPlayer player) {
            super(player.server, connection(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        private static Connection connection() {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        @Override
        public void send(Packet<?> packet) {
            if (packet instanceof ClientboundContainerSetContentPacket initial) {
                content = initial;
            } else if (packet instanceof ClientboundContainerSetSlotPacket slot && slot.getContainerId() == -1) {
                carried = slot;
            }
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            send(packet);
        }
    }
}
