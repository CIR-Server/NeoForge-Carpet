package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.command.ServerOwnerCommands;
import neoforge_carpet.counter.HopperCounter;
import neoforge_carpet.helpers.BlockRotator;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.mixin.ConnectionChannelAccessor;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.script.utils.ShapeDispatcher;
import neoforge_carpet.script.value.ListValue;
import neoforge_carpet.script.value.NumericValue;
import neoforge_carpet.script.value.StringValue;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.LockCode;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import net.neoforged.neoforge.network.registration.NetworkPayloadSetup;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Mod(PortGameTests.MOD_ID)
@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PortGameTests {
    public static final String MOD_ID = "neoforge_carpet_test";
    private static final BlockPos RED_HOPPER = new BlockPos(1, 1, 1);
    private static final BlockPos BLUE_HOPPER = new BlockPos(4, 1, 1);
    private static final BlockPos CHEST_HOPPER = new BlockPos(7, 1, 1);
    private static final BlockPos CAPABILITY_HOPPER = new BlockPos(10, 1, 1);
    private static final BlockPos VAULT_HOPPER = new BlockPos(13, 1, 1);
    private static final BlockPos CHARGER_HOPPER = new BlockPos(17, 2, 1);

    public PortGameTests(IEventBus bus) {
        bus.addListener(PortGameTests::registerTestCapability);
    }

    @GameTest(template = "hopper_counter", batch = "creative_rules")
    public static void creativeFlightNoClipRespectsModeAndRule(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var channel = new EmbeddedChannel();
        ServerPlayer player = mockConnectedPlayer(test.getLevel(), "CreativeClipTest", channel);
        BlockPos wall = new BlockPos(2, 2, 2);
        test.setBlock(wall, Blocks.STONE);
        test.setBlock(wall.above(), Blocks.STONE);
        Vec3 start = Vec3.atBottomCenterOf(test.absolutePos(wall.west()));
        Vec3 step = new Vec3(1, 0, 0);
        var rule = CarpetSettings.creativeNoClip;
        boolean previous = rule.value();
        try {
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.setPos(start);
            rule.applyForSession(false);
            player.doTick();
            player.move(MoverType.SELF, step);
            test.assertTrue(!player.noPhysics && player.getX() < start.x + step.x && player.canUsePortal(false),
                    "Disabled creativeNoClip changed normal creative flight");

            run(level.getServer(), level.getServer().createCommandSourceStack(), "carpet creativeNoClip true");
            player.setPos(start);
            player.setOnGround(true);
            player.doTick();
            player.move(MoverType.SELF, step);
            test.assertTrue(player.noPhysics && !player.onGround() && player.getX() == start.x + step.x,
                    "Creative flight could not enter the wall");
            test.assertTrue(!player.canUsePortal(false), "A phasing player could still enter a portal");

            player.setPos(start);
            player.getAbilities().flying = false;
            player.doTick();
            player.move(MoverType.SELF, step);
            test.assertTrue(!player.noPhysics && player.getX() < start.x + step.x,
                    "Collision did not return after creative flight stopped");

            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            player.setPos(start);
            player.doTick();
            test.assertTrue(!player.noPhysics && player.canUsePortal(false), "Survival inherited creative no-clip");

            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.setPos(start);
            player.doTick();
            test.assertTrue(player.noPhysics, "Resuming creative flight did not restore no-clip");
            rule.applyForSession(false);
            player.doTick();
            test.assertTrue(!player.noPhysics, "Disabling the rule left creative no-clip active");

            player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
            player.setPos(start);
            player.doTick();
            test.assertTrue(player.noPhysics, "Disabling the rule removed vanilla spectator no-clip");
        } finally {
            rule.applyForSession(previous);
            channel.finishAndReleaseAll();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "creative_rules")
    public static void creativeOpeningIgnoresObstructionAndHonorsLocks(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        var channel = new EmbeddedChannel();
        ServerPlayer player = mockConnectedPlayer(test.getLevel(), "ContainerTester", channel);
        BlockPos chest = new BlockPos(2, 2, 2);
        BlockPos trapped = chest.east(2);
        BlockPos ender = trapped.east(2);
        BlockPos shulker = ender.east(2);
        BlockPos left = shulker.east(2);
        BlockPos right = left.east();
        test.setBlock(chest, Blocks.CHEST);
        test.setBlock(trapped, Blocks.TRAPPED_CHEST);
        test.setBlock(ender, Blocks.ENDER_CHEST);
        test.setBlock(shulker, Blocks.SHULKER_BOX.defaultBlockState().setValue(ShulkerBoxBlock.FACING, Direction.UP));
        BlockState doubleChest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        test.setBlock(left, doubleChest.setValue(ChestBlock.TYPE, ChestType.LEFT));
        test.setBlock(right, doubleChest.setValue(ChestBlock.TYPE, ChestType.RIGHT));
        for (BlockPos covered : List.of(chest, trapped, ender, shulker, right)) {
            test.setBlock(covered.above(), Blocks.STONE);
        }

        var rule = CarpetSettings.creativeOpenContainerForcibly;
        boolean previous = rule.value();
        try {
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            rule.applyForSession(false);
            for (BlockPos target : List.of(chest, trapped, ender, shulker, left, right)) {
                assertContainerInteraction(test, player, target, null);
            }

            run(level.getServer(), level.getServer().createCommandSourceStack(), "carpet creativeOpenContainerForcibly true");
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            for (BlockPos target : List.of(chest, trapped, ender, shulker, left, right)) {
                assertContainerInteraction(test, player, target, null);
            }

            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            for (BlockPos target : List.of(chest, trapped, ender)) {
                assertContainerInteraction(test, player, target, MenuType.GENERIC_9x3);
            }
            assertContainerInteraction(test, player, shulker, MenuType.SHULKER_BOX);
            assertContainerInteraction(test, player, left, MenuType.GENERIC_9x6);
            assertContainerInteraction(test, player, right, MenuType.GENERIC_9x6);

            var lockedChest = level.getBlockEntity(test.absolutePos(right));
            CompoundTag lockedData = lockedChest.saveWithoutMetadata(level.registryAccess());
            new LockCode("Carpet Test Key").addToTag(lockedData);
            lockedChest.loadWithComponents(lockedData, level.registryAccess());
            assertContainerInteraction(test, player, left, null);
            assertContainerInteraction(test, player, right, null);

            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            assertContainerInteraction(test, player, chest, null);
            test.assertTrue(level.getBlockState(test.absolutePos(chest)).getMenuProvider(level, test.absolutePos(chest)) == null,
                    "A forced opening changed the ordinary obstruction check");
        } finally {
            player.closeContainer();
            rule.applyForSession(previous);
            channel.finishAndReleaseAll();
        }
        test.succeed();
    }

    private static void assertContainerInteraction(GameTestHelper test, ServerPlayer player, BlockPos target, MenuType<?> expected) {
        ServerLevel level = test.getLevel();
        BlockPos pos = test.absolutePos(target);
        player.setPos(Vec3.atBottomCenterOf(pos.north()));
        Vec3 click = Vec3.atCenterOf(pos).add(0, 0, -0.5);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(click, Direction.NORTH, pos, false));
        boolean opened = player.containerMenu != player.inventoryMenu;
        test.assertTrue(expected == null ? !opened : opened && player.containerMenu.getType() == expected,
                "Unexpected container interaction at " + target + " for " + player.gameMode.getGameModeForPlayer());
        if (opened) {
            player.closeContainer();
        }
    }

    static ServerPlayer mockConnectedPlayer(ServerLevel level, String name, EmbeddedChannel channel) {
        MinecraftServer server = level.getServer();
        GameProfile profile = new GameProfile(UUID.randomUUID(), name);
        ClientInformation client = clientLanguage("en_us");
        ServerPlayer player = new ServerPlayer(server, level, profile, client);
        Connection connection = new RecordingConnection();
        ((ConnectionChannelAccessor) connection).neoforgeCarpet$setChannel(channel);
        ChannelAttributes.setConnectionType(connection, ConnectionType.OTHER);
        ChannelAttributes.setPayloadSetup(connection, NetworkPayloadSetup.empty());
        player.connection = new ServerGamePacketListenerImpl(server, connection, player,
                new CommonListenerCookie(profile, 0, client, false, ConnectionType.OTHER));
        return player;
    }

    @GameTest(template = "hopper_counter", batch = "draw_command")
    public static void drawShapesAndReplaceFilter(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level).withSuppressedOutput();
        var center = new BlockPos(3, 3, 3);
        var absolute = test.absolutePos(center);
        String target = absolute.getX() + " " + absolute.getY() + " " + absolute.getZ();
        run(server, source.withPermission(0), "draw ball " + target + " 1 minecraft:diamond_block");
        test.assertBlockPresent(Blocks.AIR, center);
        run(server, source, "draw sphere " + target + " 1 minecraft:stone");
        test.assertBlockPresent(Blocks.AIR, center);
        test.assertBlockPresent(Blocks.STONE, center.above());
        run(server, source, "draw ball " + target + " 1 minecraft:glass replace minecraft:air");
        test.assertBlockPresent(Blocks.GLASS, center);
        test.assertBlockPresent(Blocks.STONE, center.above());
        run(server, source, "draw cylinder " + target + " 1 2 x minecraft:calcite");
        test.assertBlockPresent(Blocks.CALCITE, center);
        test.assertBlockPresent(Blocks.CALCITE, center.east());
        run(server, source, "draw ball " + target + " 10000 minecraft:diamond_block");
        test.assertBlockPresent(Blocks.CALCITE, center);
        test.succeed();
    }

    private static void registerTestCapability(RegisterCapabilitiesEvent event) {
        ItemStackHandler fullInventory = new ItemStackHandler(0);
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> fullInventory,
                Blocks.LIME_WOOL);
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void scarpetBotsAndDistance(GameTestHelper test) throws IOException {
        var level = test.getLevel();
        MinecraftServer server = level.getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        var root = server.getCommands().getDispatcher().getRoot();
        test.assertTrue(root.getChild("distance").canUse(source.withPermission(0)), "Default distance permission changed");
        test.assertTrue(!root.getChild("script").getChild("run").canUse(source.withPermission(0)),
                "A non-operator can evaluate arbitrary Scarpet code");
        run(server, source, "distance from 0.0 0.0 0.0 to 3.0 12.0 4.0");
        test.assertTrue(output.contains("Three-dimensional: 13.00") && output.contains("Horizontal: 5.00")
                && output.contains("Manhattan: 19.0"), "Wrong Carpet distance metrics");
        run(server, source, "distance from 0.0 0.0 0.0");
        output.messages.clear();
        run(server, source, "distance to 0.0 0.0 7.0");
        test.assertTrue(output.contains("Horizontal: 7.00"), "The two-step distance command lost its starting point");

        var scriptDir = server.getWorldPath(LevelResource.ROOT).resolve("scripts");
        Files.createDirectories(scriptDir);
        Files.writeString(scriptDir.resolve("carpet_port_test.sc"), """
                __config() -> {'scope' -> 'global'};
                global_used = false;
                bot_type(name) -> query(player(name), 'player_type');
                queue_turn(name) -> schedule(4, 'turn_bot', name);
                turn_bot(name) -> run('player ' + name + ' turn right');
                __on_player_right_clicks_block(p, stack, hand, block, face, pos) ->
                    if(query(p, 'name') == 'BotScarpetCheck', global_used = true);
                did_use() -> global_used;
                """);
        BlockPos pos = test.absolutePos(new BlockPos(2, 2, 2));
        test.setBlock(new BlockPos(2, 1, 2), Blocks.STONE);
        String spawn = "player BotScarpetCheck spawn at " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + " facing 0 0 in " + level.dimension().location() + " in survival";
        run(server, source, "script run run('" + spawn + "')");
        test.assertTrue(server.getPlayerList().getPlayerByName("BotScarpetCheck") instanceof CarpetPlayer,
                "Scarpet run() failed to spawn a normal Carpet bot");
        CarpetPlayer bot = (CarpetPlayer) server.getPlayerList().getPlayerByName("BotScarpetCheck");
        run(server, source, "script load carpet_port_test");
        output.messages.clear();
        run(server, source, "script in carpet_port_test invoke bot_type 'BotScarpetCheck'");
        test.assertTrue(output.contains("fake"), "Scarpet did not identify the bot as fake: " + output.messages);
        BlockPos lever = new BlockPos(2, 2, 4);
        test.setBlock(lever.below(), Blocks.STONE);
        test.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR)
                .setValue(LeverBlock.FACING, Direction.SOUTH));
        bot.actions().lookAt(Vec3.atCenterOf(test.absolutePos(lever)).add(0, -.25, 0));
        run(server, source, "script run run('player BotScarpetCheck use once')");
        run(server, source, "script in carpet_port_test invoke queue_turn 'BotScarpetCheck'");
        test.startSequence().thenExecuteAfter(8, () -> {
            test.assertTrue(bot.getYRot() == 90, "A scheduled Scarpet app action did not turn the bot");
            test.assertBlockProperty(lever, LeverBlock.POWERED, true);
            output.messages.clear();
            run(server, source, "script in carpet_port_test invoke did_use");
            test.assertTrue(output.contains("true"), "Scarpet did not receive the bot's right click: " + output.messages);
            run(server, source, "script unload carpet_port_test");
            run(server, source, "script run run('player BotScarpetCheck kill')");
        }).thenExecuteAfter(3, () -> {
            test.assertTrue(server.getPlayerList().getPlayerByName("BotScarpetCheck") == null,
                    "Scarpet did not disconnect the bot");
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "scarpet_dimension")
    public static void scarpetReportsPlayerDimensionChanges(GameTestHelper test) throws IOException {
        var level = test.getLevel();
        var server = level.getServer();
        var nether = server.getLevel(Level.NETHER);
        var end = server.getLevel(Level.END);
        var output = new RecordingSource();
        var source = server.createCommandSourceStack().withLevel(level).withSource(output);
        String name = "ScarpetTraveller";
        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), name), clientLanguage("en_us"));
        var connection = new RecordingConnection();
        var channel = new EmbeddedChannel();
        ((ConnectionChannelAccessor) (Connection) connection).neoforgeCarpet$setChannel(channel);
        NetworkRegistry.configureMockConnection(connection);
        var players = server.getPlayerList();
        players.placeNewPlayer(connection, player,
                new CommonListenerCookie(player.getGameProfile(), 0, player.clientInformation(), false, ConnectionType.NEOFORGE));

        String app = "carpet_dimension_test";
        var script = server.getWorldPath(LevelResource.ROOT).resolve("scripts").resolve(app + ".sc");
        try {
            Files.createDirectories(script.getParent());
            Files.writeString(script, """
                    __config() -> {'scope' -> 'global'};
                    global_events = 0;
                    global_last = null;
                    __on_player_changes_dimension(p, from_pos, from_dimension, to_pos, to_dimension) -> (
                        global_events += 1;
                        global_last = [query(p, 'name'), from_pos, from_dimension, to_pos, to_dimension];
                    );
                    """);
            run(server, source, "script load " + app);

            Vec3 from = Vec3.atCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
            Vec3 inNether = new Vec3(6.5, 96, 7.25);
            Vec3 inEnd = new Vec3(11.25, 72, 12.5);
            player.changeDimension(new DimensionTransition(level, from, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
            var toNether = new DimensionTransition(nether, inNether, Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING);
            Consumer<EntityTravelToDimensionEvent> cancel = event -> {
                if (event.getEntity() == player) {
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(cancel);
            try {
                test.assertTrue(player.changeDimension(toNether) == null, "NeoForge did not cancel the test transition");
            } finally {
                NeoForge.EVENT_BUS.unregister(cancel);
            }
            assertScarpetDimension(test, source, output, app, "global_events == 0");

            player.changeDimension(toNether);
            assertScarpetDimension(test, source, output, app, "global_events == 1 && global_last == ['" + name + "',"
                    + scarpetPosition(from) + ",'overworld'," + scarpetPosition(inNether) + ",'the_nether']");

            player.teleportTo(end, inEnd.x, inEnd.y, inEnd.z, 0, 0);
            assertScarpetDimension(test, source, output, app, "global_events == 2 && global_last == ['" + name + "',"
                    + scarpetPosition(inNether) + ",'the_nether'," + scarpetPosition(inEnd) + ",'the_end']");

            player.showEndCredits();
            assertScarpetDimension(test, source, output, app, "global_events == 3 && global_last == ['" + name + "',"
                    + scarpetPosition(inEnd) + ",'the_end',null,'overworld']");
        } finally {
            run(server, source, "script unload " + app);
            Files.deleteIfExists(script);
            players.remove(player);
            channel.finishAndReleaseAll();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "scarpet_explosions")
    public static void scarpetReportsMobBlastsAndProtectedTerrain(GameTestHelper test) throws IOException {
        ServerLevel level = test.getLevel();
        MinecraftServer server = level.getServer();
        var output = new RecordingSource();
        var source = server.createCommandSourceStack().withLevel(level).withSource(output);
        String app = "carpet_explosion_test";
        var script = server.getWorldPath(LevelResource.ROOT).resolve("scripts").resolve(app + ".sc");
        var rule = CarpetSettings.explosionNoBlockDamage;
        boolean previous = rule.value();
        BlockPos glass = test.absolutePos(new BlockPos(6, 2, 1)).atY(120);
        Vec3 center = Vec3.atCenterOf(glass.above());
        int explosions = 0;
        try {
            Files.createDirectories(script.getParent());
            Files.writeString(script, """
                    __config() -> {'scope' -> 'global'};
                    global_starts = 0;
                    global_outcomes = 0;
                    global_blocks = -1;
                    global_entities = -1;
                    __on_explosion(pos, power, entity, attacker, mode, fire) -> (global_starts += 1);
                    __on_explosion_outcome(pos, power, entity, attacker, mode, fire, blocks, entities) -> (
                        global_outcomes += 1;
                        global_blocks = length(blocks);
                        global_entities = length(entities)
                    );
                    """);
            run(server, source, "script load " + app);

            for (var type : List.of(EntityType.CREEPER, EntityType.FIREBALL)) {
                var blastSource = type.create(level);
                rule.applyForSession(false);
                level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
                level.explode(blastSource, center.x, center.y, center.z, 2.0F, Level.ExplosionInteraction.MOB);
                test.assertTrue(level.getBlockState(glass).isAir(), "Unprotected mob blast did not break glass");
                explosions++;
                assertScarpetEvent(test, source, output, app, "global_starts == " + explosions
                        + " && global_outcomes == " + explosions + " && global_blocks > 0");

                rule.applyForSession(true);
                level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
                var pig = EntityType.PIG.create(level);
                pig.setPos(center.add(1.25, 0, 0));
                test.assertTrue(level.addFreshEntity(pig), "Could not place a blast target");
                float health = pig.getHealth();
                try {
                    level.explode(blastSource, center.x, center.y, center.z, 2.0F, Level.ExplosionInteraction.MOB);
                    test.assertTrue(level.getBlockState(glass).is(Blocks.GLASS)
                                    && pig.getHealth() < health,
                            "Terrain protection disabled damage or let the mob blast break blocks");
                    explosions++;
                    assertScarpetEvent(test, source, output, app, "global_starts == " + explosions
                            + " && global_outcomes == " + explosions + " && global_blocks == 0 && global_entities > 0");
                } finally {
                    pig.discard();
                }
            }
        } finally {
            rule.applyForSession(previous);
            level.setBlockAndUpdate(glass, Blocks.AIR.defaultBlockState());
            run(server, source, "script unload " + app);
            Files.deleteIfExists(script);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "scarpet_player_and_entity")
    public static void scarpetReportsDamageContactAndRiding(GameTestHelper test) throws IOException {
        ServerLevel level = test.getLevel();
        MinecraftServer server = level.getServer();
        var output = new RecordingSource();
        var source = server.createCommandSourceStack().withLevel(level).withSource(output);
        String app = "carpet_player_event_test";
        var script = server.getWorldPath(LevelResource.ROOT).resolve("scripts").resolve(app + ".sc");
        var pig = EntityType.PIG.create(level);
        var boat = EntityType.BOAT.create(level);
        Vec3 pos = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 4, 2)));
        var channel = new EmbeddedChannel();
        try {
            ServerPlayer player = mockConnectedPlayer(level, "ScarpetRider", channel);
            player.setPos(pos);
            pig.setPos(pos.add(0.25, 0, 0));
            pig.addTag("scarpet_damage_test");
            boat.setPos(pos.add(2, 0, 0));
            test.assertTrue(level.addFreshEntity(pig) && level.addFreshEntity(boat), "Could not create event fixtures");
            Files.createDirectories(script.getParent());
            Files.writeString(script, """
                    __config() -> {'scope' -> 'global'};
                    global_dealt = 0;
                    global_received = 0;
                    global_entity_damage = 0;
                    global_entity_death = 0;
                    global_contacts = 0;
                    global_mount = null;
                    global_cancel = false;
                    __on_player_takes_damage(p, amount, cause, attacker) -> (
                        if(str(p) == 'ScarpetRider', global_received += amount);
                        if(global_cancel, 'cancel')
                    );
                    __on_player_deals_damage(p, amount, victim) -> (
                        if(str(p) == 'ScarpetRider', global_dealt += amount);
                        if(global_cancel, 'cancel')
                    );
                    __on_player_collides_with_entity(p, entity) ->
                        if(str(p) == 'ScarpetRider' && (entity ~ 'type') == 'pig', global_contacts += 1);
                    __on_player_rides(p, forward, strafe, jump, sneak) ->
                        if(str(p) == 'ScarpetRider', global_mount = [forward, strafe, jump, sneak]);
                    damaged(entity, amount, cause, attacker) -> (global_entity_damage += amount);
                    died(entity, cause) -> (global_entity_death += 1);
                    watch_pig() -> (
                        pig = entity_selector('@e[type=minecraft:pig,tag=scarpet_damage_test,limit=1]'):0;
                        entity_event(pig, 'on_damaged', 'damaged');
                        entity_event(pig, 'on_death', 'died');
                        true
                    );
                    """);
            run(server, source, "script load " + app);
            assertScarpetEvent(test, source, output, app, "watch_pig()");
            player.aiStep();
            assertScarpetEvent(test, source, output, app, "global_contacts >= 1");

            test.assertTrue(player.startRiding(boat, true), "The input fixture could not mount a boat");
            player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(0, 0, false, false));
            assertScarpetEvent(test, source, output, app, "global_mount == null");
            player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(0.25F, 0.75F, true, false));
            assertScarpetEvent(test, source, output, app, "global_mount == [0.75,0.25,true,false]");

            // Void damage carries the attacker while bypassing optional critical-hit modifiers.
            var damage = new DamageSource(level.damageSources().fellOutOfWorld().typeHolder(), null, player);
            player.hurt(level.damageSources().fellOutOfWorld(), 3);
            pig.hurt(damage, 4);
            assertScarpetEvent(test, source, output, app,
                    "global_received == 3 && global_dealt == 4 && global_entity_damage == 4");

            run(server, source, "script in " + app + " run global_cancel = true");
            float previousHealth = pig.getHealth();
            pig.invulnerableTime = 0;
            pig.hurt(damage, 5);
            test.assertTrue(pig.getHealth() == previousHealth, "Scarpet dealt-damage cancellation changed target health");
            previousHealth = player.getHealth();
            player.invulnerableTime = 0;
            player.hurt(level.damageSources().fellOutOfWorld(), 5);
            test.assertTrue(player.getHealth() == previousHealth, "Scarpet taken-damage cancellation changed player health");
            assertScarpetEvent(test, source, output, app,
                    "if(global_received == 8 && global_dealt == 9 && global_entity_damage == 9, "
                            + "true, [global_received, global_dealt, global_entity_damage])");

            pig.invulnerableTime = 0;
            pig.hurt(level.damageSources().generic(), 30);
            assertScarpetEvent(test, source, output, app, "global_entity_death == 1");
            player.stopRiding();
        } finally {
            run(server, source, "script unload " + app);
            Files.deleteIfExists(script);
            pig.discard();
            boat.discard();
            channel.finishAndReleaseAll();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "scarpet_chunk_lifecycle", timeoutTicks = 240)
    public static void scarpetReportsNewAndReloadedChunks(GameTestHelper test) throws IOException {
        ServerLevel level = test.getLevel();
        MinecraftServer server = level.getServer();
        var output = new RecordingSource();
        var source = server.createCommandSourceStack().withLevel(level).withSource(output);
        String app = "carpet_chunk_event_test";
        var script = server.getWorldPath(LevelResource.ROOT).resolve("scripts").resolve(app + ".sc");
        ChunkPos pos = new ChunkPos(400, -400);
        Files.createDirectories(script.getParent());
        Files.writeString(script, """
                __config() -> {'scope' -> 'global'};
                global_pos = [%d,%d];
                global_order = [];
                global_read = null;
                __on_chunk_generated(x,z) -> if([x,z] == global_pos, global_order += 'generated');
                __on_chunk_loaded(x,z) -> if([x,z] == global_pos, (
                    global_read = str(block(x, 200, z));
                    global_order += 'loaded'
                ));
                __on_chunk_unloaded(x,z) -> if([x,z] == global_pos, global_order += 'unloaded');
                """.formatted(pos.getMinBlockX(), pos.getMinBlockZ()));
        run(server, source, "script load " + app);
        level.getChunk(pos.x, pos.z);

        test.startSequence()
                .thenWaitUntil(() -> assertScarpetEvent(test, source, output, app,
                        "global_order == ['generated','loaded','unloaded']"))
                .thenExecute(() -> level.getChunk(pos.x, pos.z))
                .thenWaitUntil(() -> assertScarpetEvent(test, source, output, app,
                        "global_order:3 == 'loaded' && global_order:1 == 'loaded' && global_read != null"))
                .thenExecute(() -> {
                    run(server, source, "script unload " + app);
                    try {
                        Files.deleteIfExists(script);
                    } catch (IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                })
                .thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "scarpet_shapes")
    public static void scarpetShapesNegotiateAndFallBack(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        Vec3 pos = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 3, 2)));
        var moddedChannel = new EmbeddedChannel();
        var plainChannel = new EmbeddedChannel();
        try {
            ServerPlayer modded = mockConnectedPlayer(level, "ModdedShapes", moddedChannel);
            ServerPlayer plain = mockConnectedPlayer(level, "VanillaShapes", plainChannel);
            modded.setPos(pos);
            plain.setPos(pos);
            NetworkRegistry.configureMockConnection(modded.connection.getConnection());

            var shape = ShapeDispatcher.fromFunctionArgs(level.getServer(), level,
                    List.of(StringValue.of("line"), new NumericValue(80),
                            StringValue.of("from"), ListValue.fromTriple(pos.x, pos.y, pos.z),
                            StringValue.of("to"), ListValue.fromTriple(pos.x + 2, pos.y + 1, pos.z)),
                    new HashSet<>());
            var block = ShapeDispatcher.fromFunctionArgs(level.getServer(), level,
                    List.of(StringValue.of("block"), new NumericValue(80),
                            StringValue.of("pos"), ListValue.fromTriple(pos.x, pos.y, pos.z),
                            StringValue.of("block"), StringValue.of("stone")),
                    new HashSet<>());
            ShapeDispatcher.sendShape(List.of(modded, plain), List.of(shape, block), level.registryAccess());
            var compatible = (RecordingConnection) modded.connection.getConnection();
            var fallback = (RecordingConnection) plain.connection.getConnection();
            test.assertTrue(compatible.shapes.size() == 1 && compatible.particlePackets == 0,
                    "Negotiated client did not receive the dedicated Scarpet payload");
            test.assertTrue(fallback.shapes.isEmpty() && fallback.particlePackets > 0,
                    "Client without the channel did not receive vanilla particles");

            var bytes = Unpooled.buffer();
            try {
                ScarpetShapesPayload.STREAM_CODEC.encode(bytes, compatible.shapes.getFirst());
                var payload = ScarpetShapesPayload.STREAM_CODEC.decode(bytes);
                var tag = payload.shapes().getCompound(0);
                test.assertTrue(payload.shapes().size() == 2 && "line".equals(tag.getString("shape"))
                                && ShapeDispatcher.fromTag(tag, level) instanceof ShapeDispatcher.Line
                                && ShapeDispatcher.fromTag(payload.shapes().getCompound(1), level)
                                        instanceof ShapeDispatcher.DisplayedSprite,
                        "Shape packet did not survive NBT encoding and decoding");
            } finally {
                bytes.release();
            }
        } finally {
            moddedChannel.finishAndReleaseAll();
            plainChannel.finishAndReleaseAll();
        }
        test.succeed();
    }

    static void assertScarpetEvent(GameTestHelper test, CommandSourceStack source, RecordingSource output,
                                  String app, String expression) {
        output.messages.clear();
        run(test.getLevel().getServer(), source, "script in " + app + " run " + expression);
        test.assertTrue(output.contains("true"), "Scarpet event check failed for " + expression + " with " + output.messages);
    }

    private static String scarpetPosition(Vec3 position) {
        return String.format(Locale.ROOT, "[%.3f,%.3f,%.3f]", position.x, position.y, position.z);
    }

    private static void assertScarpetDimension(GameTestHelper test, CommandSourceStack source, RecordingSource output,
                                               String app, String expression) {
        output.messages.clear();
        run(test.getLevel().getServer(), source, "script in " + app + " run " + expression);
        test.assertTrue(output.contains("true"), "Scarpet transition check failed for " + expression + " with " + output.messages);
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 100)
    public static void commandsAndHopperTransfer(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        boolean hasCreate = ModList.get().isLoaded("create");
        boolean hasAe2 = ModList.get().isLoaded("ae2");
        Item certus = hasAe2 ? BuiltInRegistries.ITEM.getOptional(
                ResourceLocation.fromNamespaceAndPath("ae2", "certus_quartz_crystal")).orElseThrow() : null;
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        var dispatcher = server.getCommands().getDispatcher();
        test.assertTrue(dispatcher.findNode(List.of("log", "tps")).getCommand() != null, "/log tps not registered");
        test.assertTrue(dispatcher.findNode(List.of("log", "mobcaps")).getCommand() != null, "/log mobcaps not registered");
        test.assertTrue(dispatcher.findNode(List.of("log", "mobcaps", "end")).getCommand() != null,
                "Fixed-dimension log option not registered");
        test.assertTrue(!dispatcher.findNode(List.of("carpet", "counter", "red", "reset")).canUse(source.withPermission(0)),
                "Non-operators can reset a counter");
        test.assertTrue(!dispatcher.findNode(List.of("counter", "red", "reset")).canUse(source.withPermission(0)),
                "The standalone command let non-operators reset a counter");
        verifyRuleCommands(test, server, source, output);
        run(server, source, "carpet tps");
        run(server, source, "carpet mobcaps minecraft:overworld");
        test.assertTrue(output.contains("TPS") && output.contains("MSPT"), "TPS query produced no sample");
        test.assertTrue(output.contains("Mobcaps") && output.contains("minecraft:overworld"), "Mobcaps query failed");

        run(server, source, "carpet hopperCounters false");
        test.assertTrue(!dispatcher.findNode(List.of("counter")).canUse(source),
                "The standalone command should follow the hopperCounters rule");
        run(server, source, "carpet counter reset");
        test.setBlock(RED_HOPPER.east(), Blocks.RED_WOOL);
        HopperBlockEntity red = placeHopper(test, RED_HOPPER, new ItemStack(Items.IRON_INGOT, 6));
        red.setItem(2, new ItemStack(Items.APPLE, 3));

        test.startSequence().thenExecuteAfter(12, () -> {
            test.assertTrue(red.getItem(0).getCount() == 6 && red.getItem(2).getCount() == 3,
                    "Disabled counter consumed an item");
            test.assertTrue(HopperCounter.getCounter(DyeColor.RED).getTotalItems() == 0, "Disabled counter recorded items");
            run(server, source, "carpet hopperCounters true");
            test.assertTrue(NeoForgeCarpet.hopperCountersEnabled(), "Counter command failed to enable counting");
            test.assertTrue(dispatcher.findNode(List.of("counter")).canUse(source), "The enabled standalone command is missing");
            test.setBlock(BLUE_HOPPER.east(), Blocks.BLUE_WOOL);
            placeHopper(test, BLUE_HOPPER, new ItemStack(Items.COAL, 4));
            test.setBlock(CHEST_HOPPER.east(), Blocks.CHEST);
            placeHopper(test, CHEST_HOPPER, new ItemStack(Items.GOLD_INGOT));
            test.setBlock(CAPABILITY_HOPPER.east(), Blocks.LIME_WOOL);
            placeHopper(test, CAPABILITY_HOPPER, new ItemStack(Items.DIAMOND));
            if (hasCreate) {
                placeModReceiver(test, "create", "item_vault", VAULT_HOPPER, Direction.EAST, Items.COPPER_INGOT);
            }
            if (hasAe2) {
                placeModReceiver(test, "ae2", "charger", CHARGER_HOPPER, Direction.DOWN, certus);
            }
        }).thenExecuteAfter(16, () -> {
            test.assertTrue(red.isEmpty() && HopperCounter.getCounter(DyeColor.RED).getTotalItems() == 9,
                    "Enabled counter did not drain and count the red hopper exactly once");
            test.assertTrue(HopperCounter.getCounter(DyeColor.BLUE).getTotalItems() == 4,
                    "Blue wool was not counted independently");
            ChestBlockEntity chest = test.getBlockEntity(CHEST_HOPPER.east());
            test.assertTrue(chest.getItem(0).is(Items.GOLD_INGOT), "Normal hopper transfer to a chest was intercepted");
            HopperBlockEntity capabilityHopper = test.getBlockEntity(CAPABILITY_HOPPER);
            test.assertTrue(capabilityHopper.getItem(0).is(Items.DIAMOND)
                            && HopperCounter.getCounter(DyeColor.LIME).getTotalItems() == 0,
                    "Counter took items from wool with an existing NeoForge capability");
            if (hasCreate) {
                assertModTransfer(test, VAULT_HOPPER, Direction.EAST, Items.COPPER_INGOT, "Create Item Vault");
            }
            if (hasAe2) {
                assertModTransfer(test, CHARGER_HOPPER, Direction.DOWN, certus, "AE2 Charger");
            }
            run(server, source, "carpet counter red realtime");
            test.assertTrue(output.contains("Total 9") && output.contains("real time"), "Realtime counter query failed");
            output.messages.clear();
            run(server, source, "counter red realtime");
            test.assertTrue(output.contains("Total 9") && output.contains("real time"),
                    "The standalone command showed different counter data");
            verifyLogCommands(test);
            run(server, source, "counter red reset");
            test.assertTrue(HopperCounter.getCounter(DyeColor.RED).getTotalItems() == 0
                    && HopperCounter.getCounter(DyeColor.BLUE).getTotalItems() == 4, "Color reset affected the wrong counter");
            run(server, source, "carpet counter reset");
            test.assertTrue(HopperCounter.getCounter(DyeColor.BLUE).getTotalItems() == 0, "Global reset did not run");
            run(server, source, "carpet hopperCounters false");
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "yield_calculator", timeoutTicks = 20)
    public static void yieldCalculatorTotalsAndFractions(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        run(server, source, "carpet hopperCounters true");
        HopperCounter counter = HopperCounter.getCounter(DyeColor.MAGENTA);
        counter.reset(server);
        counter.add(server, new ItemStack(Items.IRON_INGOT, 9));
        run(server, source, "counter yield manual 1 magenta 9");
        test.assertTrue(output.contains("Yield: 100.00%"), "Yield multiplier was not applied: " + output.messages);
        output.messages.clear();
        run(server, source, "counter yield manual 1 magenta 1/3");
        test.assertTrue(output.contains("Yield: 2700.00%"), "Fractional multiplier was not parsed: " + output.messages);
        output.messages.clear();
        run(server, source, "counter yield");
        test.assertTrue(output.contains("Yield = output total"), "Yield tutorial missing: " + output.messages);
        output.messages.clear();
        run(server, source, "counter");
        test.assertTrue(output.contains("Each wool colour"), "Counter tutorial missing: " + output.messages);
        run(server, source, "carpet hopperCounters false");
        test.succeed();
    }
    @GameTest(template = "hopper_counter", timeoutTicks = 20)
    public static void clientRulePayloadRoundTrip(GameTestHelper test) {
        var payload = new neoforge_carpet.network.ClientRulesPayload(
                Map.of("fogOff", "true", "structureBlockOutlineDistance", "192"));
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                test.getLevel().getServer().registryAccess(), ConnectionType.OTHER);
        try {
            neoforge_carpet.network.ClientRulesPayload.STREAM_CODEC.encode(buffer, payload);
            var decoded = neoforge_carpet.network.ClientRulesPayload.STREAM_CODEC.decode(buffer);
            test.assertTrue(decoded.values().equals(payload.values()),
                    "Client rule payload did not round-trip");
            neoforge_carpet.network.ClientRuleCache.apply(decoded.values());
            test.assertTrue(neoforge_carpet.network.ClientRuleCache.bool("fogOff", false)
                            && neoforge_carpet.network.ClientRuleCache.integer("structureBlockOutlineDistance", 96) == 192,
                    "Client rule cache did not use the synced values");
        } finally {
            buffer.release();
            neoforge_carpet.network.ClientRuleCache.clear();
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 40)
    public static void flippinCactusRotatesBlocks(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        ServerPlayer player = new ServerPlayer(server, test.getLevel(),
                new GameProfile(UUID.randomUUID(), "CactusTest"), clientLanguage("en_us"));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CACTUS));
        run(server, source, "carpet flippinCactus true");
        try {
            BlockPos absolute = test.absolutePos(new BlockPos(2, 2, 2));
            test.getLevel().setBlockAndUpdate(absolute,
                    Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            BlockHitResult hit = new BlockHitResult(
                    new Vec3(absolute.getX() + 0.5, absolute.getY() + 1.0, absolute.getZ() + 0.5),
                    Direction.UP, absolute, false);
            BlockState state = test.getLevel().getBlockState(absolute);
            test.assertTrue(BlockRotator.flipBlockWithCactus(state, test.getLevel(), player,
                            InteractionHand.MAIN_HAND, hit),
                    "Holding a cactus did not flip the stairs");
            test.assertTrue(test.getLevel().getBlockState(absolute).getValue(StairBlock.HALF) == Half.TOP,
                    "Stairs half did not flip from bottom to top");
        } finally {
            run(server, source, "carpet flippinCactus false");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 80)
    public static void spawnQueriesFilterLoadedEntities(GameTestHelper test) {
        var level = test.getLevel();
        MinecraftServer server = level.getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        var normal = java.util.Objects.requireNonNull(EntityType.PIG.create(level));
        normal.setPos(Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(0, 2, 1))));
        test.assertTrue(level.addFreshEntity(normal), "Could not add a non-persistent pig");
        var persistent = test.spawn(EntityType.PIG, new BlockPos(1, 2, 1));
        var otherCategory = test.spawn(EntityType.BAT, new BlockPos(2, 2, 1));
        persistent.setPersistenceRequired();
        try {
            run(server, source, "spawn entities creature");
            test.assertTrue(output.hasLink(teleportCommand(normal.blockPosition()))
                            && !output.hasLink(teleportCommand(persistent.blockPosition()))
                            && !output.hasLink(teleportCommand(otherCategory.blockPosition())),
                    "The category query did not filter out persistent mobs or other categories");

            output.clear();
            run(server, source, "spawn entities creature all");
            test.assertTrue(output.hasLink(teleportCommand(normal.blockPosition()))
                            && output.hasLink(teleportCommand(persistent.blockPosition()))
                            && !output.hasLink(teleportCommand(otherCategory.blockPosition())),
                    "The all option did not include persistent mobs in the selected category");

            output.clear();
            run(server, source, "spawn entities missing_category");
            test.assertTrue(output.contains("Unknown mob category missing_category"),
                    "An invalid mob category did not report a command error");
        } finally {
            normal.discard();
            persistent.discard();
            otherCategory.discard();
        }
        test.succeed();
    }

    private static String teleportCommand(BlockPos pos) {
        return "/tp " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 80)
    public static void r1RulesRoundTrip(GameTestHelper test) throws ReflectiveOperationException {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        String[][] values = {
                {"chainStone", "stick_to_all"},
                {"creativePlayersLoadChunks", "false"},
                {"interactionUpdates", "false"},
                {"tickSyncedWorldBorders", "true"},
                {"updateSuppressionBlock", "10"},
                {"thickFungusGrowth", "all"},
                {"renewableCoral", "expanded"},
                {"structureBlockLimit", "96"},
                {"xpFromExplosions", "true"},
                {"antiCheatDisabled", "true"},
                {"fillUpdates", "false"},
                {"quasiConnectivity", "0"}
        };
        var configField = NeoForgeCarpet.class.getDeclaredField("CONFIG");
        configField.setAccessible(true);
        var config = (ModConfigSpec) configField.get(null);
        try {
            for (String[] pair : values) {
                run(server, source, "carpet " + pair[0] + " " + pair[1]);
                test.assertTrue(pair[1].equals(CarpetSettings.find(pair[0]).asString()),
                        "Rule " + pair[0] + " did not accept " + pair[1]);
            }
            for (String name : List.of("chainStone", "thickFungusGrowth", "renewableCoral")) {
                var rule = CarpetSettings.find(name);
                String canonical = rule.asString();
                String legacy = canonical.toUpperCase(Locale.ROOT);
                ModConfigSpec.ConfigValue<String> saved = config.getValues().get(name);
                test.assertTrue(rule.acceptsForConfig(legacy), name + " rejected a legacy default");
                saved.set(legacy);
                test.assertTrue(canonical.equals(rule.startupValue()), name + " exposed an uppercase startup value");
                test.assertTrue(rule.suggestions().contains(canonical) && !rule.suggestions().contains(legacy),
                        name + " did not suggest the canonical spelling");
                run(server, source, "carpet setDefault " + name + " " + legacy);
                test.assertTrue(canonical.equals(saved.get()), name + " did not save the canonical spelling");
            }
        } finally {
            for (String[] pair : values) {
                run(server, source, "carpet removeDefault " + pair[0]);
            }
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 80)
    public static void mergeTntMergesStationaryPrimedTnt(GameTestHelper test) throws ReflectiveOperationException {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(4, 3, 2));
        level.setBlockAndUpdate(center.below(), Blocks.STONE.defaultBlockState());
        double spawnY = center.getY() + 3.0;
        PrimedTnt first = new PrimedTnt(level, center.getX() + 0.5, spawnY, center.getZ() + 0.5, null);
        PrimedTnt second = new PrimedTnt(level, center.getX() + 0.5, spawnY, center.getZ() + 0.5, null);
        first.setFuse(200);
        second.setFuse(200);
        first.setDeltaMovement(0.0, 0.2, 0.0);
        second.setDeltaMovement(0.0, 0.2, 0.0);
        PrimedTnt special = null;
        if (ModList.get().isLoaded("ae2lt")) {
            var constructor = Class.forName("com.moakiee.ae2lt.entity.OverloadTntEntity")
                    .getConstructor(Level.class, double.class, double.class, double.class, LivingEntity.class);
            special = (PrimedTnt) constructor.newInstance(level, center.getX() + 0.5, spawnY, center.getZ() + 0.5, null);
            special.setFuse(200);
            special.setDeltaMovement(0.0, 0.2, 0.0);
        }
        PrimedTnt overload = special;
        run(server, source, "carpet mergeTNT true");
        level.addFreshEntity(first);
        level.addFreshEntity(second);
        if (overload != null) {
            level.addFreshEntity(overload);
        }
        test.startSequence().thenExecuteAfter(80, () -> {
            int remaining = level.getEntitiesOfClass(PrimedTnt.class,
                    new AABB(center).inflate(4.0), tnt -> tnt.getType() == EntityType.TNT).size();
            boolean specialKept = overload == null || !overload.isRemoved();
            first.discard();
            second.discard();
            if (overload != null) {
                overload.discard();
            }
            run(server, source, "carpet mergeTNT false");
            test.assertTrue(remaining == 1, "mergeTNT left " + remaining + " vanilla TNT entities");
            test.assertTrue(specialKept, "mergeTNT consumed the special Overload TNT");
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", timeoutTicks = 60)
    public static void rotatorBlockRotatesWithDispenser(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        ServerLevel level = test.getLevel();
        BlockPos dispenserPos = test.absolutePos(new BlockPos(2, 2, 2));
        level.setBlockAndUpdate(dispenserPos,
                Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.NORTH));
        if (level.getBlockEntity(dispenserPos) instanceof DispenserBlockEntity dispenser) {
            dispenser.setItem(0, new ItemStack(Items.CACTUS));
        }
        BlockPos target = dispenserPos.north();
        level.setBlockAndUpdate(target,
                Blocks.OBSERVER.defaultBlockState().setValue(net.minecraft.world.level.block.DirectionalBlock.FACING,
                        Direction.NORTH));
        run(server, source, "carpet rotatorBlock true");
        level.setBlockAndUpdate(dispenserPos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        test.startSequence().thenExecuteAfter(10, () -> {
            BlockState after = level.getBlockState(target);
            run(server, source, "carpet rotatorBlock false");
            test.assertTrue(after.getValue(net.minecraft.world.level.block.DirectionalBlock.FACING) != Direction.NORTH,
                    "A dispenser with a cactus did not rotate the observer");
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "explosion_log")
    public static void explosionLoggerReportsNativeAndModEvents(GameTestHelper test) throws ReflectiveOperationException {
        ServerLevel level = test.getLevel();
        MinecraftServer server = level.getServer();
        var players = server.getPlayerList();
        var profile = new GameProfile(UUID.randomUUID(), "ExplosionViewer");
        var viewer = new ServerPlayer(server, level, profile, clientLanguage("en_us"));
        var connection = new RecordingConnection();
        var channel = new EmbeddedChannel();
        ((ConnectionChannelAccessor) (Connection) connection).neoforgeCarpet$setChannel(channel);
        NetworkRegistry.configureMockConnection(connection);
        boolean protectedTerrain = NeoForgeCarpet.explosionNoBlockDamage();
        var admin = server.createCommandSourceStack();

        try {
            players.placeNewPlayer(connection, viewer,
                    new CommonListenerCookie(profile, 0, viewer.clientInformation(), false, ConnectionType.NEOFORGE));
            Vec3 position = Vec3.atCenterOf(test.absolutePos(new BlockPos(5, 2, 2)));
            Vec3 observer = position.add(10, 0, 0);
            viewer.teleportTo(level, observer.x, observer.y, observer.z, 0, 0);
            var playerSource = viewer.createCommandSourceStack();
            run(server, admin, "carpet explosionNoBlockDamage false");
            run(server, playerSource, "log explosions");
            test.assertTrue(connection.chat.stream().anyMatch(line -> line.contains("in chat when the event occurs")),
                    "The explosion subscription did not indicate where to read its output");
            test.assertTrue("brief".equals(MetricsHud.subscriptionOption(viewer, MetricsHud.Kind.EXPLOSIONS)),
                    "/log explosions did not default to brief output");
            run(server, playerSource, "log explosions full");
            test.assertTrue("full".equals(MetricsHud.subscriptionOption(viewer, MetricsHud.Kind.EXPLOSIONS)),
                    "/log explosions could not subscribe to full output");
            connection.chat.clear();

            BlockPos glass = BlockPos.containing(position).below();
            level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
            var item = new ItemEntity(level, position.x + .6, position.y, position.z,
                    new ItemStack(Items.IRON_INGOT), 0, 0, 0);
            test.assertTrue(level.addFreshEntity(item), "Could not spawn the test blast target");
            level.explode(null, position.x, position.y, position.z, 1.5F, Level.ExplosionInteraction.TNT);
            test.assertTrue(connection.chat.stream().filter(line -> line.contains(" → ")).count() == 1
                    && connection.chat.contains("  Power: 1.5")
                    && connection.chat.stream().noneMatch(line -> line.contains(" → ") && line.endsWith(" TNT"))
                    && connection.chat.contains("  Affects blocks: true")
                    && connection.chat.stream().anyMatch(line -> line.contains("minecraft:item") && line.contains("Δv")),
                    "Full mode missed native explosion details or logged the same blast twice");

            run(server, playerSource, "log explosions brief");
            run(server, admin, "carpet explosionNoBlockDamage true");
            level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
            connection.chat.clear();
            var primed = new PrimedTnt(level, position.x, position.y, position.z, null);
            level.explode(primed, position.x, position.y, position.z, 1.5F, Level.ExplosionInteraction.TNT);
            test.assertTrue(level.getBlockState(glass).is(Blocks.GLASS) && connection.chat.size() == 1
                    && connection.chat.getFirst().contains(" TNT (doesn't affect blocks)"),
                    "Brief mode failed to report protected terrain");

            if (ModList.get().isLoaded("ae2")) {
                run(server, playerSource, "log explosions full");
                run(server, playerSource, "log tnt brief");
                connection.chat.clear();
                Class<?> tinyType = Class.forName("appeng.entity.TinyTNTPrimedEntity");
                var tiny = tinyType.getConstructor(Level.class, double.class, double.class, double.class, LivingEntity.class)
                        .newInstance(level, position.x, position.y, position.z, null);
                test.assertTrue(level.addFreshEntity((Entity) tiny), "Could not spawn the test Tiny TNT");
                var explode = tinyType.getDeclaredMethod("explode");
                explode.setAccessible(true);
                explode.invoke(tiny);
                ((Entity) tiny).discard();
                test.assertTrue(connection.chat.stream().filter(line -> line.contains(" TNT (mod detonation")).count() == 1
                        && connection.chat.stream().anyMatch(line -> line.startsWith("P ") && line.contains(" E "))
                        && connection.chat.stream().anyMatch(line -> line.contains("Block candidates reported by the event"))
                        && level.getBlockState(glass).is(Blocks.GLASS),
                        "AE2 Tiny TNT did not report its detonation while preserving protected terrain");
            }

            run(server, playerSource, "log explosions clear");
            run(server, playerSource, "log tnt clear");
            connection.chat.clear();
            level.explode(null, position.x, position.y, position.z, 1.5F, Level.ExplosionInteraction.TNT);
            test.assertTrue(connection.chat.isEmpty(), "An unsubscribed viewer received an explosion log");
        } finally {
            MetricsHud.clearPlayer(viewer);
            if (players.getPlayer(profile.getId()) == viewer) {
                players.remove(viewer);
            }
            channel.finishAndReleaseAll();
            run(server, admin, "carpet explosionNoBlockDamage " + protectedTerrain);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "ae2", timeoutTicks = 70)
    public static void tinyTntObeysTerrainProtection(GameTestHelper test) throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("ae2")) {
            test.succeed();
            return;
        }
        ServerLevel level = test.getLevel();
        MinecraftServer server = level.getServer();
        CommandSourceStack source = server.createCommandSourceStack();
        BlockPos glass = test.absolutePos(new BlockPos(5, 1, 2));
        var constructor = Class.forName("appeng.entity.TinyTNTPrimedEntity")
                .getConstructor(Level.class, double.class, double.class, double.class, LivingEntity.class);
        PrimedTnt unprotected = (PrimedTnt) constructor.newInstance(
                level, glass.getX() + 0.5, glass.getY() + 1.0, glass.getZ() + 0.5, null);
        PrimedTnt protectedTnt = (PrimedTnt) constructor.newInstance(
                level, glass.getX() + 0.5, glass.getY() + 1.0, glass.getZ() + 0.5, null);
        unprotected.setFuse(8);
        protectedTnt.setFuse(8);

        run(server, source, "carpet explosionNoBlockDamage false");
        level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
        test.assertTrue(level.addFreshEntity(unprotected), "The unprotected Tiny TNT did not spawn");
        test.startSequence().thenExecuteAfter(15, () -> {
            test.assertTrue(unprotected.isRemoved() && !level.getBlockState(glass).is(Blocks.GLASS),
                    "The control Tiny TNT did not break the glass");
            level.setBlockAndUpdate(glass, Blocks.GLASS.defaultBlockState());
            run(server, source, "carpet explosionNoBlockDamage true");
            if (!level.addFreshEntity(protectedTnt)) {
                run(server, source, "carpet explosionNoBlockDamage false");
                test.fail("The protected Tiny TNT did not spawn");
            }
        }).thenExecuteAfter(15, () -> {
            run(server, source, "carpet explosionNoBlockDamage false");
            test.assertTrue(protectedTnt.isRemoved() && level.getBlockState(glass).is(Blocks.GLASS),
                    "Tiny TNT damaged terrain with explosionNoBlockDamage enabled");
        }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "ae2lt", timeoutTicks = 400)
    public static void overloadTntKeepsLightningWithoutTerrainDamage(GameTestHelper test) {
        if (!ModList.get().isLoaded("ae2lt")) {
            test.succeed();
            return;
        }
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        CommandSourceStack source = server.createCommandSourceStack().withSource(output);
        ServerLevel level = test.getLevel();
        BlockPos center = test.absolutePos(new BlockPos(5, 2, 2));
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setBlockAndUpdate(center.offset(dx, 0, dz), Blocks.STONE.defaultBlockState());
            }
        }
        run(server, source, "carpet explosionNoBlockDamage true");
        boolean spawned;
        Entity[] tntHolder = new Entity[1];
        try {
            Class<?> clazz = Class.forName("com.moakiee.ae2lt.entity.OverloadTntEntity");
            var constructor = clazz.getConstructor(Level.class, double.class, double.class, double.class, LivingEntity.class);
            Object entity = constructor.newInstance(
                    new Object[]{level, center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5, null});
            tntHolder[0] = (Entity) entity;
            // Keep the primed entity inside the test structure's ticking chunks.
            tntHolder[0].setDeltaMovement(0, 0, 0);
            spawned = level.addFreshEntity(tntHolder[0]);
        } catch (ReflectiveOperationException exception) {
            run(server, source, "carpet explosionNoBlockDamage false");
            test.fail("Could not spawn the Overload TNT: " + exception);
            return;
        }
        if (!spawned) {
            run(server, source, "carpet explosionNoBlockDamage false");
            test.fail("Overload TNT was not added to the level");
            return;
        }
        boolean[] lightningSeen = {false};
        AABB strikeArea = new AABB(center).inflate(16.0, 64.0, 16.0);
        test.onEachTick(() -> {
            if (!lightningSeen[0]) {
                lightningSeen[0] = !level.getEntitiesOfClass(LightningBolt.class, strikeArea).isEmpty();
            }
        });
        test.startSequence().thenExecuteAfter(260, () -> {
            int remaining = 0;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (level.getBlockState(center.offset(dx, 0, dz)).is(Blocks.STONE)) {
                        remaining++;
                    }
                }
            }
            run(server, source, "carpet explosionNoBlockDamage false");
            test.assertTrue(tntHolder[0].isRemoved(), "The Overload TNT never detonated");
            test.assertTrue(remaining == 49, "Overload TNT damaged terrain with explosionNoBlockDamage enabled");
            test.assertTrue(lightningSeen[0], "Overload TNT did not spawn lightning with terrain protection enabled");
        }).thenSucceed();
    }

    private static void verifyLogCommands(GameTestHelper test) {
        MinecraftServer server = test.getLevel().getServer();
        RecordingSource output = new RecordingSource();
        RecordingConnection connection = new RecordingConnection();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "HudTest");
        ClientInformation client = clientLanguage("zh_cn");
        ServerPlayer player = new ServerPlayer(server, test.getLevel(), profile, client);
        player.connection = new ServerGamePacketListenerImpl(server, connection, player,
                new CommonListenerCookie(profile, 0, client, false, ConnectionType.OTHER));
        CommandSourceStack source = player.createCommandSourceStack().withSource(output).withPermission(0);

        run(server, source, "log");
        test.assertTrue(output.hasLink("/log tps") && output.hasLink("/log counter") && output.hasLink("/log clear"),
                "The log menu has no subscription links");
        run(server, source, "log counter");
        test.assertTrue(connection.footer.getString().startsWith("white · 总计 0"), "Counter did not default to white");
        run(server, source, "log counter \"red,blue,red\"");
        List<String> lines = connection.footer.getString().lines().toList();
        test.assertTrue(lines.size() == 2 && lines.get(0).startsWith("red · 总计 9")
                        && lines.get(1).startsWith("blue · 总计 4") && lines.get(0).contains("/小时"),
                "Counter footer did not report deduplicated totals and rates in the chosen order");

        Component footer = connection.footer;
        run(server, source, "log counter \"yellow,unknown\"");
        test.assertTrue(output.contains("unknown") && connection.footer == footer,
                "An invalid color changed the active counter subscription");
        run(server, source, "log tps");
        verifyMobcapsDisplays(test, server, source, connection, output);
        output.messages.clear();
        run(server, source, "log");
        test.assertTrue(output.contains("red,blue") && output.contains("minecraft:the_nether")
                        && output.hasLink("/log counter clear"), "The log menu lost the chosen options");

        run(server, source, "log counter clear");
        String remaining = connection.footer.getString();
        test.assertTrue(remaining.startsWith("TPS ") && remaining.lines().count() > 1 && !remaining.contains("总计"),
                "Clearing the counter affected the other loggers");
        run(server, source, "log counter");
        test.assertTrue(connection.footer.getString().contains("white · 总计 0"),
                "Toggling the counter kept a previously cleared color");
        verifyLanguageCommands(test, server, player, source, connection, output);
        run(server, source, "log clear");
        test.assertTrue(connection.footer.getString().isEmpty(), "Clearing all loggers left a footer");
    }

    private static void verifyLanguageCommands(GameTestHelper test, MinecraftServer server, ServerPlayer player,
                                               CommandSourceStack source, RecordingConnection connection, RecordingSource output) {
        run(server, source, "log mobcaps overworld");
        output.messages.clear();
        run(server, source, "language");
        test.assertTrue(output.contains("简体中文（跟随客户端）") && output.hasLink("/language en_us")
                        && output.hasLink("/language zh_tw") && output.hasLink("/language auto"),
                "Language menu did not use and expose the client locale");
        run(server, source, "carpet list 漏斗");
        test.assertTrue(output.hasLink("/carpet hopperCounters"), "Translated rule descriptions were not searchable");

        output.messages.clear();
        run(server, source, "language zh_tw");
        Component traditional = connection.footer;
        test.assertTrue(output.contains("繁體中文") && traditional.getString().contains("敵對：")
                        && traditional.getString().contains("總計 0"), "Changing language did not refresh the Tab footer");
        verifyVanillaTextPackets(test, server, traditional, output.messages.getLast());
        run(server, source, "carpet hopperCounters");
        test.assertTrue(output.contains("規則 hopperCounters 目前值") && output.contains("預設值 false"), "Rule details did not use the selected locale");
        run(server, source, "language fr_fr");
        test.assertTrue(output.contains("不支援語言「fr_fr」") && connection.footer == traditional,
                "An unsupported locale changed the active language");

        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        ServerPlayer rejoined = new ServerPlayer(server, test.getLevel(), player.getGameProfile(), clientLanguage("en_us"));
        rejoined.load(saved);
        test.assertTrue(CarpetLanguage.forPlayer(rejoined).code().equals("zh_tw"), "Selected language was not persisted");
        ServerPlayer other = new ServerPlayer(server, test.getLevel(),
                new GameProfile(UUID.randomUUID(), "OtherLocale"), clientLanguage("en_gb"));
        test.assertTrue(CarpetLanguage.forPlayer(other).code().equals("en_us"), "Language choice affected another player");

        player.updateOptions(clientLanguage("zh_hk"));
        run(server, source, "language en_us");
        test.assertTrue(connection.footer.getString().contains("Hostile: ") && connection.footer.getString().contains("Total 0"),
                "Explicit English did not override the client's Chinese locale");
        run(server, source, "language auto");
        test.assertTrue(connection.footer.getString().contains("敵對："), "Hong Kong auto locale did not resolve to Traditional Chinese");
        player.updateOptions(clientLanguage("fr_fr"));
        MetricsHud.refresh(player);
        test.assertTrue(connection.footer.getString().contains("Hostile: ") && CarpetLanguage.preference(player) == null,
                "An unsupported client locale did not fall back to English in auto mode");

        // Server-wide language rule: non-auto forces the language below explicit per-player choices.
        CommandSourceStack op = source.withPermission(4);
        run(server, op, "carpet language zh_cn");
        ServerPlayer englishClient = new ServerPlayer(server, test.getLevel(),
                new GameProfile(UUID.randomUUID(), "EnglishClient"), clientLanguage("en_us"));
        test.assertTrue(CarpetLanguage.forPlayer(englishClient).code().equals("zh_cn"),
                "The language rule did not override the client language");
        run(server, op, "carpet language auto");
        test.assertTrue(CarpetLanguage.forPlayer(englishClient).code().equals("en_us"),
                "Auto language did not follow the client language again");
    }

    // GameTest ticks can run unthrottled. Allow two seconds of wall-clock time.
    @GameTest(template = "hopper_counter", batch = "create_login_notices", timeoutTicks = 20_000)
    public static void createLoginNoticesAreDelayedAndModScoped(GameTestHelper test) {
        var level = test.getLevel();
        var players = level.getServer().getPlayerList();
        var profile = new GameProfile(UUID.randomUUID(), "CreateNoticeTest");
        record Notice(Component text, long receivedAt) {}
        List<Notice> notices = new ArrayList<>();

        var viewer = new ServerPlayer(level.getServer(), level, profile, clientLanguage("zh_cn")) {
            @Override
            public void sendSystemMessage(Component message) {
                String text = message.getString();
                if (text.startsWith("[Carpet] 检测到已安装机械动力")
                        || text.startsWith("[Carpet] 检测到 Create CIR Addition")
                        || text.startsWith("并支持追踪动态结构实体")
                        || text.startsWith("详情请访问")
                        || text.startsWith("启用回收垃圾桶多批次")) {
                    notices.add(new Notice(message, System.nanoTime()));
                }
                super.sendSystemMessage(message);
            }
        };
        var connection = new RecordingConnection();
        var channel = new EmbeddedChannel();
        ((ConnectionChannelAccessor) (Connection) connection).neoforgeCarpet$setChannel(channel);
        NetworkRegistry.configureMockConnection(connection);
        long joinedAt = System.nanoTime();
        players.placeNewPlayer(connection, viewer,
                new CommonListenerCookie(profile, 0, viewer.clientInformation(), false, ConnectionType.NEOFORGE));
        CarpetLanguage.setPreference(viewer, CarpetLanguage.byCode("zh_cn"));
        long loggedInAt = System.nanoTime();
        long delay = TimeUnit.SECONDS.toNanos(2);
        test.assertTrue(notices.isEmpty(), "Create integration notices were sent during login");

        var mods = ModList.get();
        boolean create = mods.isLoaded("create");
        boolean cirAddition = mods.isLoaded("create_cir_addition");
        int expectedCount = (create ? 3 : 0) + (cirAddition ? 2 : 0);
        test.startSequence().thenWaitUntil(() ->
                test.assertTrue(System.nanoTime() - loggedInAt >= delay, "Waiting for delayed Create notices"))
                .thenExecuteAfter(4, () -> {
                    try {
                        test.assertTrue(notices.size() == expectedCount, "Wrong number of Create integration notices");
                        test.assertTrue(notices.stream().allMatch(notice -> notice.receivedAt() - joinedAt >= delay),
                                "A Create integration notice arrived before the delay elapsed");
                        if (create) {
                            test.assertTrue(notices.get(1).text().getString().contains("列车时刻表保护"),
                                    "Create integration notice was not localized");
                            Component message = notices.get(2).text();
                            test.assertTrue(message.visit((style, text) -> Optional.ofNullable(style.getClickEvent())
                                            .filter(click -> click.getAction() == ClickEvent.Action.OPEN_URL
                                                    && click.getValue().equals("https://github.com/CIR-Server/NeoForge-Carpet")),
                                    Style.EMPTY).isPresent(), "Create integration notice lost its GitHub link");
                        }
                        if (cirAddition) {
                            test.assertTrue(notices.getLast().text().getString().contains("启用回收垃圾桶多批次"),
                                    "Create CIR Addition integration notice was missing");
                        }
                    } finally {
                        players.remove(viewer);
                        channel.finishAndReleaseAll();
                    }
                }).thenSucceed();
    }

    @GameTest(template = "hopper_counter", batch = "cleanup_feedback")
    public static void cleanupReportsLocalizedEntityCounts(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var viewer = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "CleanupViewer"),
                clientLanguage("zh_cn"));
        CarpetLanguage.setPreference(viewer, CarpetLanguage.byCode("zh_cn"));
        var output = new RecordingSource();
        var source = viewer.createCommandSourceStack().withPermission(4).withSource(output);
        Vec3 position = Vec3.atCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        var dropped = new ItemEntity(level, position.x, position.y, position.z, new ItemStack(Items.COBBLESTONE, 32));
        test.assertTrue(level.addFreshEntity(dropped), "Could not spawn a dropped stack for cleanup");
        int itemCount = countCleanupTargets(server, EntityType.ITEM);
        run(server, source, "cleanup");
        if (ModList.get().isLoaded("create_cir_addition")) {
            test.assertTrue(!dropped.isRemoved() && output.contains("/cir forceCleanup"), "CIR cleanup redirect failed");
            dropped.discard();
        } else {
            test.assertTrue(dropped.isRemoved(), "Dropped stack survived cleanup");
            assertCleanupReply(test, output, "[Carpet] 已清理 " + itemCount + " 个掉落物，本清理方式无法找回。");
            output.clear();
            run(server, source, "cleanup");
            assertCleanupReply(test, output, "[Carpet] 已清理 0 个掉落物，本清理方式无法找回。");
        }

        var orb = new ExperienceOrb(level, position.x, position.y, position.z, 7);
        test.assertTrue(level.addFreshEntity(orb), "Could not spawn an orb for cleanup");
        int orbCount = countCleanupTargets(server, EntityType.EXPERIENCE_ORB);
        output.clear();
        run(server, source, "xpcleanup");
        test.assertTrue(orb.isRemoved(), "Experience orb survived cleanup");
        assertCleanupReply(test, output, "[Carpet] 已清理 " + orbCount + " 个经验球和 0 个P点。");
        output.clear();
        run(server, source, "xpcleanup");
        assertCleanupReply(test, output, "[Carpet] 已清理 0 个经验球和 0 个P点。");
        test.succeed();
    }

    private static int countCleanupTargets(MinecraftServer server, EntityType<?> type) {
        int count = 0;
        for (ServerLevel level : server.getAllLevels()) {
            count += level.getEntities(type, Entity::isAlive).size();
        }
        return count;
    }

    private static void assertCleanupReply(GameTestHelper test, RecordingSource output, String expected) {
        test.assertTrue(output.messages.size() == 1, "Expected one cleanup message, got " + output.messages);
        Component message = output.messages.getFirst();
        String text;
        if (message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents contents) {
            try {
                text = String.format(contents.getFallback(), contents.getArgs());
            } catch (RuntimeException exception) {
                text = contents.getFallback();
            }
        } else {
            text = message.getString();
        }
        test.assertTrue(text.equals(expected)
                        && TextColor.fromLegacyFormat(ChatFormatting.YELLOW).equals(message.getStyle().getColor()),
                "Expected a yellow cleanup message with the correct count, got " + text);
    }

    @GameTest(template = "hopper_counter", batch = "server_owner")
    public static void serverOwnerAssignmentAndReplacement(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var players = server.getPlayerList();
        var first = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "FirstOwner"),
                clientLanguage("zh_cn"));
        var second = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "SecondOwner"),
                clientLanguage("zh_cn"));
        var connection = new RecordingConnection();
        var firstChannel = joinOwnerTestPlayer(first, connection);
        var secondChannel = joinOwnerTestPlayer(second, new RecordingConnection());
        CarpetLanguage.setPreference(first, CarpetLanguage.byCode("zh_cn"));

        var output = new RecordingSource();
        var firstSource = first.createCommandSourceStack().withPermission(0);
        var secondSource = second.createCommandSourceStack().withPermission(0);
        var reporter = firstSource.withSource(output);
        var console = server.createCommandSourceStack();
        String assignFirst = "carpet serverOwner FirstOwner";
        String assignSecond = "carpet serverOwner SecondOwner";
        var root = server.getCommands().getDispatcher().getRoot();
        var moderation = List.of("kick", "ban", "ban-ip", "banlist", "pardon", "pardon-ip", "whitelist").stream()
                .map(root::getChild).toList();
        try {
            run(server, reporter.withPermission(4), assignFirst);
            test.assertTrue(output.contains("[Carpet]本指令用于设置服主，安全考量只能在服务端控制台执行"),
                    "An operator client did not receive the console-only message");
            run(server, console, assignFirst);
            output.clear();
            run(server, reporter, "owner");
            test.assertTrue(output.contains("[Carpet] 尚未设定服主，请通过控制台设定"),
                    "An unmarked command source set the owner");

            ServerOwnerCommands.runConsoleInput(console, assignFirst, () -> run(server, console, assignFirst));
            test.assertTrue(connection.chat.contains("[Carpet] FirstOwner 是本服务器的服主"),
                    "The owner assignment was not broadcast");
            test.assertTrue(moderation.stream().allMatch(node -> node != null && node.canUse(firstSource)),
                    "The owner did not receive the moderation commands");
            test.assertTrue(moderation.stream().noneMatch(node -> node.canUse(secondSource.withEntity(first))),
                    "The acting player could borrow the owner's permissions");
            output.clear();
            run(server, reporter, "owner");
            test.assertTrue(output.contains("[Carpet] 本服务器的服主是 FirstOwner"), "Owner query missed the assignment");

            ServerOwnerCommands.runConsoleInput(console, assignSecond, () -> run(server, console, assignSecond));
            test.assertTrue(moderation.stream().noneMatch(node -> node.canUse(firstSource)),
                    "The previous owner kept their owner permissions");
            test.assertTrue(moderation.stream().allMatch(node -> node.canUse(secondSource)),
                    "The replacement owner did not receive the moderation commands");
            output.clear();
            run(server, reporter, "owner");
            test.assertTrue(output.contains("[Carpet] 本服务器的服主是 SecondOwner"), "Owner query missed the replacement");
        } finally {
            players.remove(first);
            players.remove(second);
            firstChannel.finishAndReleaseAll();
            secondChannel.finishAndReleaseAll();
        }
        test.succeed();
    }

    private static EmbeddedChannel joinOwnerTestPlayer(ServerPlayer player, RecordingConnection connection) {
        var channel = new EmbeddedChannel();
        ((ConnectionChannelAccessor) (Connection) connection).neoforgeCarpet$setChannel(channel);
        NetworkRegistry.configureMockConnection(connection);
        player.server.getPlayerList().placeNewPlayer(connection, player, new CommonListenerCookie(
                player.getGameProfile(), 0, player.clientInformation(), false, ConnectionType.NEOFORGE));
        return channel;
    }

    private static ClientInformation clientLanguage(String language) {
        ClientInformation defaults = ClientInformation.createDefault();
        return new ClientInformation(language, defaults.viewDistance(), defaults.chatVisibility(), defaults.chatColors(),
                defaults.modelCustomisation(), defaults.mainHand(), defaults.textFilteringEnabled(), defaults.allowsListing());
    }

    private static void verifyVanillaTextPackets(GameTestHelper test, MinecraftServer server, Component footer, Component menu) {
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess(), ConnectionType.OTHER);
        try {
            ClientboundTabListPacket.STREAM_CODEC.encode(wire, new ClientboundTabListPacket(Component.empty(), footer));
            Component decoded = ClientboundTabListPacket.STREAM_CODEC.decode(wire).footer();
            boolean coloredCounter = decoded.visit((style, value) -> {
                var color = style.getColor();
                return value.equals("white") && color != null && color.getValue() == DyeColor.WHITE.getTextColor()
                        ? Optional.of(true) : Optional.empty();
            }, Style.EMPTY).isPresent();
            test.assertTrue(decoded.getString().equals(footer.getString()) && coloredCounter,
                    "Vanilla Tab packet lost translated text or its color");
            wire.clear();
            ClientboundSystemChatPacket.STREAM_CODEC.encode(wire, new ClientboundSystemChatPacket(menu, false));
            Component decodedMenu = ClientboundSystemChatPacket.STREAM_CODEC.decode(wire).content();
            RecordingSource output = new RecordingSource();
            output.sendSystemMessage(decodedMenu);
            test.assertTrue(output.contains("繁體中文") && output.hasLink("/language auto"),
                    "Vanilla chat packet lost the language menu text or click action");
        } finally {
            wire.release();
        }
    }

    private static void verifyMobcapsDisplays(GameTestHelper test, MinecraftServer server, CommandSourceStack source,
                                               RecordingConnection connection, RecordingSource output) {
        run(server, source, "log mobcaps overworld");
        List<String> localized = connection.footer.getString().lines().toList();
        test.assertTrue(localized.size() == 5 && localized.get(1).startsWith("敌对：")
                        && localized.get(1).contains("被动：") && localized.get(1).contains("美西螈：")
                        && localized.get(2).startsWith("地下水生：") && localized.get(2).contains("水生环境："),
                "Localized mobcaps were not split into two Chinese lines");

        run(server, source, "log carpetLegacyMobcaps");
        Component legacyFooter = connection.footer;
        List<String> legacy = legacyFooter.getString().lines().toList();
        test.assertTrue(legacy.size() == 4 && legacy.get(1).matches("(?:-|\\d+)/-?\\d+(?:,(?:-|\\d+)/-?\\d+){7,}"),
                "Legacy mobcaps were not shown as one comma-separated line of counts and caps");
        test.assertTrue(!legacyFooter.getString().contains("敌对"), "Both mobcaps styles appeared in the footer");
        verifyLegacyMobcapColors(test, legacyFooter, legacy.get(1));

        run(server, source, "log mobcaps clear");
        test.assertTrue(connection.footer == legacyFooter, "Clearing the inactive style replaced the active footer");
        output.messages.clear();
        run(server, source, "log");
        test.assertTrue(output.contains("minecraft:overworld") && output.hasLink("/log carpetLegacyMobcaps clear")
                        && !output.hasLink("/log mobcaps clear"),
                "Switching mobcaps styles lost the dimension or left two active subscriptions");

        run(server, source, "log mobcaps nether");
        test.assertTrue(connection.footer != legacyFooter, "An explicit dimension did not change the mobcaps style");
        output.messages.clear();
        run(server, source, "log");
        test.assertTrue(output.hasLink("/log mobcaps clear") && !output.hasLink("/log carpetLegacyMobcaps clear"),
                "Changing the mobcaps dimension left the old style subscribed");
    }

    private static void verifyLegacyMobcapColors(GameTestHelper test, Component footer, String line) {
        Component display = footer.getSiblings().stream().filter(part -> part.getString().equals(line)).findFirst().orElseThrow();
        List<ChatFormatting> capColors = List.of(ChatFormatting.DARK_RED, ChatFormatting.DARK_GREEN,
                ChatFormatting.DARK_GRAY, ChatFormatting.WHITE, ChatFormatting.WHITE, ChatFormatting.DARK_BLUE,
                ChatFormatting.DARK_AQUA, ChatFormatting.WHITE);
        List<Component> parts = display.getSiblings();
        for (int i = 0; i < capColors.size(); i++) {
            int offset = i * 4;
            Component count = parts.get(offset);
            if (count.getString().equals("-")) {
                test.assertTrue(hasColor(count, ChatFormatting.GRAY), "A missing count did not use gray");
            }
            test.assertTrue(hasColor(parts.get(offset + 1), ChatFormatting.GRAY), "The cap divider did not use gray");
            test.assertTrue(hasColor(parts.get(offset + 2), capColors.get(i)), "The cap did not use its category color");
            if (i < capColors.size() - 1) {
                test.assertTrue(hasColor(parts.get(offset + 3), ChatFormatting.GRAY), "A separator did not use gray");
            }
        }
    }

    private static boolean hasColor(Component component, ChatFormatting color) {
        return TextColor.fromLegacyFormat(color).equals(component.getStyle().getColor());
    }

    private static void verifyRuleCommands(GameTestHelper test, MinecraftServer server,
                                           CommandSourceStack source, RecordingSource output) {
        CommandSourceStack playerSource = source.withPermission(0);
        var ruleValue = server.getCommands().getDispatcher().findNode(List.of("carpet", "hopperCounters", "enabled"));
        test.assertTrue(!ruleValue.canUse(playerSource), "Non-operators can change the hopper counter rule");

        run(server, playerSource, "carpet");
        test.assertTrue(output.hasLink("/carpet list") && output.hasLink("/carpet list feature"),
                "The rule overview has no clickable list and category links");
        for (String query : List.of("", " feature", " HOPPER", " wool")) {
            output.messages.clear();
            run(server, playerSource, "carpet list" + query);
            test.assertTrue(output.hasLink("/carpet hopperCounters"), "Rules did not match filter " + query);
        }
        output.messages.clear();
        run(server, playerSource, "carpet list missing_rule");
        test.assertTrue(output.contains("No matching rules") && !output.hasLink("/carpet hopperCounters"),
                "An unmatched query returned an unrelated rule");

        output.messages.clear();
        run(server, playerSource, "carpet hopperCounters");
        test.assertTrue(output.contains("Startup default false") && !output.hasLink("/carpet hopperCounters true"),
                "A read-only player did not receive a read-only rule page");
        run(server, source, "carpet hopperCounters");
        test.assertTrue(output.hasLink("/carpet hopperCounters true") && output.hasLink("/carpet hopperCounters false"),
                "An operator did not receive links to change the rule");
        output.clear();
        run(server, source, "carpet preventLootOverflow");
        test.assertTrue(output.contains("Click to set [true], [false], [Set as default]")
                        && !output.contains("rules.prevent_loot_overflow"),
                "Rule details did not use the localized description or raw value buttons");
        if (net.neoforged.fml.ModList.get().isLoaded("create")) {
            verifyGroupedRuleCommands(test, server, source, output);
        }

        output.messages.clear();
        run(server, playerSource, "carpet list command");
        test.assertTrue(output.hasLink("/carpet commandPlayer") && output.hasLink("/carpet allowSpawningOfflinePlayers")
                && output.hasLink("/carpet allowListingFakePlayers"), "Player rules are missing from the command category");
        String originalPlayerRule = NeoForgeCarpet.playerCommandPermission();
        boolean originalOfflineRule = NeoForgeCarpet.allowSpawningOfflinePlayers();
        boolean originalListingRule = NeoForgeCarpet.allowListingFakePlayers();
        try {
            run(server, source, "carpet commandPlayer invalid");
            test.assertTrue(NeoForgeCarpet.playerCommandPermission().equals(originalPlayerRule),
                    "An invalid permission was written to the world config");
            run(server, source, "carpet commandPlayer true");
            test.assertTrue(NeoForgeCarpet.canUsePlayerCommands(playerSource), "The live /player permission was not updated");
            run(server, playerSource, "carpet commandPlayer false");
            test.assertTrue(NeoForgeCarpet.canUsePlayerCommands(playerSource), "A non-operator changed the /player permission");
            run(server, source, "carpet allowSpawningOfflinePlayers false");
            run(server, source, "carpet allowListingFakePlayers true");
            test.assertTrue(!NeoForgeCarpet.allowSpawningOfflinePlayers() && NeoForgeCarpet.allowListingFakePlayers(),
                    "The player rules did not update the game config");
        } finally {
            run(server, source, "carpet commandPlayer " + originalPlayerRule);
            run(server, source, "carpet allowSpawningOfflinePlayers " + originalOfflineRule);
            run(server, source, "carpet allowListingFakePlayers " + originalListingRule);
        }

        run(server, source, "carpet defaultLoggers tps,carpetLegacyMobcaps");
        test.assertTrue(neoforge_carpet.settings.CarpetSettings.defaultLoggers.value()
                        .equals("tps,carpetLegacyMobcaps"),
                "defaultLoggers rejected the tps,carpetLegacyMobcaps combination");
        run(server, source, "carpet defaultLoggers none");
        verifySavedRuleDefaults(test, server, source, output);
    }

    private static void verifyGroupedRuleCommands(GameTestHelper test, MinecraftServer server,
                                                  CommandSourceStack source, RecordingSource output) {
        var rule = neoforge_carpet.settings.CarpetSettings.createContraptionOverflow;
        String startup = rule.startupValue();
        String current = rule.value();
        String next = current.equals("pause") ? "drop" : "pause";
        String path = "create contraptionOverflow";
        try {
            output.clear();
            run(server, source, "carpet create");
            test.assertTrue(output.hasLink("/carpet " + path) && !output.hasLink("/carpet createContraptionOverflow"),
                    "The Create menu did not use grouped links");
            output.clear();
            run(server, source.withPermission(0), "carpet " + path);
            test.assertTrue(!output.hasLink("/carpet " + path + " pause")
                            && !output.hasLink("/carpet setDefault " + path + " " + current),
                    "Read-only players received mod rule edit links");
            output.clear();
            run(server, source, "carpet " + path + " " + next);
            test.assertTrue(rule.value().equals(next) && rule.startupValue().equals(startup)
                            && output.contains("Set rule " + path + " to " + next)
                            && output.hasLink("/carpet setDefault " + path + " " + next),
                    "Grouped edits must show their new value without changing the startup value");
            run(server, source, "carpet setDefault " + path + " " + next);
            test.assertTrue(rule.startupValue().equals(next), "Grouped setDefault did not persist");
            run(server, source, "carpet removeDefault " + path);
            test.assertTrue(rule.startupValue().equals(rule.defaultValue), "Grouped removeDefault did not reset");
            run(server, source, "carpet createContraptionOverflow " + next);
            test.assertTrue(rule.value().equals(next), "A legacy command block lost its rule");
        } finally {
            rule.apply(startup);
            if (!startup.equals(current)) {
                rule.applyForSession(current);
            }
        }
    }

    private static void verifySavedRuleDefaults(GameTestHelper test, MinecraftServer server,
                                               CommandSourceStack source, RecordingSource output) {
        var config = net.neoforged.fml.config.ModConfigs.getFileMap().get("neoforge_carpet-server.toml").getFullPath();
        boolean previous = neoforge_carpet.settings.CarpetSettings.fogOff.value();
        try {
            boolean previousDefault = Files.readString(config).lines().anyMatch("fogOff = true"::equals);
            try {
                run(server, source, "carpet removeDefault fogOff");
                output.clear();
                run(server, source, "carpet fogOff true");
                test.assertTrue(output.hasLink("/carpet setDefault fogOff true")
                                && !output.hasLink("/carpet removeDefault fogOff"),
                        "Changing fogOff did not offer to save the current value");
                test.assertTrue(neoforge_carpet.settings.CarpetSettings.fogOff.value()
                                && Files.readString(config).lines().anyMatch("fogOff = false"::equals),
                        "Changing fogOff for the session also overwrote its startup value");

                output.clear();
                run(server, source, "carpet setDefault fogOff true");
                test.assertTrue(output.contains("Startup default true")
                                && Files.readString(config).lines().anyMatch("fogOff = true"::equals),
                        "setDefault did not write and display the new fogOff startup value");

                run(server, source, "carpet fogOff false");
                output.clear();
                run(server, source, "carpet list defaults");
                test.assertTrue(!neoforge_carpet.settings.CarpetSettings.fogOff.value()
                                && output.contains("fogOff  true")
                                && Files.readString(config).lines().anyMatch("fogOff = true"::equals),
                        "The saved fogOff default disappeared after a temporary override");
                run(server, source, "carpet removeDefault fogOff");
                test.assertTrue(Files.readString(config).lines().anyMatch("fogOff = false"::equals),
                        "removeDefault did not restore the built-in fogOff value");
            } finally {
                run(server, source, "carpet setDefault fogOff " + previousDefault);
                if (previous != previousDefault) {
                    run(server, source, "carpet fogOff " + previous);
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the test server configuration", ex);
        }
    }

    private static HopperBlockEntity placeHopper(GameTestHelper test, BlockPos pos, ItemStack stack) {
        return placeHopper(test, pos, Direction.EAST, stack);
    }

    private static HopperBlockEntity placeHopper(GameTestHelper test, BlockPos pos, Direction facing, ItemStack stack) {
        test.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        HopperBlockEntity hopper = test.getBlockEntity(pos);
        hopper.setItem(0, stack);
        return hopper;
    }

    private static void placeModReceiver(GameTestHelper test, String namespace, String blockId,
                                         BlockPos hopper, Direction facing, Item item) {
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(namespace, blockId))
                .orElseThrow();
        test.setBlock(hopper.relative(facing), block);
        placeHopper(test, hopper, facing, new ItemStack(item));
    }

    private static void assertModTransfer(GameTestHelper test, BlockPos hopper, Direction facing, Item item, String name) {
        IItemHandler inventory = test.getLevel().getCapability(Capabilities.ItemHandler.BLOCK,
                test.absolutePos(hopper.relative(facing)), facing.getOpposite());
        test.assertTrue(inventory != null, name + " has no inventory capability on the hopper side");
        int count = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        test.assertTrue(count == 1, "Hopper did not transfer its item to " + name);
    }

    private static void run(MinecraftServer server, CommandSourceStack source, String command) {
        server.getCommands().performPrefixedCommand(source, command);
    }

    private static final class RecordingConnection extends Connection {
        private Component footer = Component.empty();
        private final List<String> chat = new ArrayList<>();
        private final List<ScarpetShapesPayload> shapes = new ArrayList<>();
        private int particlePackets;

        private RecordingConnection() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener, boolean flush) {
            if (packet instanceof ClientboundTabListPacket tabList) {
                footer = tabList.footer();
            } else if (packet instanceof ClientboundSystemChatPacket message && !message.overlay()) {
                chat.add(message.content().getString());
            } else if (packet instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof ScarpetShapesPayload shapePayload) {
                shapes.add(shapePayload);
            } else if (packet instanceof ClientboundLevelParticlesPacket) {
                particlePackets++;
            }
        }
    }

    static final class RecordingSource implements CommandSource {
        private final List<Component> messages = new ArrayList<>();

        boolean contains(String text) {
            return messages.stream().anyMatch(message -> message.getString().contains(text));
        }

        void clear() {
            messages.clear();
        }

        private boolean hasLink(String command) {
            return messages.stream().anyMatch(message -> message.visit((style, text) ->
                    Optional.ofNullable(style.getClickEvent()).filter(click ->
                            click.getAction() == ClickEvent.Action.RUN_COMMAND && click.getValue().equals(command)),
                    Style.EMPTY).isPresent());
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

