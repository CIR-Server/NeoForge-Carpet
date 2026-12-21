package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.rules.r1.worldA.CollectingNeighborUpdaterAccessor;
import neoforge_carpet.mixin.rules.r1.worldA.Level_neighborUpdaterAccess;
import neoforge_carpet.rules.r1.R1InteractionRules;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.network.CreateDeckMotionPayload;
import neoforge_carpet.client.BotEquipmentMenuView;
import neoforge_carpet.player.BotInventoryMenu;
import neoforge_carpet.player.BotInventoryAction;
import neoforge_carpet.player.BotInventoryPage;
import neoforge_carpet.player.BotInventoryUi;
import neoforge_carpet.player.BotRoster;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.FakePlayerNetHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.network.ServerPlayerConnection;
import net.minecraft.server.players.UserWhiteListEntry;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PlayerGameTests {
    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void playerCommandsAndUiGuard(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var playerList = server.getPlayerList();
        BlockPos start = new BlockPos(2, 2, 1);
        BlockPos lever = new BlockPos(2, 2, 3);
        test.setBlock(start.below(), Blocks.STONE);
        test.setBlock(lever.below(), Blocks.STONE);
        test.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.SOUTH));
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level)
                .withPosition(Vec3.atBottomCenterOf(test.absolutePos(start)));
        var target = server.getCommands().getDispatcher().findNode(List.of("player", "player"));
        for (String name : List.of("spawn", "kill", "shadow", "stop", "use", "attack", "jump", "move", "look", "turn",
                "sneak", "unsneak", "sprint", "unsprint", "drop", "dropStack", "swapHands", "mount", "dismount",
                "hotbar", "inventory", "refill")) {
            test.assertTrue(target != null && target.getChild(name) != null, "Missing /player " + name);
        }
        command(source, "player ActionBot spawn in survival");
        ServerPlayer spawned = playerList.getPlayerByName("ActionBot");
        test.assertTrue(spawned instanceof CarpetPlayer && spawned.connection instanceof FakePlayerNetHandler,
                "Spawn did not create a full online player with a headless connection");
        CarpetPlayer bot = (CarpetPlayer) spawned;
        try {
            var dispatcher = server.getCommands().getDispatcher();
            test.assertTrue(dispatcher.execute("player ActionBot dropstack continue", source) > 0
                    && dispatcher.execute("player ActionBot dropStack stop", source) > 0,
                    "Legacy player action did not execute");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
            throw new AssertionError("Cannot execute legacy player action", ex);
        }
        test.assertTrue(bot.openMenu(new SimpleMenuProvider((id, inventory, player) -> {
            throw new AssertionError("A fake player must not construct a GUI menu");
        }, Component.literal("Checking menu"))).isEmpty(), "Fake player accepted an ordinary menu");
        bot.openItemGui(new ItemStack(Items.WRITTEN_BOOK), InteractionHand.MAIN_HAND);
        test.assertTrue(bot.containerMenu == bot.inventoryMenu, "Fake player switched its inventory menu");
        verifyOptionalMods(test, bot);
        bot.actions().lookAt(Vec3.atCenterOf(test.absolutePos(lever)).add(0, -.25, 0));
        command(source, "player ActionBot use once");
        test.runAfterDelay(4, () -> {
            test.assertBlockProperty(lever, LeverBlock.POWERED, true);
            command(source, "player ActionBot hotbar 2");
            test.assertTrue(bot.getInventory().selected == 1, "Hotbar command did not change the selected slot");
            command(source, "player ActionBot refill true");
            bot.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS));
            bot.getInventory().setItem(20, new ItemStack(Items.OAK_PLANKS, 3));
            BlockPos support = new BlockPos(3, 1, 2);
            test.setBlock(support, Blocks.STONE);
            bot.actions().lookAt(Vec3.atBottomCenterOf(test.absolutePos(support.above())).add(0, .02, 0));
            command(source, "player ActionBot use once");
        });
        test.runAfterDelay(8, () -> {
            test.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(3, 2, 2));
            test.assertTrue(bot.getMainHandItem().getCount() == 3 && bot.getInventory().getItem(20).isEmpty(),
                    "Consumed placement item did not refill from the main inventory");
            command(source, "player ActionBot kill");
        });
        test.runAfterDelay(11, () -> {
            test.assertTrue(playerList.getPlayerByName("ActionBot") == null, "Kill left a fake player registered");
            test.succeed();
        });
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void inventoryButtonsAndSorting(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var server = level.getServer();
        Vec3 pos = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        test.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        CarpetPlayer bot = CarpetPlayer.spawn(level, profile("StorageBot"), pos, 0, 0, GameType.SURVIVAL, false);
        ServerPlayer viewer = new ServerPlayer(server, level, profile("StorageViewer"), ClientInformation.createDefault());
        ViewerConnection connection = new ViewerConnection(viewer);
        viewer.connection = connection;
        viewer.setPos(pos.add(1, 0, 0));
        CarpetLanguage.setPreference(viewer, CarpetLanguage.byCode("zh_cn"));
        String oldPermission = NeoForgeCarpet.playerCommandPermission();
        try {
            NeoForgeCarpet.setPlayerCommandPermission("false");
            connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(bot, false, InteractionHand.MAIN_HAND));
            test.assertTrue(connection.menuPackets == 0, "Right-click bypassed fake-player management permissions");

            NeoForgeCarpet.setPlayerCommandPermission("true");
            viewer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PAPER));
            bot.getInventory().selected = 4;
            bot.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COPPER_INGOT, 3));
            connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(bot, false,
                    InteractionHand.MAIN_HAND, new Vec3(0, .8, 0)));
            var click = ServerboundInteractPacket.createInteractionPacket(bot, false, InteractionHand.MAIN_HAND);
            connection.handleInteract(click);
            connection.handleInteract(click);
            connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(bot, false, InteractionHand.OFF_HAND));
            test.assertTrue(connection.menuPackets == 1 && viewer.containerMenu instanceof BotInventoryMenu,
                    "A regular right-click with an item in hand did not open exactly one inventory");
            test.assertTrue(viewer.getMainHandItem().is(Items.PAPER), "Opening the inventory consumed a held item");
            viewer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            assertStockMenu(test, connection.lastMenu);
            var hintPackets = connection.packets.stream().filter(ClientboundUpdateAdvancementsPacket.class::isInstance)
                    .map(ClientboundUpdateAdvancementsPacket.class::cast).toList();
            test.assertTrue(hintPackets.size() == 2, "The vanilla inventory must show and clear its installation hint");
            var hint = hintPackets.getFirst().getAdded().getFirst();
            var display = hint.value().display().orElseThrow();
            test.assertTrue(display.getTitle().getString().equals("安装NeoForge Carpet可以查看假人装备，饰品和动作")
                            && display.shouldShowToast() && !display.shouldAnnounceChat()
                            && hintPackets.getFirst().getProgress().get(hint.id()).isDone()
                            && hintPackets.getLast().getRemoved().contains(hint.id()),
                    "The localized installation toast was missing or left an advancement entry");
            BotInventoryMenu bag = (BotInventoryMenu) viewer.containerMenu;
            ClientboundContainerSetContentPacket initial = connection.packets.stream()
                    .filter(ClientboundContainerSetContentPacket.class::isInstance)
                    .map(ClientboundContainerSetContentPacket.class::cast)
                    .filter(packet -> packet.getContainerId() == connection.lastMenu.getContainerId())
                    .findFirst().orElseThrow();
            ChestMenu mirror = BotInventoryPage.BAG.menuType().create(bag.containerId, viewer.getInventory());
            mirror.initializeContents(initial.getStateId(), initial.getItems(), initial.getCarriedItem());
            test.assertTrue(initial.getItems().size() == 72
                            && bag.getSlot(31).container == bot.getInventory()
                            && ItemStack.matches(mirror.getSlot(31).getItem(), bot.getMainHandItem())
                            && mirror.getSlot(31).getItem().getCount() == 3,
                    "The first vanilla content packet did not expose the bot's held hotbar stack");
            test.assertTrue(!bag.clickMenuButton(viewer, BotInventoryPage.EQUIPMENT.ordinal())
                    && !bag.clickMenuButton(viewer, BotInventoryPage.ACTIONS.ordinal()),
                    "Client missing the UI could open protected pages");
            bot.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            viewer.getInventory().setItem(9, new ItemStack(Items.DIAMOND_HELMET));
            viewer.getInventory().setItem(10, new ItemStack(Items.TOTEM_OF_UNDYING));
            bag.clicked(36, 0, ClickType.QUICK_MOVE, viewer);
            bag.clicked(37, 0, ClickType.QUICK_MOVE, viewer);
            test.assertTrue(bag.getSlot(0).getItem().is(Items.DIAMOND_HELMET)
                    && bag.getSlot(1).getItem().is(Items.TOTEM_OF_UNDYING), "Shift-click did not target the main bag");
            bag.clicked(0, 0, ClickType.PICKUP, viewer);
            bag.clicked(2, 0, ClickType.PICKUP, viewer);
            bag.clicked(1, 0, ClickType.SWAP, viewer);
            bag.clicked(2, 0, ClickType.QUICK_MOVE, viewer);
            test.assertTrue(bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
                    && bot.getOffhandItem().is(Items.SHIELD) && !bot.refillEnabled(),
                    "Sorting clicked equipment or executed an action");

            connection.enableCustomPages();
            test.assertTrue(bag.clickMenuButton(viewer, BotInventoryPage.EQUIPMENT.ordinal()), "Equipment page did not open");
            test.assertTrue(connection.menuPackets == 2 && connection.closePackets == 0,
                    "Switching to Equipment closed the client screen first");
            test.assertTrue(connection.packets.stream().filter(ClientboundUpdateAdvancementsPacket.class::isInstance).count() == 2,
                    "The modded equipment page sent an installation hint");
            BotInventoryMenu gear = (BotInventoryMenu) viewer.containerMenu;
            test.assertTrue(gear.getSlot(0).getItem().is(Items.IRON_HELMET)
                    && gear.getSlot(4).getItem().is(Items.SHIELD)
                    && gear.getSlot(0).getNoItemIcon().getSecond().equals(InventoryMenu.EMPTY_ARMOR_SLOT_HELMET)
                    && gear.getSlot(4).getNoItemIcon().getSecond().equals(InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD)
                    && !gear.getSlot(5).isActive(), "Equipment page did not expose the original equipment slots");
            gear.clicked(0, 0, ClickType.QUICK_MOVE, viewer);
            gear.clicked(4, 0, ClickType.QUICK_MOVE, viewer);
            test.assertTrue(gear.getCarried().isEmpty() && bot.getOffhandItem().is(Items.SHIELD)
                    && bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                    "An ordinary quick-move packet took equipment out of a gear slot");

            int firstViewerSlot = BotInventoryPage.EQUIPMENT.storageSlots();
            var gearView = new BotEquipmentMenuView(gear.containerId, viewer.getInventory(), List.of());
            test.assertTrue(gear.getSlot(4).x == 33 && gear.getSlot(4).y == gear.getSlot(3).y
                    && gear.getSlot(firstViewerSlot).y == bag.getSlot(BotInventoryPage.BAG.storageSlots()).y
                    && gear.getSlot(4).x == gearView.getSlot(4).x && gear.getSlot(4).y == gearView.getSlot(4).y
                    && gear.getSlot(firstViewerSlot).y == gearView.getSlot(firstViewerSlot).y,
                    "The offhand or player inventory was outside the compact equipment layout");
            int shiftEquipment = BotInventoryPage.SHIFT_EQUIPMENT;
            viewer.getInventory().setItem(9, new ItemStack(Items.DIAMOND_BOOTS));
            gear.clicked(firstViewerSlot, 0, ClickType.QUICK_MOVE, viewer);
            test.assertTrue(bot.getItemBySlot(EquipmentSlot.FEET).isEmpty(),
                    "An ordinary quick-move packet equipped the bot's boots");
            test.assertTrue(gear.clickMenuButton(viewer, shiftEquipment + firstViewerSlot)
                    && bot.getItemBySlot(EquipmentSlot.FEET).is(Items.DIAMOND_BOOTS)
                    && viewer.getInventory().getItem(9).isEmpty(), "Shift-click did not equip the boots");
            test.assertTrue(gear.clickMenuButton(viewer, shiftEquipment + 3)
                    && bot.getItemBySlot(EquipmentSlot.FEET).isEmpty()
                    && viewer.getInventory().contains(new ItemStack(Items.DIAMOND_BOOTS)),
                    "Shift-click did not return the boots to the viewer");

            gear.setCarried(new ItemStack(Items.STICK));
            gear.clicked(0, 0, ClickType.PICKUP, viewer);
            test.assertTrue(gear.getCarried().is(Items.STICK) && bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                    "The native armor slot accepted an item for the wrong slot");

            ItemStack helmet = new ItemStack(Items.GOLDEN_HELMET);
            helmet.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.BINDING_CURSE), 1);
            gear.setCarried(helmet);
            gear.clicked(0, 0, ClickType.PICKUP, viewer);
            test.assertTrue(gear.getCarried().is(Items.IRON_HELMET)
                    && bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
                    "Direct equipment click did not swap the helmet");
            test.assertTrue(!gear.clickMenuButton(viewer, BotInventoryPage.ACTIONS.ordinal()), "Page switch lost the carried stack");
            assertUiFeedback(test, connection, "finish_transfer", "请先把光标上的物品放进槽位，再切换页面。");
            gear.setCarried(ItemStack.EMPTY);
            gear.clicked(0, 0, ClickType.PICKUP, viewer);
            test.assertTrue(gear.getCarried().isEmpty() && bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
                    "A survival viewer removed a helmet with Binding Curse");
            test.assertTrue(!gear.clickMenuButton(viewer, shiftEquipment)
                    && bot.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
                    "Shift-click removed a helmet with Binding Curse");
            bot.tick();
            test.assertTrue(bot.getArmorValue() >= 2, "The equipped helmet did not give the bot armor");

            gear.clicked(4, 0, ClickType.PICKUP, viewer);
            test.assertTrue(gear.getCarried().is(Items.SHIELD) && bot.getOffhandItem().isEmpty(),
                    "Direct equipment click did not pick up the offhand item");
            gear.clicked(4, 0, ClickType.PICKUP, viewer);
            test.assertTrue(gear.getCarried().isEmpty() && bot.getOffhandItem().is(Items.SHIELD),
                    "Direct equipment click did not put the shield into the offhand");
            gear.setCarried(new ItemStack(Items.STICK, 5));
            gear.clicked(4, 0, ClickType.PICKUP, viewer);
            gear.setCarried(new ItemStack(Items.STICK));
            gear.clicked(54, 0, ClickType.PICKUP_ALL, viewer);
            test.assertTrue(gear.getCarried().getCount() == 1 && bot.getOffhandItem().getCount() == 5,
                    "Double-click collection pulled items out of an equipment slot");
            gear.setCarried(ItemStack.EMPTY);
            if (ModList.get().isLoaded("aeronautics_curios_compat")) {
                verifyCuriosEquipment(test, viewer, bot, gear, connection.lastMenu);
            }
            viewer.closeContainer();
            test.assertTrue(connection.closePackets == 1, "Explicitly closing the inventory did not close the client screen");
            test.assertTrue(BotInventoryMenu.open(viewer, bot) == 1, "Could not reopen bot inventory");
            bag = (BotInventoryMenu) viewer.containerMenu;
            test.assertTrue(!action(bag, viewer, BotInventoryAction.REFILL, 0, 0)
                    && bag.clickMenuButton(viewer, BotInventoryPage.ACTIONS.ordinal()), "Action opened from an inventory click");
            test.assertTrue(connection.closePackets == 1, "Switching to Actions closed the client screen first");
            BotInventoryMenu actions = (BotInventoryMenu) viewer.containerMenu;
            actions.clicked(0, 0, ClickType.PICKUP, viewer);
            test.assertTrue(!bot.refillEnabled() && action(actions, viewer, BotInventoryAction.REFILL, 0, 0)
                    && bot.refillEnabled(), "Action button did not run independently of slots");
            assertUiFeedback(test, connection, "action.done.refill_on", "自动补货已开启");
            verifyActionForm(test, viewer, bot, actions);
            var whitelist = server.getPlayerList().getWhiteList();
            whitelist.add(new UserWhiteListEntry(bot.getGameProfile()));
            try {
                test.assertTrue(!actions.stillValid(viewer) && !action(actions, viewer, BotInventoryAction.REFILL, 0, 0),
                        "An open inventory stayed accessible after the bot was whitelisted");
            } finally {
                whitelist.remove(bot.getGameProfile());
            }
            test.assertTrue(actions.clickMenuButton(viewer, BotInventoryPage.BAG.ordinal())
                    && connection.closePackets == 1, "Switching back to Inventory closed the client screen first");
        } finally {
            viewer.closeContainer();
            NeoForgeCarpet.setPlayerCommandPermission(oldPermission);
            bot.kill();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void mcdrBotCommands(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        String name = "bot_mcdrtest";
        Vec3 pos = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        PortGameTests.RecordingSource console = new PortGameTests.RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(console).withLevel(level);
        command(source, String.format(Locale.ROOT, "player %s spawn at %.3f %.3f %.3f facing 90 0 in %s",
                name, pos.x, pos.y, pos.z, level.dimension().location()));
        test.assertTrue(server.getPlayerList().getPlayerByName(name) instanceof CarpetPlayer,
                "The Bot plugin's spawn command did not create a fake player");
        console.clear();
        command(source, "list");
        test.assertTrue(console.contains(name), "MinecraftDataAPI's list command did not show the bot");
        console.clear();
        command(source, "data get entity " + name);
        test.assertTrue(console.contains("Pos:") && console.contains("Rotation:") && console.contains("Dimension:"),
                "MinecraftDataAPI could not read the bot's position, rotation, and dimension");
        command(source, "player " + name + " kill");
        test.runAfterDelay(4, () -> {
            test.assertTrue(server.getPlayerList().getPlayerByName(name) == null,
                    "The Bot plugin's kill command did not remove the fake player");
            test.succeed();
        });
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void fakeInventoryClearPolicy(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var players = server.getPlayerList();
        var source = server.createCommandSourceStack().withLevel(level)
                .withPosition(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2))));
        String name = "ClearInvPolicy";
        String neverClear = "NoClearInvPolicy";
        String previousMode = NeoForgeCarpet.fakePlayerClearInventory();
        ServerPlayer viewer = new ServerPlayer(server, level, profile("ClearInvViewer"), ClientInformation.createDefault());
        ViewerConnection observer = new ViewerConnection(viewer);
        viewer.connection = observer;
        Consumer<PlayerEvent.PlayerLoggedInEvent> loginKit = event -> {
            giveTestLoginKit(event, name, neverClear);
            if (event.getEntity() instanceof CarpetPlayer bot && bot.getScoreboardName().equals(name)
                    && NeoForgeCarpet.fakePlayerClearInventory().equals("true")) {
                trackPlayer(bot, observer);
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, loginKit);
        try {
            command(source, "carpet fakePlayerClearInventory firstSpawn");
            CarpetPlayer first = spawnTestBot(test, source, name);
            test.assertTrue(first.getInventory().isEmpty(), "First spawn kept the items awarded during login");
            first.getInventory().setItem(0, new ItemStack(Items.COPPER_INGOT, 3));
            first.getEnderChestInventory().setItem(0, new ItemStack(Items.PAPER));
            players.disconnectAllPlayersWithProfile(first.getGameProfile());
            var dataPath = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(first.getUUID() + ".dat");
            test.assertTrue(Files.isRegularFile(dataPath), "Disconnecting did not save the player's data");

            CarpetPlayer returning = spawnTestBot(test, source, name);
            test.assertTrue(returning.getMainHandItem().is(Items.COPPER_INGOT)
                    && returning.getMainHandItem().getCount() == 3 && returning.getOffhandItem().is(Items.TORCH),
                    "firstSpawn removed items from a returning player");
            players.disconnectAllPlayersWithProfile(returning.getGameProfile());

            command(source, "carpet fakePlayerClearInventory true");
            CarpetPlayer cleared = spawnTestBot(test, source, name);
            test.assertTrue(cleared.getInventory().isEmpty() && cleared.getEnderChestInventory().getItem(0).is(Items.PAPER),
                    "true did not clear the vanilla inventory, or also erased the ender chest");
            var equipment = observer.packets.stream().filter(ClientboundSetEquipmentPacket.class::isInstance)
                    .map(ClientboundSetEquipmentPacket.class::cast)
                    .filter(packet -> packet.getEntity() == cleared.getId()).toList();
            test.assertTrue(equipment.size() == 2
                            && equipment.getFirst().getSlots().stream().anyMatch(slot ->
                                    slot.getFirst() == EquipmentSlot.MAINHAND && slot.getSecond().is(Items.COPPER_INGOT))
                            && equipment.getLast().getSlots().stream().anyMatch(slot ->
                                    slot.getFirst() == EquipmentSlot.MAINHAND && slot.getSecond().isEmpty()),
                    "A tracking client never received the equipment clear after the spawn snapshot");

            command(source, "carpet fakePlayerClearInventory false");
            CarpetPlayer kept = spawnTestBot(test, source, neverClear);
            test.assertTrue(kept.getInventory().getItem(1).is(Items.EMERALD)
                    && kept.getInventory().getItem(10).is(Items.PAPER)
                    && kept.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)
                    && kept.getOffhandItem().is(Items.TORCH), "false cleared items on a new player's first login");
        } finally {
            NeoForge.EVENT_BUS.unregister(loginKit);
            NeoForgeCarpet.setFakePlayerClearInventory(previousMode);
            disconnectTestBot(test, name);
            disconnectTestBot(test, neverClear);
            ((EmbeddedChannel) observer.getConnection().channel()).finishAndReleaseAll();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void whitelistInventoryProtection(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var players = server.getPlayerList();
        var whitelist = players.getWhiteList();
        Vec3 position = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        CommandSourceStack source = server.createCommandSourceStack().withLevel(level).withPosition(position);
        String name = "WhitelistInvBot";
        String spawn = "player " + name + " spawn";
        GameProfile whitelistAlias = new GameProfile(UUID.randomUUID(), name.toUpperCase(Locale.ROOT));
        GameProfile whitelistAccount = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        String previousMode = NeoForgeCarpet.fakePlayerClearInventory();
        String previousPermission = NeoForgeCarpet.playerCommandPermission();
        boolean previousWhitelistRule = NeoForgeCarpet.allowSpawningWhitelistedPlayers();
        Consumer<PlayerEvent.PlayerLoggedInEvent> loginKit = event -> giveTestLoginKit(event, name);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, loginKit);
        try {
            command(source, "carpet commandPlayer true");
            command(source, "carpet allowSpawningWhitelistedPlayers false");
            command(source, "carpet fakePlayerClearInventory true");
            whitelist.add(new UserWhiteListEntry(whitelistAlias));
            command(source, spawn);
            test.assertTrue(players.getPlayerByName(name) == null, "Different UUID or case bypassed the whitelist spawn rule");
            whitelist.remove(whitelistAlias);
            whitelist.add(new UserWhiteListEntry(whitelistAccount));
            command(source, spawn);
            test.assertTrue(players.getPlayerByName(name) == null, "An operator bypassed the disabled whitelist spawn rule");

            command(source, "carpet allowSpawningWhitelistedPlayers true");
            command(source.withPermission(0), spawn);
            test.assertTrue(players.getPlayerByName(name) == null, "A non-operator spawned a whitelisted account");
            CarpetPlayer first = spawnTestBot(test, source, name);
            test.assertTrue(first.getOffhandItem().is(Items.TORCH), "Clearing ran on the first spawn of a whitelisted account");
            first.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 12));
            players.disconnectAllPlayersWithProfile(first.getGameProfile());
            CarpetPlayer bot = spawnTestBot(test, source, name);
            test.assertTrue(bot.getMainHandItem().is(Items.DIAMOND) && bot.getMainHandItem().getCount() == 12,
                    "true erased previously saved items from a whitelisted account");

            ServerPlayer viewer = new ServerPlayer(server, level, profile("WhitelistViewer"), ClientInformation.createDefault());
            ViewerConnection connection = new ViewerConnection(viewer);
            viewer.connection = connection;
            viewer.setPos(bot.position().add(1, 0, 0));
            connection.handleInteract(ServerboundInteractPacket.createInteractionPacket(bot, false, InteractionHand.MAIN_HAND));
            test.assertTrue(connection.menuPackets == 0, "Right-click opened a whitelisted account's inventory");
            command(viewer.createCommandSourceStack().withPermission(4), "player " + name + " inventory");
            test.assertTrue(connection.menuPackets == 0 && viewer.containerMenu == viewer.inventoryMenu,
                    "An operator opened a whitelist inventory by command");
        } finally {
            NeoForge.EVENT_BUS.unregister(loginKit);
            whitelist.remove(whitelistAlias);
            whitelist.remove(whitelistAccount);
            NeoForgeCarpet.setFakePlayerClearInventory(previousMode);
            NeoForgeCarpet.setPlayerCommandPermission(previousPermission);
            NeoForgeCarpet.setAllowSpawningWhitelistedPlayers(previousWhitelistRule);
            disconnectTestBot(test, name);
        }
        test.succeed();
    }

    private static void giveTestLoginKit(PlayerEvent.PlayerLoggedInEvent event, String... recipients) {
        if (event.getEntity() instanceof CarpetPlayer bot && List.of(recipients).contains(bot.getScoreboardName())) {
            bot.getInventory().setItem(1, new ItemStack(Items.EMERALD));
            bot.getInventory().setItem(10, new ItemStack(Items.PAPER));
            bot.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
        }
    }

    private static CarpetPlayer spawnTestBot(GameTestHelper test, CommandSourceStack source, String name) {
        command(source, "player " + name + " spawn in survival");
        ServerPlayer player = source.getServer().getPlayerList().getPlayerByName(name);
        test.assertTrue(player instanceof CarpetPlayer, "Unable to spawn " + name);
        return (CarpetPlayer) player;
    }

    private static void disconnectTestBot(GameTestHelper test, String name) {
        var players = test.getLevel().getServer().getPlayerList();
        if (players.getPlayerByName(name) instanceof CarpetPlayer bot) {
            players.disconnectAllPlayersWithProfile(bot.getGameProfile());
        }
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void siliconeNamingAndInventoryRules(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var players = server.getPlayerList();
        Vec3 pos = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        var source = server.createCommandSourceStack().withLevel(level).withPosition(pos);
        String prefix = CarpetSettings.fakePlayerNamePrefix.value();
        String suffix = CarpetSettings.fakePlayerNameSuffix.value();
        boolean inventoryAllowed = CarpetSettings.openFakePlayerInventory.value();
        String enderChestRule = CarpetSettings.openFakePlayerEnderChest.value();
        String permission = NeoForgeCarpet.playerCommandPermission();
        String name = "bot_RuleBot_fake";
        String preAffixed = "BOT_New_FAKE";
        GameProfile protectedAccount = null;
        try {
            command(source, "carpet commandPlayer true");
            command(source, "carpet fakePlayerNamePrefix bot_");
            command(source, "carpet fakePlayerNameSuffix _fake");
            command(source, "carpet fakePlayerNamePrefix two words");
            test.assertTrue(CarpetSettings.fakePlayerNamePrefix.value().equals("bot_"),
                    "Invalid affix overrode the previous rule");
            command(source, "player RuleBot spawn");
            test.assertTrue(players.getPlayerByName(name) instanceof CarpetPlayer, "Spawn did not apply the two affixes");
            var bot = (CarpetPlayer) players.getPlayerByName(name);
            command(source, "player " + preAffixed + " spawn");
            test.assertTrue(players.getPlayerByName(preAffixed) instanceof CarpetPlayer,
                    "The rule reapplied an existing affix with different case");
            String longName = "abcdefghijklmnopqrstuvwxyz0123456789";
            command(source, "player " + longName + " spawn");
            test.assertTrue(players.getPlayerByName("bot_" + longName + "_fake") == null,
                    "The name length check ignored the affixes");

            var viewer = new ServerPlayer(server, level, profile("RuleBotViewer"), ClientInformation.createDefault());
            var connection = new ViewerConnection(viewer);
            viewer.connection = connection;
            viewer.setPos(pos.add(1, 0, 0));
            var click = ServerboundInteractPacket.createInteractionPacket(bot, false, InteractionHand.MAIN_HAND);
            var sneak = ServerboundInteractPacket.createInteractionPacket(bot, true, InteractionHand.MAIN_HAND);
            command(source, "carpet openFakePlayerInventory true");
            connection.handleInteract(click);
            test.assertTrue(viewer.containerMenu instanceof BotInventoryMenu, "The rule did not allow regular right-click");
            var bag = viewer.containerMenu;
            command(source, "carpet openFakePlayerInventory false");
            test.assertTrue(!bag.stillValid(viewer), "An open inventory stayed valid after the rule was disabled");
            viewer.closeContainer();
            int openedMenus = connection.menuPackets;
            connection.handleInteract(click);
            command(viewer.createCommandSourceStack(), "player " + name + " inventory");
            test.assertTrue(connection.menuPackets == openedMenus, "Right-click or command bypassed the disabled rule");

            command(source, "carpet openFakePlayerEnderChest ender_chest");
            connection.handleInteract(sneak);
            test.assertTrue(connection.menuPackets == openedMenus, "An empty hand bypassed the ender chest requirement");
            viewer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ENDER_CHEST));
            bot.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 2));
            connection.handleInteract(sneak);
            test.assertTrue(viewer.containerMenu instanceof ChestMenu chest && chest.getRowCount() == 3
                            && chest.getContainer() == bot.getEnderChestInventory()
                            && chest.getSlot(0).getItem().getCount() == 2,
                    "Sneak-right-click did not open the real ender chest through a vanilla menu");
            command(source, "carpet openFakePlayerEnderChest true");
            viewer.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            viewer.closeContainer();
            connection.handleInteract(sneak);
            var enderChest = viewer.containerMenu;
            test.assertTrue(enderChest instanceof ChestMenu && enderChest.stillValid(viewer),
                    "The true rule required an ender chest item");
            protectedAccount = bot.getGameProfile();
            players.getWhiteList().add(new UserWhiteListEntry(protectedAccount));
            test.assertTrue(!enderChest.stillValid(viewer), "An open ender chest bypassed whitelist protection");
            viewer.closeContainer();
            openedMenus = connection.menuPackets;
            connection.handleInteract(sneak);
            test.assertTrue(connection.menuPackets == openedMenus, "Sneak-right-click opened a protected ender chest");
        } finally {
            if (protectedAccount != null) players.getWhiteList().remove(protectedAccount);
            disconnectTestBot(test, name);
            disconnectTestBot(test, preAffixed);
            CarpetSettings.fakePlayerNamePrefix.applyForSession(prefix);
            CarpetSettings.fakePlayerNameSuffix.applyForSession(suffix);
            CarpetSettings.openFakePlayerInventory.applyForSession(inventoryAllowed);
            CarpetSettings.openFakePlayerEnderChest.applyForSession(enderChestRule);
            CarpetSettings.commandPlayer.applyForSession(permission);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void siliconeRestockAndSpawnMotion(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        BlockPos start = new BlockPos(2, 2, 1);
        BlockPos support = new BlockPos(3, 1, 2);
        test.setBlock(start.below(), Blocks.STONE);
        test.setBlock(support, Blocks.STONE);
        var source = server.createCommandSourceStack().withLevel(level)
                .withPosition(Vec3.atBottomCenterOf(test.absolutePos(start)));
        boolean refill = CarpetSettings.fakePlayerAutoReplenishment.value();
        boolean shulker = CarpetSettings.fakePlayerAutoReplenishmentFromShulkerBox.value();
        boolean motion = CarpetSettings.fakePlayerSpawnNoKnockback.value();
        String name = "RestockRuleBot";
        Consumer<PlayerEvent.PlayerLoggedInEvent> causeMotion = event -> {
            if (event.getEntity().getScoreboardName().equals(name)) {
                event.getEntity().setDeltaMovement(.4, -.6, 0);
                event.getEntity().setRemainingFireTicks(20);
                event.getEntity().fallDistance = 3;
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, causeMotion);
        try {
            command(source, "carpet fakePlayerAutoReplenishment true");
            command(source, "carpet fakePlayerAutoReplenishmentFromShulkerBox true");
            command(source, "carpet fakePlayerSpawnNoKnockback true");
            CarpetPlayer bot = spawnTestBot(test, source, name);
            test.assertTrue(bot.getDeltaMovement().equals(Vec3.ZERO) && !bot.isOnFire() && bot.fallDistance == 0,
                    "Opt-in spawn reset did not clear velocity, fire, and fall distance");
            test.assertTrue(bot.refillEnabled(), "The global rule did not enable replenishment for a new fake player");
            bot.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS));
            ItemStack box = new ItemStack(Items.SHULKER_BOX);
            box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(ItemStack.EMPTY,
                    new ItemStack(Items.OAK_PLANKS, 45), new ItemStack(Items.DIAMOND))));
            ItemStack independentCopy = box.copy();
            bot.getInventory().setItem(20, box);
            bot.actions().lookAt(Vec3.atBottomCenterOf(test.absolutePos(support.above())).add(0, .02, 0));
            command(source, "player " + name + " use once");
            bot.actions().onUpdate();
            test.assertBlockPresent(Blocks.OAK_PLANKS, support.above());
            ItemContainerContents remaining = box.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            test.assertTrue(bot.getMainHandItem().getCount() == 32 && remaining.getStackInSlot(0).isEmpty()
                            && remaining.getStackInSlot(1).getCount() == 13 && remaining.getStackInSlot(2).is(Items.DIAMOND)
                            && independentCopy.get(DataComponents.CONTAINER).getStackInSlot(1).getCount() == 45,
                    "Shulker refill changed slot order, lost items, or mutated a shared component");
            command(source, "player " + name + " refill false");
            test.assertTrue(!bot.refillEnabled(), "Per-player refill override did not take precedence");
        } finally {
            NeoForge.EVENT_BUS.unregister(causeMotion);
            disconnectTestBot(test, name);
            CarpetSettings.fakePlayerAutoReplenishment.applyForSession(refill);
            CarpetSettings.fakePlayerAutoReplenishmentFromShulkerBox.applyForSession(shulker);
            CarpetSettings.fakePlayerSpawnNoKnockback.applyForSession(motion);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "bot_fishing", timeoutTicks = 100)
    public static void siliconeFishingAndToolReplacement(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level)
                .withPosition(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 1))));
        boolean autoFish = CarpetSettings.fakePlayerAutoFish.value();
        boolean autoReplace = CarpetSettings.fakePlayerAutoReplaceTool.value();
        String name = "FishRuleBot";
        var catchSource = new AtomicReference<FishingHook>();
        Consumer<ItemFishedEvent> caughtFish = event -> {
            if (event.getHookEntity().getPlayerOwner() instanceof CarpetPlayer bot
                    && bot.getScoreboardName().equals(name)) {
                catchSource.set(event.getHookEntity());
            }
        };
        NeoForge.EVENT_BUS.addListener(ItemFishedEvent.class, caughtFish);
        test.runAfterDelay(19, () -> {
            try {
                var bot = (CarpetPlayer) server.getPlayerList().getPlayerByName(name);
                test.assertTrue(catchSource.get() != null && catchSource.get().isRemoved()
                                && bot != null && bot.fishing != null && bot.fishing != catchSource.get(),
                        "A bite did not reel in the fish and recast through the normal fishing rod");
            } finally {
                disconnectTestBot(test, name);
                CarpetSettings.fakePlayerAutoFish.applyForSession(autoFish);
                CarpetSettings.fakePlayerAutoReplaceTool.applyForSession(autoReplace);
                NeoForge.EVENT_BUS.unregister(caughtFish);
            }
            test.succeed();
        });
        test.setBlock(new BlockPos(2, 1, 1), Blocks.STONE);
        command(source, "carpet fakePlayerAutoFish true");
        command(source, "carpet fakePlayerAutoReplaceTool true");
        CarpetPlayer bot = spawnTestBot(test, source, name);
        bot.actions().look(0, 0);
        ItemStack worn = new ItemStack(Items.FISHING_ROD);
        worn.setDamageValue(worn.getMaxDamage() - 8);
        ItemStack spare = new ItemStack(Items.FISHING_ROD);
        bot.setItemInHand(InteractionHand.MAIN_HAND, worn);
        bot.getInventory().setItem(19, spare);
        command(source, "player " + name + " use once");
        bot.actions().onUpdate();
        test.assertTrue(bot.getMainHandItem() == spare && bot.getInventory().getItem(19) == worn,
                "The fake player could not swap the worn fishing rod for its replacement");
        FishingHook hook = bot.fishing;
        test.assertTrue(hook != null, "The replacement fishing rod was not cast");
        var nibble = FishingHook.class.getDeclaredField("nibble");
        nibble.setAccessible(true);
        nibble.setInt(hook, 20);
        var biting = FishingHook.class.getDeclaredField("DATA_BITING");
        biting.setAccessible(true);
        @SuppressWarnings("unchecked")
        var bitingData = (EntityDataAccessor<Boolean>) biting.get(null);
        hook.getEntityData().set(bitingData, true);
    }

    @GameTest(template = "hopper_counter", batch = "bot_roster", timeoutTicks = 100)
    public static void siliconeRosterAndResident(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        Vec3 start = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 1)));
        test.setBlock(new BlockPos(2, 1, 1), Blocks.STONE);
        var source = server.createCommandSourceStack().withLevel(level).withPosition(start);
        var roster = BotRoster.get(server);
        String name = "ResidentRuleBot";
        String group = "TestDolls";
        String access = CarpetSettings.commandBot.value();
        String clear = CarpetSettings.fakePlayerClearInventory.value();
        boolean resident = CarpetSettings.fakePlayerResident.value();
        boolean reload = CarpetSettings.fakePlayerReloadAction.value();
        Runnable cleanup = () -> {
            disconnectTestBot(test, name);
            roster.removeBot(name);
            roster.removeGroup(group);
            CarpetSettings.fakePlayerResident.applyForSession(false);
            BotRoster.rememberResidents(server);
            CarpetSettings.commandBot.applyForSession(access);
            CarpetSettings.fakePlayerClearInventory.applyForSession(clear);
            CarpetSettings.fakePlayerResident.applyForSession(resident);
            CarpetSettings.fakePlayerReloadAction.applyForSession(reload);
        };
        try {
            command(source, "carpet commandBot ops");
            command(source.withPermission(0), "bot group create " + group);
            test.assertTrue(!roster.groupNames().contains(group), "Non-operator used an operator-only bot command");
            CarpetPlayer original = spawnTestBot(test, source, name);
            original.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 4));
            original.actions().setSneaking(true);
            command(source, "bot add " + name + " Test shift bot");
            command(source, "bot group create " + group);
            command(source, "bot group add " + name + " " + group);
            test.assertTrue(roster.botNames().contains(name) && roster.members(group).equals(List.of(name)),
                    "The saved bot was not added to its group");
            command(source, "bot group remove " + name + " " + group);
            test.assertTrue(roster.members(group).isEmpty(), "The two-argument group remove did not remove its member");
            command(source, "bot group add " + name + " " + group);
            command(source, "bot list");
            command(source, "bot group info " + group);
            disconnectTestBot(test, name);
            command(source, "carpet fakePlayerClearInventory true");
            command(source, "bot group load " + group);
            var first = (CarpetPlayer) server.getPlayerList().getPlayerByName(name);
            test.assertTrue(first != null && first != original && first.getUUID().equals(original.getUUID())
                            && first.isShiftKeyDown() && first.position().distanceToSqr(start) < .01
                            && first.getMainHandItem().is(Items.EMERALD) && first.getMainHandItem().getCount() == 4,
                    "The group load did not restore the saved profile, location, actions, and inventory");
            command(source, "bot group unload " + group);
        } catch (RuntimeException | AssertionError failure) {
            cleanup.run();
            throw failure;
        }
        test.runAfterDelay(4, () -> {
            try {
                test.assertTrue(server.getPlayerList().getPlayerByName(name) == null, "Group unload kept a fake player online");
                command(source, "bot load " + name);
                var bot = (CarpetPlayer) server.getPlayerList().getPlayerByName(name);
                test.assertTrue(bot != null, "The saved bot could not reload by name");
                bot.actions().setSneaking(false).setSprinting(true);
                command(source, "carpet fakePlayerResident true");
                command(source, "carpet fakePlayerReloadAction true");
                BotRoster.rememberResidents(server);
                level.getDataStorage().save();
                IOUtilities.waitUntilIOWorkerComplete();
                var file = server.getWorldPath(LevelResource.ROOT).resolve("data/neoforge_carpet_bots.dat");
                var savedData = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data");
                test.assertTrue(savedData.getCompound("residents").getCompound(name.toLowerCase(Locale.ROOT))
                                .getCompound("actionPack").getBoolean("sprint"),
                        "Resident actions were not saved to the world");
                disconnectTestBot(test, name);
                command(source, "carpet fakePlayerReloadAction false");
                BotRoster.restoreResidents(server);
                var idle = (CarpetPlayer) server.getPlayerList().getPlayerByName(name);
                test.assertTrue(idle != null && !idle.isSprinting(), "A disabled reload action rule restored actions");
                disconnectTestBot(test, name);
                command(source, "carpet fakePlayerReloadAction true");
                BotRoster.restoreResidents(server);
                var active = (CarpetPlayer) server.getPlayerList().getPlayerByName(name);
                test.assertTrue(active != null && active.isSprinting() && active.getMainHandItem().getCount() == 4,
                        "Restart restoration did not bring back the bot and its saved action");
            } catch (IOException error) {
                throw new IllegalStateException("Unable to read the saved roster", error);
            } finally {
                cleanup.run();
            }
            test.succeed();
        });
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void selfControlAndShadow(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var playerList = server.getPlayerList();
        GameProfile profile = profile("ShadowControl");
        ServerPlayer real = new ServerPlayer(server, level, profile, ClientInformation.createDefault());
        PacketSinkConnection connection = new PacketSinkConnection();
        NetworkRegistry.configureMockConnection(connection);
        playerList.placeNewPlayer(connection, real,
                new CommonListenerCookie(profile, 0, real.clientInformation(), false, ConnectionType.NEOFORGE));
        real.teleportTo(level, test.absolutePos(new BlockPos(2, 2, 3)).getX() + .5,
                test.absolutePos(new BlockPos(2, 2, 3)).getY(), test.absolutePos(new BlockPos(2, 2, 3)).getZ() + .5, 0, 0);
        real.setHealth(12);
        real.getInventory().setItem(2, new ItemStack(Items.PAPER, 3));
        playerList.op(profile);
        var self = real.createCommandSourceStack().withPermission(4);
        var other = new ServerPlayer(server, level, profile("OtherOp"), ClientInformation.createDefault());
        var otherConnection = new PacketSinkConnection();
        NetworkRegistry.configureMockConnection(otherConnection);
        playerList.placeNewPlayer(otherConnection, other, new CommonListenerCookie(
                other.getGameProfile(), 0, other.clientInformation(), false, ConnectionType.NEOFORGE));
        playerList.op(other.getGameProfile());
        try {
            var op = other.createCommandSourceStack().withPermission(4);
            var console = server.createCommandSourceStack();
            var dispatcher = server.getCommands().getDispatcher();
            for (var caller : List.of(op, console, op.withEntity(real), console.withEntity(real), self.withEntity(other))) {
                for (String action : List.of("attack continuous", "use once", "sneak", "hotbar 3", "dropStack all",
                        "dropstack 2", "swapHands", "stop", "move forward", "inventory", "refill", "kill", "shadow")) {
                    test.assertTrue(dispatcher.execute("player ShadowControl " + action, caller) == 0,
                            "Cross-player control allowed for " + action);
                }
            }
            // Brigadier counts successful forks even when the command itself returns zero.
            dispatcher.execute("execute as ShadowControl run player ShadowControl sneak", op);
            dispatcher.execute("execute as ShadowControl run player ShadowControl dropStack 2", op);
            test.assertTrue(!real.isShiftKeyDown() && real.getInventory().getItem(2).getCount() == 3
                    && playerList.getPlayer(profile.getId()) == real, "Blocked command affected the target");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new AssertionError(e);
        } finally {
            playerList.deop(other.getGameProfile());
            playerList.remove(other);
        }
        command(self, "player ShadowControl hotbar 3");
        command(self, "player ShadowControl sneak");
        test.assertTrue(real.getInventory().selected == 2 && real.isShiftKeyDown(), "A real player could not control themself");
        command(self, "player ShadowControl jump interval 12");
        String previousClearMode = NeoForgeCarpet.fakePlayerClearInventory();
        try {
            command(self, "carpet fakePlayerClearInventory true");
            command(self, "player ShadowControl shadow");
        } finally {
            NeoForgeCarpet.setFakePlayerClearInventory(previousClearMode);
        }
        ServerPlayer online = playerList.getPlayer(profile.getId());
        test.assertTrue(online instanceof CarpetPlayer shadow && shadow.isShadow()
                && online.getHealth() == 12 && online.getInventory().selected == 2
                && online.getMainHandItem().is(Items.PAPER) && online.getMainHandItem().getCount() == 3,
                "Shadow did not retain a player's identity, position, health or items");
        playerList.deop(profile);
        test.assertTrue(playerList.disconnectAllPlayersWithProfile(profile)
                && playerList.getPlayer(profile.getId()) == null, "Rejoining did not immediately release the shadow");
        test.succeed();
    }

    private static boolean action(BotInventoryMenu menu, ServerPlayer viewer, BotInventoryAction action, int ticks, float degrees) {
        return menu.applyAction(viewer, new BotInventoryUi(menu.containerId, action.ordinal(), ticks, degrees));
    }

    private static void verifyActionForm(GameTestHelper test, ServerPlayer viewer, CarpetPlayer bot, BotInventoryMenu menu) {
        test.assertTrue(!action(menu, viewer, BotInventoryAction.USE_INTERVAL, 0, 0)
                        && !action(menu, viewer, BotInventoryAction.ATTACK_INTERVAL, 32768, 0)
                        && action(menu, viewer, BotInventoryAction.USE_INTERVAL, 1, 0)
                        && action(menu, viewer, BotInventoryAction.ATTACK_INTERVAL, 32767, 0)
                        && !action(menu, viewer, BotInventoryAction.JUMP_INTERVAL, 0, 0)
                        && !action(menu, viewer, BotInventoryAction.JUMP_INTERVAL, 32768, 0)
                        && action(menu, viewer, BotInventoryAction.JUMP_INTERVAL, 32767, 0)
                        && action(menu, viewer, BotInventoryAction.JUMP_STOP, 0, 0)
                        && action(menu, viewer, BotInventoryAction.JUMP_ONCE, 0, 0)
                        && action(menu, viewer, BotInventoryAction.STOP_ALL, 0, 0)
                        && action(menu, viewer, BotInventoryAction.USE_STOP, 0, 0),
                "The action form did not enforce the interval limits");
        test.assertTrue(!menu.applyAction(viewer, new BotInventoryUi(menu.containerId + 1, BotInventoryAction.YAW_ANGLE.ordinal(), 0, 60))
                        && !action(menu, viewer, BotInventoryAction.YAW_ANGLE, 0, Float.NaN)
                        && !action(menu, viewer, BotInventoryAction.PITCH_ANGLE, 0, 91)
                        && action(menu, viewer, BotInventoryAction.YAW_ANGLE, 0, 35.5f)
                        && action(menu, viewer, BotInventoryAction.PITCH_ANGLE, 0, -20)
                        && bot.getYRot() == 35.5f && bot.getXRot() == -20,
                "The action form rejected valid angles or changed both axes at once");
        test.assertTrue(action(menu, viewer, BotInventoryAction.SNEAK_ON, 0, 0)
                        && action(menu, viewer, BotInventoryAction.MOVE_FORWARD, 0, 0)
                        && action(menu, viewer, BotInventoryAction.MOVE_STOP, 0, 0)
                        && bot.isShiftKeyDown(), "Stopping movement also cleared the crouch setting");
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void createSeatUse(GameTestHelper test) {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        BlockPos origin = test.absolutePos(new BlockPos(3, 2, 3));
        ChunkPos chunk = new ChunkPos(origin);
        // Keep the seat's line of sight above this and neighboring GameTest structures.
        BlockPos anchor = new BlockPos(chunk.getMinBlockX() + 4, origin.getY() + 16, chunk.getMinBlockZ() + 10);
        int ticketKey = anchor.hashCode();
        var chunks = level.getChunkSource();
        // The route crosses into the next chunk. Let the entity manager activate both before moving the train.
        test.startSequence().thenWaitUntil(() -> {
            chunks.addRegionTicket(TicketType.POST_TELEPORT, chunk, 3, ticketKey);
            test.assertTrue(level.isPositionEntityTicking(anchor) && level.isPositionEntityTicking(anchor.south(16)),
                    "Waiting for the adjacent train chunks to tick entities");
        }).thenExecute(() -> {
            try {
                verifyCreateSeatUse(test, Vec3.atLowerCornerOf(anchor));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Could not exercise the Create carriage", ex);
            } finally {
                chunks.removeRegionTicket(TicketType.POST_TELEPORT, chunk, 3, ticketKey);
            }
        }).thenSucceed();
    }

    @SuppressWarnings("unchecked")
    private static void verifyCreateSeatUse(GameTestHelper test, Vec3 anchor) throws ReflectiveOperationException {
        var level = test.getLevel();
        BlockPos localPos = BlockPos.ZERO;
        String root = "com.simibubi.create.content.trains.entity.";
        var structure = Class.forName(root + "CarriageContraption");
        Object carriage = structure.getConstructor(Direction.class).newInstance(Direction.NORTH);
        var seats = (List<BlockPos>) structure.getMethod("getSeats").invoke(carriage);
        var blocks = (Map<BlockPos, StructureTemplate.StructureBlockInfo>) structure.getMethod("getBlocks").invoke(carriage);
        var seat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "red_seat"));
        seats.add(localPos);
        blocks.put(localPos, new StructureTemplate.StructureBlockInfo(localPos, seat.defaultBlockState(), null));
        BlockPos deck = localPos.east();
        blocks.put(deck, new StructureTemplate.StructureBlockInfo(deck, Blocks.STONE.defaultBlockState(), null));
        for (int x = 2; x <= 5; x++) {
            BlockPos floor = new BlockPos(x, 0, 0);
            blocks.put(floor, new StructureTemplate.StructureBlockInfo(floor, Blocks.STONE.defaultBlockState(), null));
        }
        for (int x = 1; x <= 5; x++) {
            BlockPos wall = new BlockPos(x, 1, -1);
            blocks.put(wall, new StructureTemplate.StructureBlockInfo(wall, Blocks.STONE.defaultBlockState(), null));
        }
        BlockPos tread = new BlockPos(5, 1, 0);
        blocks.put(tread, new StructureTemplate.StructureBlockInfo(tread, Blocks.STONE_SLAB.defaultBlockState(), null));
        // A concurrently connected test player can trigger Create's spawn packet serialization.
        structure.getField("anchor").set(carriage, BlockPos.containing(anchor));
        structure.getField("bounds").set(carriage, new AABB(-7, 0, -7, 8, 2, 8));
        Class<?> entityClass = Class.forName(root + "CarriageContraptionEntity");
        Entity entity = (Entity) entityClass.getMethod("create", Level.class, structure).invoke(null, level, carriage);
        // The synthetic carriage has no Train to assign this ID before pairing.
        entityClass.getField("trainId").set(entity, java.util.UUID.randomUUID());
        entity.setPos(anchor);
        level.addFreshEntity(entity);
        CarpetPlayer bot = CarpetPlayer.spawn(level, profile("RailSeatBot"), anchor.add(.5, 0, -1.5), 0, 0, GameType.SURVIVAL, false);
        try {
            var toGlobal = entityClass.getMethod("toGlobalVector", Vec3.class, float.class);
            Vec3 target = (Vec3) toGlobal.invoke(entity, new Vec3(.5, .2, .5), 1f);
            bot.actions().lookAt(target);
            command(bot.server.createCommandSourceStack(), "player RailSeatBot use once");
            bot.actions().onUpdate();
            test.assertTrue(bot.getVehicle() == entity && entity.getPassengers().contains(bot),
                    "Using an assembled carriage seat did not sit the fake player");
            var mapping = (Map<?, ?>) structure.getMethod("getSeatMapping").invoke(carriage);
            test.assertTrue(mapping.get(bot.getUUID()).equals(0), "Create did not record seat occupancy");
            verifyCreateDriverSeat(test, bot, entity, carriage, localPos);
            verifyCreateDeckMotion(test, bot, entity, (Vec3) toGlobal.invoke(entity, new Vec3(1.5, .995, .5), 1f));
            verifyCreateTurningDeck(test, bot, entity);
            verifyCreateDeckWall(test, bot, entity);
        } finally {
            bot.stopRiding();
            bot.kill();
            entity.discard();
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyCreateDriverSeat(GameTestHelper test, CarpetPlayer bot, Entity entity,
                                               Object carriage, BlockPos seat) throws ReflectiveOperationException {
        var checkConductors = entity.getClass().getMethod("checkConductors");
        Object sides = checkConductors.invoke(entity);
        var forward = sides.getClass().getMethod("getFirst");
        var backward = sides.getClass().getMethod("getSecond");
        test.assertTrue(!(boolean) forward.invoke(sides) && !(boolean) backward.invoke(sides),
                "An ordinary passenger seat was counted as a conductor seat");

        var conductorSeats = (Map<BlockPos, Object>) carriage.getClass().getField("conductorSeats").get(carriage);
        var createSides = sides.getClass().getMethod("create", Object.class, Object.class);
        conductorSeats.put(seat, createSides.invoke(null, true, false));
        sides = checkConductors.invoke(entity);
        test.assertTrue((boolean) forward.invoke(sides) && !(boolean) backward.invoke(sides),
                "A fake player at forward-facing controls was not recognized as the schedule conductor");
        conductorSeats.put(seat, createSides.invoke(null, false, true));
        sides = checkConductors.invoke(entity);
        test.assertTrue(!(boolean) forward.invoke(sides) && (boolean) backward.invoke(sides),
                "The schedule conductor did not respect Create's reverse-facing controls");

        bot.stopRiding();
        ServerPlayer human = new ServerPlayer(bot.server, bot.serverLevel(), profile("RailHuman"), ClientInformation.createDefault());
        ViewerConnection connection = new ViewerConnection(human);
        human.connection = connection;
        try {
            entity.getClass().getMethod("addSittingPassenger", Entity.class, int.class).invoke(entity, human, 0);
            sides = checkConductors.invoke(entity);
            test.assertTrue(human.getVehicle() == entity && !(boolean) forward.invoke(sides) && !(boolean) backward.invoke(sides),
                    "A normal player was treated as an automatic schedule conductor");
        } finally {
            human.stopRiding();
            ((EmbeddedChannel) connection.getConnection().channel()).finishAndReleaseAll();
        }
    }

    private static void verifyCreateDeckMotion(GameTestHelper test, CarpetPlayer bot, Entity carriage, Vec3 standing)
            throws ReflectiveOperationException {
        String root = "com.simibubi.create.content.contraptions.";
        Class<?> contraptionClass = Class.forName(root + "AbstractContraptionEntity");
        var previousPositionInvalid = contraptionClass.getDeclaredField("prevPosInvalid");
        previousPositionInvalid.setAccessible(true);
        previousPositionInvalid.setBoolean(carriage, false);
        var collision = Class.forName(root + "ContraptionCollider").getDeclaredMethod("collideEntities", contraptionClass);
        collision.setAccessible(true);

        ServerPlayer viewer = new ServerPlayer(bot.server, bot.serverLevel(), profile("DeckViewer"), ClientInformation.createDefault());
        ViewerConnection observer = new ViewerConnection(viewer);
        viewer.connection = observer;
        trackPlayer(bot, observer);
        ServerPlayer moddedViewer = new ServerPlayer(bot.server, bot.serverLevel(),
                profile("RelativeDeckViewer"), ClientInformation.createDefault());
        ViewerConnection relativeObserver = new ViewerConnection(moddedViewer);
        moddedViewer.connection = relativeObserver;
        relativeObserver.enableChannel(CreateDeckMotionPayload.TYPE.id());
        trackPlayer(bot, relativeObserver);
        var alignment = CreateAlignment.create(carriage.getClass());
        float yaw = carriage.getClass().getField("yaw").getFloat(carriage);
        alignment.move(carriage, carriage.position(), yaw, 0);
        try {
            bot.setPos(standing);
            bot.setOldPosAndRot();
            bot.setDeltaMovement(0, -.08, 0);
            collision.invoke(null, carriage);
            alignment.move(carriage, carriage.position().add(.125, 0, 0), yaw, 0);
            test.assertTrue(Math.abs(bot.getX() - standing.x - .125) < 1.0E-4,
                    "A standing bot was not carried by the train");
            Class<?> packetClass = Class.forName(root + "sync.LimbSwingUpdatePacket");
            test.assertTrue(createLimbSwing(observer, packetClass) < 1.0E-4F,
                    "Riding a moving deck triggered a walking animation while the bot stood still");
            Object payload = relativeObserver.packets.stream()
                    .filter(ClientboundCustomPayloadPacket.class::isInstance)
                    .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
                    .filter(CreateDeckMotionPayload.class::isInstance).findFirst().orElseThrow();
            var deckMotion = (CreateDeckMotionPayload) payload;
            test.assertTrue(deckMotion.carriageId() == carriage.getId() && deckMotion.playerId() == bot.getId()
                            && deckMotion.feet().distanceToSqr(new Vec3(1.5, 1, .5)) < 1.0E-5
                            && deckMotion.limbSwing() < 1.0E-4F,
                    "The client attachment did not use the bot's actual Create carriage coordinates: " + deckMotion);
            test.assertTrue(relativeObserver.packets.stream()
                            .filter(ClientboundCustomPayloadPacket.class::isInstance)
                            .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
                            .noneMatch(packetClass::isInstance),
                    "The old position lerp was sent alongside the carriage-relative position");
            observer.packets.clear();
            bot.setOldPosAndRot();
            bot.setPos(bot.position().add(.075, -.005, 0));
            bot.setDeltaMovement(0, -.08, 0);
            collision.invoke(null, carriage);
            alignment.move(carriage, carriage.position().add(.125, 0, 0), yaw, 0);
            test.assertTrue(Math.abs(createLimbSwing(observer, packetClass) - .3F) < 1.0E-4F,
                    "Walking along a moving deck did not retain the bot's relative walk animation");
            bot.forgetCreateDeck();
            test.assertTrue(relativeObserver.packets.stream()
                            .filter(ClientboundCustomPayloadPacket.class::isInstance)
                            .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
                            .anyMatch(packet -> packet instanceof CreateDeckMotionPayload update && update.carriageId() < 0),
                    "Leaving the deck did not clear the client's carriage-relative position");
        } finally {
            ((EmbeddedChannel) observer.getConnection().channel()).finishAndReleaseAll();
            ((EmbeddedChannel) relativeObserver.getConnection().channel()).finishAndReleaseAll();
        }
    }

    private static void verifyCreateTurningDeck(GameTestHelper test, CarpetPlayer bot, Entity carriage)
            throws ReflectiveOperationException {
        Class<?> carriageClass = carriage.getClass();
        var toGlobal = carriageClass.getMethod("toGlobalVector", Vec3.class, float.class);
        var alignment = CreateAlignment.create(carriageClass);
        Class<?> contraptionClass = Class.forName("com.simibubi.create.content.contraptions.AbstractContraptionEntity");
        var collider = Class.forName("com.simibubi.create.content.contraptions.ContraptionCollider")
                .getDeclaredMethod("collideEntities", contraptionClass);
        collider.setAccessible(true);
        var contacts = (Map<?, ?>) contraptionClass.getField("collidingEntities").get(carriage);

        Vec3 deckPoint = new Vec3(4.5, .995, .42);
        Vec3 anchor = carriage.position().add(0, 12, 0);
        alignment.move(carriage, anchor, 0, 0);
        Vec3 start = (Vec3) toGlobal.invoke(carriage, deckPoint, 1f);
        int nextChunkStart = (Mth.floor(start.x) | 15) + 1;
        anchor = anchor.add(nextChunkStart - .4 - start.x, 0, 0);
        alignment.move(carriage, anchor, 0, 0);
        alignment.move(carriage, anchor, 0, 0);
        bot.setPos((Vec3) toGlobal.invoke(carriage, deckPoint, 1f));
        bot.setDeltaMovement(0, -.08, 0);
        collider.invoke(null, carriage);

        ChunkPos startingChunk = bot.chunkPosition();
        double yaw = 0;
        for (int tick = 1; tick <= 48; tick++) {
            bot.setOldPosAndRot();
            bot.tick();
            Vec3 beforeCollision = bot.position();
            collider.invoke(null, carriage);
            Vec3 beforeMovement = bot.position();

            // Create solves collisions at level tick end, then applies the railway update.
            if (tick % 6 != 0) {
                yaw += 1.25;
                double pitch = tick <= 18 ? 0 : 4 * Math.sin((tick - 18) * Math.PI / 15);
                double heading = Math.toRadians(yaw);
                double speed = .06 + .42 * (1 - Math.abs(tick % 16 - 8) / 8.0);
                anchor = anchor.add(speed * Math.cos(heading), -speed * Math.tan(Math.toRadians(pitch)),
                        speed * Math.sin(heading));
                alignment.move(carriage, anchor, yaw, pitch);
            }

            Vec3 expected = (Vec3) toGlobal.invoke(carriage, deckPoint, 1f);
            Vec3 drift = bot.position().subtract(expected);
            test.assertTrue(drift.horizontalDistance() < .09 && Math.abs(drift.y) < .13,
                    "A standing bot slipped beside a wall in slow train turn tick " + tick + " by " + drift
                            + " (grounded=" + bot.onGround() + ", contact=" + contacts.get(bot)
                            + ", collision=" + beforeMovement.subtract(beforeCollision)
                            + ", transport=" + bot.position().subtract(beforeMovement)
                            + ", velocity=" + bot.getDeltaMovement() + ")");
        }
        test.assertTrue(!bot.chunkPosition().equals(startingChunk), "The turn did not cross a chunk boundary");

        Vec3 beforeJump = bot.position();
        bot.setDeltaMovement(0, .42, 0);
        alignment.move(carriage, anchor.add(.22, 0, 0), yaw + 1.25, 0);
        test.assertTrue(bot.position().distanceToSqr(beforeJump) < 1.0E-8,
                "A jumping bot was still moved as if its feet were on the deck");
    }

    private static void verifyCreateDeckWall(GameTestHelper test, CarpetPlayer bot, Entity carriage)
            throws ReflectiveOperationException {
        var alignment = CreateAlignment.create(carriage.getClass());
        Vec3 center = new Vec3(Mth.floor(carriage.getX() / 16.0) * 16 + 8, carriage.getY(),
                Mth.floor(carriage.getZ() / 16.0) * 16 + 8);
        alignment.move(carriage, center, 0, 0);
        bot.serverLevel().getChunkAt(BlockPos.containing(center));
        var toGlobal = carriage.getClass().getMethod("toGlobalVector", Vec3.class, float.class);
        var toLocal = carriage.getClass().getMethod("toLocalVector", Vec3.class, float.class);
        Vec3 deck = new Vec3(3.5, .995, .5);
        bot.setPos((Vec3) toGlobal.invoke(carriage, deck, 1f));
        bot.setDeltaMovement(0, -.08, 0);

        Class<?> contraptionClass = Class.forName("com.simibubi.create.content.contraptions.AbstractContraptionEntity");
        var collide = Class.forName("com.simibubi.create.content.contraptions.ContraptionCollider")
                .getDeclaredMethod("collideEntities", contraptionClass);
        collide.setAccessible(true);
        collide.invoke(null, carriage);
        test.assertTrue(bot.onGround(), "The bot must be standing on the deck before testing its wall");

        Vec3 beyondWall = (Vec3) toGlobal.invoke(carriage, new Vec3(3.95, 1, -1.5), 1f);
        bot.move(MoverType.SELF, beyondWall.subtract(bot.position()));
        Vec3 local = (Vec3) toLocal.invoke(carriage, bot.position(), 1f);
        test.assertTrue(local.z >= bot.getBbWidth() / 2 - 1.0E-4 && local.x > deck.x + .2,
                "Moving on a carriage crossed the wall or lost its parallel motion: " + local);

        Vec3 boatPos = (Vec3) toGlobal.invoke(carriage, new Vec3(4.5, 1, .5), 1f);
        // Load the entity section before adding the boat; adding it to an unloaded chunk leaves it pending.
        bot.serverLevel().getChunkAt(BlockPos.containing(boatPos));
        var boat = EntityType.BOAT.create(bot.serverLevel());
        boat.setPos(boatPos);
        test.assertTrue(bot.serverLevel().addFreshEntity(boat), "Could not place a solid entity on the deck");
        try {
            bot.setPos((Vec3) toGlobal.invoke(carriage, new Vec3(2.65, 1, .5), 1f));
            Vec3 pastBoat = (Vec3) toGlobal.invoke(carriage, new Vec3(5.3, 1, .5), 1f);
            bot.move(MoverType.SELF, pastBoat.subtract(bot.position()));
            Vec3 stopped = (Vec3) toLocal.invoke(carriage, bot.position(), 1f);
            test.assertTrue(stopped.x > 2.8 && stopped.x < 4 && !bot.getBoundingBox().intersects(boat.getBoundingBox()),
                    "The carriage movement bypassed the boat's native entity collision: " + stopped);
        } finally {
            boat.discard();
        }

        bot.setPos((Vec3) toGlobal.invoke(carriage, new Vec3(4.55, .995, .5), 1f));
        bot.setDeltaMovement(0, -.08, 0);
        collide.invoke(null, carriage);
        Vec3 stepForward = (Vec3) toGlobal.invoke(carriage, new Vec3(5.3, 1, .5), 1f);
        bot.move(MoverType.SELF, stepForward.subtract(bot.position()).multiply(1, 0, 1));
        Vec3 stepUp = (Vec3) toLocal.invoke(carriage, bot.position(), 1f);
        test.assertTrue(stepUp.x > 5.2 && stepUp.y > 1.48,
                "The standing bot could not step onto an ordinary carriage slab: " + stepUp);
    }

    private record CreateAlignment(Object dimension, Method align, Field positionAnchor, Field rotationAnchors,
                                   Method couple) {
        private static CreateAlignment create(Class<?> entityClass) throws ReflectiveOperationException {
            String root = "com.simibubi.create.content.trains.entity.";
            Class<?> carriageClass = Class.forName(root + "Carriage");
            Class<?> bogeyClass = Class.forName(root + "CarriageBogey");
            Class<?> dimensionClass = Class.forName(root + "Carriage$DimensionalCarriageEntity");
            Class<?> graphClass = Class.forName("com.simibubi.create.content.trains.graph.TrackGraph");
            Class<?> trainClass = Class.forName(root + "Train");
            var bogeyBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "small_bogey"));
            Class<?> bogeyBlockClass = Class.forName("com.simibubi.create.content.trains.bogey.AbstractBogeyBlock");
            Object bogey = bogeyClass.getConstructor(bogeyBlockClass, boolean.class, CompoundTag.class)
                    .newInstance(bogeyBlock, false, new CompoundTag());
            Object carriage = carriageClass.getConstructor(bogeyClass, bogeyClass, int.class).newInstance(bogey, null, 0);
            trainClass.getConstructor(UUID.class, UUID.class, graphClass, List.class, List.class, boolean.class, int.class)
                    .newInstance(UUID.randomUUID(), UUID.randomUUID(), null, List.of(carriage), List.of(), false, 0);
            Object dimension = dimensionClass.getConstructor(carriageClass).newInstance(carriage);
            var rotation = dimensionClass.getField("rotationAnchors");
            return new CreateAlignment(dimension, dimensionClass.getMethod("alignEntity", entityClass),
                    dimensionClass.getField("positionAnchor"), rotation,
                    rotation.getType().getMethod("create", Object.class, Object.class));
        }

        private void move(Entity carriage, Vec3 position, double yaw, double pitch) throws ReflectiveOperationException {
            double heading = Math.toRadians(yaw);
            Vec3 bogeyOffset = new Vec3(-Math.cos(heading), -Math.tan(Math.toRadians(pitch)), -Math.sin(heading));
            positionAnchor.set(dimension, position);
            rotationAnchors.set(dimension, couple.invoke(null, position.add(bogeyOffset), position));
            align.invoke(dimension, carriage);
        }
    }

    private static float createLimbSwing(ViewerConnection observer, Class<?> packetClass)
            throws ReflectiveOperationException {
        Object packet = observer.packets.stream().filter(ClientboundCustomPayloadPacket.class::isInstance)
                .map(ClientboundCustomPayloadPacket.class::cast).map(ClientboundCustomPayloadPacket::payload)
                .filter(packetClass::isInstance).findFirst().orElseThrow();
        return (float) packetClass.getMethod("limbSwing").invoke(packet);
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void sableDeckMotion(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("sable")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        BlockPos first = new BlockPos(32, -24, 32);
        BlockPos last = first.offset(2, 0, 2);
        List<BlockPos> deck = java.util.stream.StreamSupport.stream(BlockPos.betweenClosed(first, last).spliterator(), false)
                .map(BlockPos::immutable).toList();
        for (BlockPos pos : deck) {
            level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        }
        var bounds = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3i")
                .getConstructor(BlockPos.class, BlockPos.class).newInstance(first, last);
        var assembly = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");
        var boundsType = Class.forName("dev.ryanhcode.sable.companion.math.BoundingBox3ic");
        Object ship = assembly.getMethod("assembleBlocks", net.minecraft.server.level.ServerLevel.class, BlockPos.class,
                Iterable.class, boundsType).invoke(null, level, first.offset(1, 0, 1), deck, bounds);
        test.assertTrue(ship != null, "The Sable platform did not assemble");
        test.runAfterDelay(3, () -> verifyDeckTranslation(test, ship));
    }

    private static void verifyDeckTranslation(GameTestHelper test, Object ship) {
        try {
            var level = test.getLevel();
            Object pose = ship.getClass().getMethod("logicalPose").invoke(ship);
            Object plot = ship.getClass().getMethod("getPlot").invoke(ship);
            BlockPos anchor = (BlockPos) plot.getClass().getMethod("getCenterBlock").invoke(plot);
            var feet = new org.joml.Vector3d(anchor.getX() + .5, anchor.getY() + 1.1, anchor.getZ() + .5);
            pose.getClass().getMethod("transformPosition", org.joml.Vector3d.class).invoke(pose, feet);
            CarpetPlayer bot = CarpetPlayer.spawn(level, profile("DeckBot"), new Vec3(feet.x, feet.y, feet.z),
                    0, 0, GameType.SURVIVAL, false);
            try {
                bot.move(MoverType.SELF, new Vec3(0, -.2, 0));
                var extension = Class.forName("dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension");
                var tracking = extension.getMethod("sable$getTrackingSubLevel");
                test.assertTrue(bot.onGround() && tracking.invoke(bot) == ship,
                        "The fake player did not stand on the Sable deck at " + bot.position());
                verifySableBlockUpdates(test, level, anchor.east(), new Vec3(feet.x, feet.y + 1, feet.z));
                var position = (org.joml.Vector3d) pose.getClass().getMethod("position").invoke(pose);
                ship.getClass().getMethod("updateLastPose").invoke(ship);
                double before = bot.getX();
                position.x += .5;
                bot.setDeltaMovement(0, -.1, 0);
                bot.tick();
                test.assertTrue(Math.abs(bot.getX() - before - .5) < .08,
                        "Sable deck translation was " + (bot.getX() - before) + " instead of 0.5");
                test.succeed();
            } finally {
                bot.kill();
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Unable to move the Sable platform", error);
        }
    }

    private static void verifySableBlockUpdates(GameTestHelper test, ServerLevel level, BlockPos plot, Vec3 nearPlot)
            throws ReflectiveOperationException {
        var source = level.getServer().createCommandSourceStack();
        var settings = CarpetSettings.interactionUpdates;
        var suppression = CarpetSettings.updateSuppressionBlock;
        boolean previousInteraction = settings.value();
        int previousSuppression = suppression.value();
        BlockPos ordinary = test.absolutePos(new BlockPos(1, 3, 1));
        BlockPos ordinaryBarrier = ordinary.above(4);
        BlockPos plotBarrier = plot.above(4);
        try {
            command(source, "carpet interactionUpdates false");
            verifyPlacementUpdates(test, level, ordinary, Vec3.atBottomCenterOf(ordinary.above(2)), true);
            verifyPlacementUpdates(test, level, plot, nearPlot, false);

            command(source, "carpet updateSuppressionBlock 10");
            verifyBarrierTrigger(test, level, ordinaryBarrier, true);
            verifyBarrierTrigger(test, level, plotBarrier, false);
        } finally {
            command(source, "carpet updateSuppressionBlock " + previousSuppression);
            command(source, "carpet interactionUpdates " + previousInteraction);
            level.removeBlock(ordinaryBarrier.above(), false);
            level.removeBlock(ordinaryBarrier, false);
            level.removeBlock(plotBarrier.above(), false);
            level.removeBlock(plotBarrier, false);
        }
    }

    private static void verifyPlacementUpdates(GameTestHelper test, ServerLevel level, BlockPos clicked,
                                               Vec3 playerPosition, boolean expectedSkip) {
        ServerPlayer player = new ServerPlayer(level.getServer(), level, profile("PlacementViewer"), ClientInformation.createDefault());
        ViewerConnection connection = new ViewerConnection(player);
        player.connection = connection;
        player.setPos(playerPosition);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        level.setBlockAndUpdate(clicked, Blocks.OAK_PLANKS.defaultBlockState());
        AtomicReference<Boolean> skipped = new AtomicReference<>();
        Consumer<PlayerInteractEvent.RightClickBlock> watch = event -> {
            if (event.getEntity() == player && clicked.equals(event.getPos())) {
                skipped.set(R1InteractionRules.fillSkipUpdates());
            }
        };
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, watch);
        try {
            BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(clicked.above()), Direction.UP, clicked, false);
            connection.handleUseItemOn(new ServerboundUseItemOnPacket(InteractionHand.MAIN_HAND, hit, 0));
            test.assertTrue(Boolean.valueOf(expectedSkip).equals(skipped.get())
                            && level.getBlockState(clicked.above()).is(Blocks.STONE),
                    "Placement on " + clicked + " expected skip=" + expectedSkip + ", got " + skipped.get()
                            + ", placed " + level.getBlockState(clicked.above()));
            test.assertTrue(!R1InteractionRules.fillSkipUpdates(),
                    "The placement packet left update suppression active on the server thread");
        } finally {
            NeoForge.EVENT_BUS.unregister(watch);
            level.removeBlock(clicked.above(), false);
            ((EmbeddedChannel) connection.getConnection().channel()).finishAndReleaseAll();
        }
    }

    private static void verifyBarrierTrigger(GameTestHelper test, ServerLevel level, BlockPos pos, boolean expected)
            throws ReflectiveOperationException {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(pos, Blocks.BARRIER.defaultBlockState(), flags);
        level.setBlock(pos.above(), Blocks.ACTIVATOR_RAIL.defaultBlockState(), flags);
        var updater = ((Level_neighborUpdaterAccess) level).getNeighborUpdater();
        var access = (CollectingNeighborUpdaterAccessor) updater;
        var count = CollectingNeighborUpdater.class.getDeclaredField("count");
        count.setAccessible(true);
        int previous = count.getInt(updater);
        try {
            level.getBlockState(pos).handleNeighborChanged(level, pos, Blocks.ACTIVATOR_RAIL, pos.above(), false);
            test.assertTrue(count.getInt(updater) == (expected ? access.getMaxChainedNeighborUpdates() - 10 : previous),
                    "Barrier changed the wrong neighbour-update budget at " + pos);
            test.assertTrue(level.getBlockTicks().hasScheduledTick(pos, Blocks.BARRIER) == expected,
                    "Barrier scheduled an update on the wrong kind of structure at " + pos);
        } finally {
            access.setCount(previous);
        }
    }

    private static void verifyCuriosEquipment(GameTestHelper test, ServerPlayer viewer, CarpetPlayer bot,
                                              BotInventoryMenu gear, ClientboundOpenScreenPacket packet)
            throws ReflectiveOperationException {
        var args = ((TranslatableContents) packet.getTitle().getContents()).getArgs();
        int slot = java.util.Arrays.asList(args).subList(4, args.length).indexOf("head");
        test.assertTrue(slot >= 0, "The installed Curios head slot was missing from the equipment page");
        var goggles = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "goggles"));
        int menuSlot = BotInventoryPage.curioMenuSlot(slot);
        test.assertTrue(gear.getSlot(menuSlot).getNoItemIcon().getSecond()
                .equals(ResourceLocation.fromNamespaceAndPath("curios", "slot/empty_head_slot")),
                "The Curios slot did not use the head silhouette");
        gear.setCarried(new ItemStack(Items.STICK));
        gear.clicked(menuSlot, 0, ClickType.PICKUP, viewer);
        test.assertTrue(gear.getSlot(menuSlot).getItem().isEmpty() && gear.getCarried().is(Items.STICK),
                "The native Curios slot accepted an invalid item");

        ItemStack accessory = new ItemStack(goggles);
        var api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
        api.getMethod("addModifier", ItemStack.class, Holder.class, ResourceLocation.class, double.class,
                AttributeModifier.Operation.class, String.class).invoke(null, accessory, Attributes.MAX_HEALTH,
                ResourceLocation.fromNamespaceAndPath("neoforge_carpet_test", "gear_health"),
                4.0, AttributeModifier.Operation.ADD_VALUE, "head");
        double before = bot.getAttributeValue(Attributes.MAX_HEALTH);
        gear.setCarried(ItemStack.EMPTY);
        viewer.getInventory().setItem(9, accessory.copy());
        int shiftEquipment = BotInventoryPage.SHIFT_EQUIPMENT;
        test.assertTrue(gear.clickMenuButton(viewer, shiftEquipment + BotInventoryPage.EQUIPMENT.storageSlots())
                && gear.getSlot(menuSlot).getItem().is(goggles)
                && viewer.getInventory().getItem(9).isEmpty(), "Shift-click did not equip valid goggles");
        gear.clicked(menuSlot, 0, ClickType.QUICK_MOVE, viewer);
        test.assertTrue(gear.getSlot(menuSlot).getItem().is(goggles), "An ordinary quick-move packet extracted a Curios item");
        // Use the level tick so NeoForge dispatches the entity tick event that Curios listens to.
        bot.serverLevel().tickNonPassenger(bot);
        test.assertTrue(bot.getAttributeValue(Attributes.MAX_HEALTH) == before + 4.0,
                "Curios did not apply its attribute to the wearer");
        test.assertTrue(gear.clickMenuButton(viewer, shiftEquipment + menuSlot)
                && gear.getSlot(menuSlot).getItem().isEmpty() && viewer.getInventory().contains(accessory),
                "Shift-click did not return the goggles with their item components");
        bot.serverLevel().tickNonPassenger(bot);
        test.assertTrue(bot.getAttributeValue(Attributes.MAX_HEALTH) == before,
                "Removing the Curios item did not remove its attribute");
    }

    private static void assertStockMenu(GameTestHelper test, ClientboundOpenScreenPacket opened) {
        test.assertTrue(opened != null, "The fake inventory did not send a vanilla screen packet");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), test.getLevel().registryAccess(), ConnectionType.OTHER);
        try {
            ClientboundOpenScreenPacket.STREAM_CODEC.encode(buffer, opened);
            ClientboundOpenScreenPacket decoded = ClientboundOpenScreenPacket.STREAM_CODEC.decode(buffer);
            test.assertTrue(decoded.getType() == BotInventoryPage.BAG.menuType()
                    && decoded.getTitle().getContents() instanceof TranslatableContents translated
                    && translated.getKey().equals(BotInventoryPage.BAG.wireTitleKey())
                    && decoded.getTitle().getString().equals("StorageBot 的背包"),
                    "The vanilla codec lost the chest type or localized fallback");
        } finally {
            buffer.release();
        }
    }

    private static void assertUiFeedback(GameTestHelper test, ViewerConnection connection, String key, String fallback) {
        Component message = connection.actionMessage;
        test.assertTrue(message != null && message.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("neoforge_carpet.player.ui." + key) && fallback.equals(contents.getFallback()),
                "Missing inventory translation key or legacy fallback for " + key);
    }

    @GameTest(template = "hopper_counter", batch = "player_completions")
    public static void playerAliasesAreParseOnly(GameTestHelper test) {
        var source = test.getLevel().getServer().createCommandSourceStack();
        var dispatcher = source.getServer().getCommands().getDispatcher();
        var target = dispatcher.getRoot().getChild("player").getChild("player");
        test.assertTrue(target.getChild("dropStack") != null && target.getChild("dropstack") == null,
                "Duplicate dropStack entry in player tree");
        for (String action : List.of("attack", "use", "jump", "drop", "dropStack", "dropstack", "swapHands")) {
            String input = "player Alex " + action + " ";
            var choices = dispatcher.getCompletionSuggestions(dispatcher.parse(input + "c", source))
                    .join().getList();
            test.assertTrue(choices.size() == 1 && choices.getFirst().getText().equals("continuous"),
                    "Duplicate continuous entry for " + action);
            for (String mode : List.of("continue", "continuous", "interval 4", "once", "stop")) {
                var parsed = dispatcher.parse(input + mode, source);
                test.assertTrue(!parsed.getReader().canRead() && parsed.getContext().getCommand() != null,
                        "Unparseable action " + action + " " + mode);
            }
        }
        for (String suffix : List.of("mainhand", "offhand", "all", "12")) {
            var parsed = dispatcher.parse("player Alex dropstack " + suffix, source);
            test.assertTrue(!parsed.getReader().canRead() && parsed.getContext().getCommand() != null,
                    "Legacy drop target did not parse: " + suffix);
        }
        test.succeed();
    }

    private static void command(CommandSourceStack source, String command) {
        source.getServer().getCommands().performPrefixedCommand(source, command);
    }

    private static void verifyOptionalMods(GameTestHelper test, CarpetPlayer bot) {
        var mods = ModList.get();
        try {
            if (mods.isLoaded("create")) {
                var classify = Class.forName("com.simibubi.create.content.contraptions.ContraptionCollider")
                        .getDeclaredMethod("getPlayerType", Entity.class);
                classify.setAccessible(true);
                ServerPlayer normal = new ServerPlayer(bot.server, test.getLevel(), profile("MotionControl"), ClientInformation.createDefault());
                test.assertTrue(classify.invoke(null, bot).toString().equals("NONE")
                        && classify.invoke(null, normal).toString().equals("SERVER"), "Create did not route the bot to server physics");
            }
            if (mods.isLoaded("kubejs")) {
                var kjs = Class.forName("dev.latvian.mods.kubejs.core.PlayerKJS");
                var isFake = kjs.getMethod("kjs$isFake");
                ServerPlayer normal = new ServerPlayer(bot.server, test.getLevel(), profile("ScriptControl"), ClientInformation.createDefault());
                test.assertTrue((boolean) isFake.invoke(bot) && !(boolean) isFake.invoke(normal),
                        "KubeJS isFake() did not distinguish the bot from a real player");
            }
            if (mods.isLoaded("gravestone")) {
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("gravestone", "obituary"));
                ServerPlayer source = new ServerPlayer(bot.server, test.getLevel(), profile("DeathControl"), ClientInformation.createDefault());
                var deathClass = Class.forName("de.maxhenkel.gravestone.corelib.death.Death");
                Object death = deathClass.getMethod("fromPlayer", net.minecraft.world.entity.player.Player.class)
                        .invoke(null, source);
                Class.forName("de.maxhenkel.gravestone.corelib.death.DeathManager")
                        .getMethod("addDeath", ServerPlayer.class, deathClass).invoke(null, source, death);
                ItemStack note = (ItemStack) item.getClass().getMethod("toStack", deathClass).invoke(item, death);
                bot.setItemInHand(InteractionHand.MAIN_HAND, note);
                bot.gameMode.useItem(bot, test.getLevel(), note, InteractionHand.MAIN_HAND);
                test.assertTrue(bot.containerMenu == bot.inventoryMenu
                        && ((EmbeddedChannel) bot.connection.getConnection().channel()).outboundMessages().isEmpty(),
                        "Obituary reached the fake player's client channel");
                bot.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Installed mod behavior could not be verified", ex);
        }
    }

    private static GameProfile profile(String name) {
        return new GameProfile(UUID.randomUUID(), name);
    }

    @SuppressWarnings("unchecked")
    private static void trackPlayer(CarpetPlayer bot, ViewerConnection observer) {
        try {
            var entityMap = ChunkMap.class.getDeclaredField("entityMap");
            entityMap.setAccessible(true);
            var tracked = ((Map<?, ?>) entityMap.get(bot.serverLevel().getChunkSource().chunkMap)).get(bot.getId());
            var seenBy = tracked.getClass().getDeclaredField("seenBy");
            seenBy.setAccessible(true);
            ((Set<ServerPlayerConnection>) seenBy.get(tracked)).add(observer);
            var sender = tracked.getClass().getDeclaredField("serverEntity");
            sender.setAccessible(true);
            ((ServerEntity) sender.get(tracked)).addPairing(observer.player);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not attach a tracking client in the test", ex);
        }
    }

    private static final class ViewerConnection extends ServerGamePacketListenerImpl {
        private final List<Packet<?>> packets = new ArrayList<>();
        private ClientboundOpenScreenPacket lastMenu;
        private Component actionMessage;
        private int menuPackets;
        private int closePackets;

        private ViewerConnection(ServerPlayer viewer) {
            super(viewer.server, connection(), viewer, CommonListenerCookie.createInitial(viewer.getGameProfile(), false));
        }

        private static Connection connection() {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(new EmbeddedChannel());
            return connection;
        }

        private void enableCustomPages() {
            enableChannel(BotInventoryUi.TYPE.id());
        }

        private void enableChannel(ResourceLocation id) {
            ChannelAttributes.setPayloadSetup(getConnection(), new NetworkPayloadSetup(
                    Map.of(ConnectionProtocol.PLAY, Map.of(id, new NetworkChannel(id, NeoForgeCarpet.NETWORK_VERSION)))));
        }

        @Override
        public void send(Packet<?> packet) {
            send(packet, null);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (packet instanceof ClientboundBundlePacket bundle) {
                bundle.subPackets().forEach(part -> send(part, listener));
                return;
            }
            packets.add(packet);
            if (packet instanceof ClientboundOpenScreenPacket open) {
                lastMenu = open;
                menuPackets++;
            } else if (packet instanceof ClientboundSystemChatPacket message && message.overlay()) {
                actionMessage = message.content();
            } else if (packet instanceof ClientboundContainerClosePacket) {
                closePackets++;
            }
        }
    }

    private static final class PacketSinkConnection extends Connection {
        private PacketSinkConnection() {
            super(PacketFlow.SERVERBOUND);
            ((ConnectionChannelAccessor) (Connection) this).neoforgeCarpet$setChannel(new EmbeddedChannel());
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener callback, boolean flush) {
        }
    }
}

