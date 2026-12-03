package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.player.BotInventoryMenu;
import neoforge_carpet.player.BotInventoryAction;
import neoforge_carpet.player.BotInventoryPage;
import neoforge_carpet.player.BotInventoryUi;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.FakePlayerNetHandler;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.UserWhiteListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkChannel;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.nio.file.Files;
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
            BotInventoryMenu bag = (BotInventoryMenu) viewer.containerMenu;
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
                    "Shift-click took equipment out of a gear slot");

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
        Consumer<PlayerEvent.PlayerLoggedInEvent> loginKit = event -> giveTestLoginKit(event, name, neverClear);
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
    @SuppressWarnings("unchecked")
    public static void createSeatUse(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        Vec3 anchor = Vec3.atLowerCornerOf(test.absolutePos(new BlockPos(3, 2, 3)));
        BlockPos localPos = BlockPos.ZERO;
        String root = "com.simibubi.create.content.trains.entity.";
        var structure = Class.forName(root + "CarriageContraption");
        Object carriage = structure.getConstructor(Direction.class).newInstance(Direction.NORTH);
        var seats = (List<BlockPos>) structure.getMethod("getSeats").invoke(carriage);
        var blocks = (Map<BlockPos, StructureTemplate.StructureBlockInfo>) structure.getMethod("getBlocks").invoke(carriage);
        var seat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "red_seat"));
        seats.add(localPos);
        blocks.put(localPos, new StructureTemplate.StructureBlockInfo(localPos, seat.defaultBlockState(), null));
        structure.getField("bounds").set(carriage, new AABB(localPos));
        Class<?> entityClass = Class.forName(root + "CarriageContraptionEntity");
        Entity entity = (Entity) entityClass.getMethod("create", Level.class, structure).invoke(null, level, carriage);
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
        } finally {
            bot.stopRiding();
            bot.kill();
            entity.discard();
        }
        test.succeed();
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
        gear.setCarried(accessory);
        gear.clicked(menuSlot, 0, ClickType.PICKUP, viewer);
        test.assertTrue(gear.getSlot(menuSlot).getItem().is(goggles) && gear.getCarried().isEmpty(),
                "Direct Curios click did not equip valid goggles");
        gear.clicked(menuSlot, 0, ClickType.QUICK_MOVE, viewer);
        test.assertTrue(gear.getSlot(menuSlot).getItem().is(goggles), "Shift-click extracted a Curios item");
        // Use the level tick so NeoForge dispatches the entity tick event that Curios listens to.
        bot.serverLevel().tickNonPassenger(bot);
        test.assertTrue(bot.getAttributeValue(Attributes.MAX_HEALTH) == before + 4.0,
                "Curios did not apply its attribute to the wearer");
        gear.clicked(menuSlot, 0, ClickType.PICKUP, viewer);
        test.assertTrue(gear.getSlot(menuSlot).getItem().isEmpty() && gear.getCarried().is(goggles),
                "Direct Curios click did not return the goggles");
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

    private static final class ViewerConnection extends ServerGamePacketListenerImpl {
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
            ResourceLocation id = BotInventoryUi.TYPE.id();
            ChannelAttributes.setPayloadSetup(getConnection(), new NetworkPayloadSetup(
                    Map.of(ConnectionProtocol.PLAY, Map.of(id, new NetworkChannel(id, "1")))));
        }

        @Override
        public void send(Packet<?> packet) {
            send(packet, null);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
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

