package neoforge_carpet.command;

import neoforge_carpet.player.EntityPlayerActionPack;
import neoforge_carpet.player.EntityPlayerActionPack.Action;
import neoforge_carpet.player.EntityPlayerActionPack.ActionType;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.ServerPlayerInterface;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.BotInventoryMenu;
import neoforge_carpet.settings.CarpetSettings;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.fml.ModList;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.GameModeArgument;
import net.minecraft.commands.arguments.coordinates.RotationArgument;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.SharedSuggestionProvider.suggest;

// Command tree adapted from Fabric Carpet 1.4.147 (see NOTICE.md).
public final class PlayerCommands
{
    static void register(CommandDispatcher<CommandSourceStack> dispatcher)
    {
        LiteralArgumentBuilder<CommandSourceStack> command = literal("player")
                .requires(NeoForgeCarpet::canUsePlayerCommands)
                .then(argument("player", StringArgumentType.word())
                        .suggests((c, b) -> suggest(getPlayerSuggestions(c.getSource()), b))
                        .then(literal("stop").executes(manipulation(EntityPlayerActionPack::stopAll)))
                        .then(makeActionCommand("use", ActionType.USE))
                        .then(makeActionCommand("jump", ActionType.JUMP))
                        .then(makeActionCommand("attack", ActionType.ATTACK))
                        .then(makeActionCommand("drop", ActionType.DROP_ITEM))
                        .then(makeDropCommand("drop", false))
                        .then(makeActionCommand("dropStack", ActionType.DROP_STACK))
                        .then(makeDropCommand("dropStack", true))
                        .then(makeActionCommand("dropstack", ActionType.DROP_STACK))
                        .then(makeDropCommand("dropstack", true))
                        .then(makeActionCommand("swapHands", ActionType.SWAP_HANDS))
                        .then(literal("hotbar")
                                .then(argument("slot", IntegerArgumentType.integer(1, 9))
                                        .executes(c -> manipulate(c, ap -> ap.setSlot(IntegerArgumentType.getInteger(c, "slot"))))))
                        .then(literal("kill").executes(PlayerCommands::kill))
                        .then(literal("inventory").executes(PlayerCommands::openInventory))
                        .then(literal("refill").executes(c -> refill(c, null))
                                .then(argument("enabled", BoolArgumentType.bool())
                                        .executes(c -> refill(c, BoolArgumentType.getBool(c, "enabled")))))
                        .then(literal("shadow").executes(PlayerCommands::shadow))
                        .then(literal("mount").executes(manipulation(ap -> ap.mount(true)))
                                .then(literal("anything").executes(manipulation(ap -> ap.mount(false)))))
                        .then(literal("dismount").executes(manipulation(EntityPlayerActionPack::dismount)))
                        .then(literal("sneak").executes(manipulation(ap -> ap.setSneaking(true))))
                        .then(literal("unsneak").executes(manipulation(ap -> ap.setSneaking(false))))
                        .then(literal("sprint").executes(manipulation(ap -> ap.setSprinting(true))))
                        .then(literal("unsprint").executes(manipulation(ap -> ap.setSprinting(false))))
                        .then(literal("look")
                                .then(literal("north").executes(manipulation(ap -> ap.look(Direction.NORTH))))
                                .then(literal("south").executes(manipulation(ap -> ap.look(Direction.SOUTH))))
                                .then(literal("east").executes(manipulation(ap -> ap.look(Direction.EAST))))
                                .then(literal("west").executes(manipulation(ap -> ap.look(Direction.WEST))))
                                .then(literal("up").executes(manipulation(ap -> ap.look(Direction.UP))))
                                .then(literal("down").executes(manipulation(ap -> ap.look(Direction.DOWN))))
                                .then(literal("at").then(argument("position", Vec3Argument.vec3())
                                        .executes(c -> manipulate(c, ap -> ap.lookAt(Vec3Argument.getVec3(c, "position"))))))
                                .then(argument("direction", RotationArgument.rotation())
                                        .executes(c -> manipulate(c, ap -> ap.look(RotationArgument.getRotation(c, "direction").getRotation(c.getSource())))))
                        ).then(literal("turn")
                                .then(literal("left").executes(manipulation(ap -> ap.turn(-90, 0))))
                                .then(literal("right").executes(manipulation(ap -> ap.turn(90, 0))))
                                .then(literal("back").executes(manipulation(ap -> ap.turn(180, 0))))
                                .then(argument("rotation", RotationArgument.rotation())
                                        .executes(c -> manipulate(c, ap -> ap.turn(RotationArgument.getRotation(c, "rotation").getRotation(c.getSource())))))
                        ).then(literal("move").executes(manipulation(EntityPlayerActionPack::stopMovement))
                                .then(literal("forward").executes(manipulation(ap -> ap.setForward(1))))
                                .then(literal("backward").executes(manipulation(ap -> ap.setForward(-1))))
                                .then(literal("left").executes(manipulation(ap -> ap.setStrafing(1))))
                                .then(literal("right").executes(manipulation(ap -> ap.setStrafing(-1))))
                        ).then(literal("spawn").executes(PlayerCommands::spawn)
                                .then(literal("in").requires((player) -> player.hasPermission(2))
                                        .then(argument("gamemode", GameModeArgument.gameMode())
                                        .executes(PlayerCommands::spawn)))
                                .then(literal("at").then(argument("position", Vec3Argument.vec3()).executes(PlayerCommands::spawn)
                                        .then(literal("facing").then(argument("direction", RotationArgument.rotation()).executes(PlayerCommands::spawn)
                                                .then(literal("in").then(argument("dimension", DimensionArgument.dimension()).executes(PlayerCommands::spawn)
                                                        .then(literal("in").requires((player) -> player.hasPermission(2))
                                                                .then(argument("gamemode", GameModeArgument.gameMode())
                                                                .executes(PlayerCommands::spawn)
                                                        )))
                                        )))
                                ))
                        )
                );
        if (ModList.get().isLoaded("ftbteams")) {
            command.then(argument("player", StringArgumentType.word())
                    .then(literal("joinFTBTeam")
                            .requires(source -> CarpetSettings.allows(source, CarpetSettings.fakePlayerJoinTeams))
                            .then(argument("team", StringArgumentType.greedyString())
                                    .suggests((context, builder) -> FtbTeamCommands.suggest(builder))
                                    .executes(PlayerCommands::joinFtbTeam))));
        }
        var target = dispatcher.register(command).getChild("player");
        // Brigadier 1.3.10 enumerates getChildren() for suggestions and client sync,
        // but parses exact words through a separate literal index. Hide these aliases
        // only from the public view so existing macros and functions still work.
        for (String action : List.of("attack", "use", "jump", "drop", "dropStack", "dropstack", "swapHands")) {
            target.getChild(action).getChildren().removeIf(node -> node.getName().equals("continue"));
        }
        target.getChildren().removeIf(node -> node.getName().equals("dropstack"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> makeActionCommand(String actionName, ActionType type)
    {
        return literal(actionName)
                .executes(manipulation(ap -> ap.start(type, Action.once())))
                .then(literal("once").executes(manipulation(ap -> ap.start(type, Action.once()))))
                .then(literal("continuous").executes(manipulation(ap -> ap.start(type, Action.continuous()))))
                .then(literal("continue").executes(manipulation(ap -> ap.start(type, Action.continuous()))))
                .then(literal("stop").executes(manipulation(ap -> ap.start(type, null))))
                .then(literal("interval").then(argument("ticks", IntegerArgumentType.integer(1))
                        .executes(c -> manipulate(c, ap -> ap.start(type, Action.interval(IntegerArgumentType.getInteger(c, "ticks")))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> makeDropCommand(String actionName, boolean dropAll)
    {
        return literal(actionName)
                .then(literal("all").executes(manipulation(ap -> ap.drop(-2, dropAll))))
                .then(literal("mainhand").executes(manipulation(ap -> ap.drop(-1, dropAll))))
                .then(literal("offhand").executes(manipulation(ap -> ap.drop(40, dropAll))))
                .then(argument("slot", IntegerArgumentType.integer(0, 40)).
                        executes(c -> manipulate(c, ap -> ap.drop(IntegerArgumentType.getInteger(c, "slot"), dropAll))));
    }

    private static Collection<String> getPlayerSuggestions(CommandSourceStack source)
    {
        Set<String> players = new LinkedHashSet<>(List.of("Steve", "Alex"));
        for (ServerPlayer target : source.getServer().getPlayerList().getPlayers()) {
            String name = target.getGameProfile().getName();
            if (target instanceof CarpetPlayer || controlsSelf(source, target)) players.add(name);
            else players.removeIf(name::equalsIgnoreCase);
        }
        return players;
    }

    private static boolean controlsSelf(CommandSourceStack source, ServerPlayer player) {
        // /execute as changes the entity, but not the original command source.
        return source.source == player && source.getEntity() == player;
    }

    private static ServerPlayer controlledPlayer(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        String name = StringArgumentType.getString(context, "player");
        ServerPlayer target = source.getServer().getPlayerList().getPlayerByName(name);
        if (target == null) {
            fail(source, "missing");
            return null;
        }
        if (target instanceof CarpetPlayer || controlsSelf(source, target)) return target;
        fail(source, "other_player");
        return null;
    }

    private static CarpetPlayer requireFake(CommandContext<CommandSourceStack> context)
    {
        ServerPlayer target = controlledPlayer(context);
        if (target == null) return null;
        if (target instanceof CarpetPlayer fake) return fake;
        fail(context.getSource(), "fake_only");
        return null;
    }

    private static int joinFtbTeam(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        CarpetPlayer bot = requireFake(context);
        if (bot == null) return 0;
        if (bot.isShadow() || bot.hasProtectedInventory()) {
            return fail(context.getSource(), "ftb_team_protected_player");
        }
        return FtbTeamCommands.join(context.getSource(), bot, StringArgumentType.getString(context, "team"));
    }

    private static int openInventory(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        CarpetPlayer bot = requireFake(context);
        if (bot == null) return 0;
        if (bot.hasProtectedInventory()) return fail(context.getSource(), "protected_inventory");
        if (!CarpetSettings.openFakePlayerInventory.value()) return fail(context.getSource(), "inventory_disabled");
        var viewer = context.getSource().getPlayerOrException();
        if (!controlsSelf(context.getSource(), viewer)) return fail(context.getSource(), "other_player");
        return BotInventoryMenu.open(viewer, bot);
    }

    private static GameProfile spawnProfile(CommandSourceStack source, String name)
    {
        MinecraftServer server = source.getServer();
        PlayerList players = server.getPlayerList();
        if (players.getPlayerByName(name) != null) {
            fail(source, "exists", name);
            return null;
        }
        GameProfile profile = server.usesAuthentication() ? server.getProfileCache().get(name).orElse(null)
                : new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        return validateSpawnProfile(source, name, profile);
    }

    private static GameProfile validateSpawnProfile(CommandSourceStack source, String name, GameProfile profile) {
        PlayerList players = source.getServer().getPlayerList();
        if (players.getPlayerByName(name) != null) {
            fail(source, "exists", name);
            return null;
        }
        if (profile == null) {
            if (!NeoForgeCarpet.allowSpawningOfflinePlayers()) {
                fail(source, "profile_missing", name);
                return null;
            }
            profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name);
        }
        if (players.getPlayer(profile.getId()) != null) {
            fail(source, "exists", name);
            return null;
        }
        if (players.getBans().isBanned(profile)) {
            fail(source, "banned", name);
            return null;
        }
        if (CarpetPlayer.isWhitelistedProfile(players, profile)) {
            if (!NeoForgeCarpet.allowSpawningWhitelistedPlayers()) {
                fail(source, "whitelisted_spawn_disabled");
                return null;
            }
            if (!source.hasPermission(2)) {
                fail(source, "whitelisted");
                return null;
            }
        }
        return profile;
    }

    public static CarpetPlayer restoreBot(CommandSourceStack source, String name, UUID savedId, ServerLevel level,
                                          Vec3 position, float yaw, float pitch, GameType mode, boolean flying) {
        if (name.isEmpty() || name.length() > maxNameLength(source.getServer())
                || !Level.isInSpawnableBounds(BlockPos.containing(position))) {
            return null;
        }
        GameProfile profile = spawnProfile(source, name);
        if (profile == null || !savedId.equals(profile.getId())
                || CarpetPlayer.isWhitelistedProfile(source.getServer().getPlayerList(), profile)) {
            return null;
        }
        return CarpetPlayer.restore(level, profile, position, yaw, pitch, mode, flying);
    }

    private static int kill(CommandContext<CommandSourceStack> context)
    {
        CarpetPlayer fake = requireFake(context);
        if (fake == null) return 0;
        fake.kill();
        return 1;
    }

    private static int refill(CommandContext<CommandSourceStack> context, Boolean enabled)
    {
        CarpetPlayer fake = requireFake(context);
        if (fake == null) return 0;
        fake.setRefillEnabled(enabled == null ? !fake.refillEnabled() : enabled);
        return CarpetCommands.reply(context.getSource(), CarpetLanguage.forSource(context.getSource())
                .text(fake.refillEnabled() ? "player.refill_on" : "player.refill_off", fake.getScoreboardName()));
    }

    @FunctionalInterface
    interface SupplierWithCSE<T>
    {
        T get() throws CommandSyntaxException;
    }

    private static <T> T getArgOrDefault(SupplierWithCSE<T> getter, T defaultValue) throws CommandSyntaxException
    {
        try
        {
            return getter.get();
        }
        catch (IllegalArgumentException e)
        {
            return defaultValue;
        }
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        CommandSourceStack source = context.getSource();
        Vec3 pos = getArgOrDefault(
                () -> Vec3Argument.getVec3(context, "position"),
                source.getPosition()
        );
        Vec2 facing = getArgOrDefault(
                () -> RotationArgument.getRotation(context, "direction").getRotation(source),
                source.getRotation()
        );
        ServerLevel level = getArgOrDefault(() -> DimensionArgument.getDimension(context, "dimension"), source.getLevel());
        GameType mode = GameType.CREATIVE;
        boolean flying = false;
        if (source.getEntity() instanceof ServerPlayer sender)
        {
            mode = sender.gameMode.getGameModeForPlayer();
            flying = sender.getAbilities().flying;
        }
        try {
            mode = GameModeArgument.getGameMode(context, "gamemode");
        } catch (IllegalArgumentException notPresent) {}

        if (isCreativeSpawnForbidden(source, mode)) {
            return fail(source, "creative_mode_forbidden");
        }

        if (mode == GameType.SPECTATOR)
        {
            // Force override flying to true for spectator players, or they will fell out of the world.
            flying = true;
        } else if (mode.isSurvival())
        {
            // Force override flying to false for survival-like players, or they will fly too
            flying = false;
        }
        String playerName = withNameAffixes(StringArgumentType.getString(context, "player"));
        return spawnFromCommand(source, playerName, level, pos, facing, mode, flying);
    }

    private static int spawnFromCommand(CommandSourceStack source, String name, ServerLevel level, Vec3 pos,
                                        Vec2 facing, GameType mode, boolean flying) {
        if (!canSpawnAt(source, name, pos)) {
            return 0;
        }
        MinecraftServer server = source.getServer();
        if (!server.usesAuthentication()) {
            return spawnWithReply(source, name, new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name),
                    level, pos, facing, mode, flying);
        }
        if (server.getPlayerList().getPlayerByName(name) != null) {
            return fail(source, "exists", name);
        }

        // A cache miss can perform and retry Mojang requests. Only the lookup may run off-thread.
        CompletableFuture<Optional<GameProfile>> lookup;
        try {
            lookup = server.getProfileCache().getAsync(name.toLowerCase(Locale.ROOT));
        } catch (RuntimeException error) {
            NeoForgeCarpet.LOGGER.warn("Could not start the profile lookup for fake player {}", name, error);
            return fail(source, "profile_lookup_failed", name);
        }
        lookup.whenCompleteAsync((resolved, error) -> {
            if (!server.isRunning() || server.isStopped()
                    || source.getEntity() instanceof ServerPlayer sender
                        && server.getPlayerList().getPlayer(sender.getUUID()) != sender) {
                return;
            }
            if (error != null) {
                NeoForgeCarpet.LOGGER.warn("Could not resolve the profile for fake player {}", name, error);
                fail(source, "profile_lookup_failed", name);
                return;
            }
            if (!canSpawnAt(source, name, pos)) {
                return;
            }
            if (isCreativeSpawnForbidden(source, mode)) {
                fail(source, "creative_mode_forbidden");
                return;
            }
            if (server.getLevel(level.dimension()) != level) {
                fail(source, "position", name);
                return;
            }
            try {
                spawnWithReply(source, name, resolved.orElse(null), level, pos, facing, mode, flying);
            } catch (RuntimeException spawnError) {
                NeoForgeCarpet.LOGGER.error("Could not spawn fake player {}", name, spawnError);
                fail(source, "spawn_failed", name);
            }
        }, server);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("player.profile_lookup_pending", name));
    }

    private static int spawnWithReply(CommandSourceStack source, String name, GameProfile candidate,
                                      ServerLevel level, Vec3 pos, Vec2 facing, GameType mode, boolean flying) {
        GameProfile profile = validateSpawnProfile(source, name, candidate);
        if (profile == null) {
            return 0;
        }
        CarpetPlayer bot = CarpetPlayer.spawn(level, profile, pos, facing.y, facing.x, mode, flying);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("player.spawned", bot.getScoreboardName()));
    }

    private static boolean isCreativeSpawnForbidden(CommandSourceStack source, GameType mode) {
        return mode == GameType.CREATIVE && source.getEntity() instanceof ServerPlayer sender
                && sender.gameMode.getGameModeForPlayer() != GameType.CREATIVE
                && !CarpetSettings.allows(source, CarpetSettings.allowSpawningCreativePlayers);
    }

    private static String withNameAffixes(String name) {
        String prefix = CarpetSettings.fakePlayerNamePrefix.value();
        if (!prefix.equals(CarpetSettings.NO_PLAYER_NAME_AFFIX)
                && !name.regionMatches(true, 0, prefix, 0, prefix.length())) {
            name = prefix + name;
        }
        String suffix = CarpetSettings.fakePlayerNameSuffix.value();
        if (!suffix.equals(CarpetSettings.NO_PLAYER_NAME_AFFIX)
                && !name.regionMatches(true, name.length() - suffix.length(), suffix, 0, suffix.length())) {
            name += suffix;
        }
        return name;
    }

    public static CarpetPlayer spawn(CommandSourceStack source, String name, ServerLevel level, Vec3 pos,
                                     float yaw, float pitch, GameType mode, boolean flying)
    {
        if (!canSpawnAt(source, name, pos)) return null;
        GameProfile profile = spawnProfile(source, name);
        return profile == null ? null : CarpetPlayer.spawn(level, profile, pos, yaw, pitch, mode, flying);
    }

    private static boolean canSpawnAt(CommandSourceStack source, String name, Vec3 pos) {
        if (!NeoForgeCarpet.canUsePlayerCommands(source)) {
            return false;
        }
        if (name.length() > maxNameLength(source.getServer())) {
            fail(source, "name_length", name);
            return false;
        }
        if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) {
            fail(source, "position", name);
            return false;
        }
        return true;
    }

    private static int maxNameLength(MinecraftServer server)
    {
        return server.getPort() >= 0 ? SharedConstants.MAX_PLAYER_NAME_LENGTH : 40;
    }

    private static int manipulate(CommandContext<CommandSourceStack> context, Consumer<EntityPlayerActionPack> action)
    {
        ServerPlayer player = controlledPlayer(context);
        if (player == null) return 0;
        action.accept(((ServerPlayerInterface) player).getActionPack());
        return 1;
    }

    private static Command<CommandSourceStack> manipulation(Consumer<EntityPlayerActionPack> action)
    {
        return c -> manipulate(c, action);
    }

    private static int shadow(CommandContext<CommandSourceStack> context)
    {
        ServerPlayer player = controlledPlayer(context);
        if (player == null) return 0;
        if (player instanceof CarpetPlayer)
        {
            fail(context.getSource(), "shadow_fake");
            return 0;
        }
        if (player.getServer().isSingleplayerOwner(player.getGameProfile())) {
            fail(context.getSource(), "shadow_owner");
            return 0;
        }

        CarpetPlayer.createShadow(player);
        return 1;
    }
    private static int fail(CommandSourceStack source, String key, Object... arguments)
    {
        source.sendFailure(CarpetLanguage.forSource(source).text("player." + key, arguments));
        return 0;
    }
}
