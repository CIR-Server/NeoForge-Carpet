package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class ClientAndIntegrationCommandGameTests {
    @GameTest(template = "hopper_counter", batch = "profile_permissions")
    public static void profilePermissionLevels(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var dispatcher = server.getCommands().getDispatcher();
        var source = server.createCommandSourceStack();
        var rule = CarpetSettings.commandProfile;
        test.assertTrue(rule.defaultValue.equals("1")
                        && rule.options.equals(List.of("true", "ops", "1", "2", "3", "4"))
                        && !rule.accepts("false") && !rule.accepts("0"),
                "Unexpected commandProfile default or options");
        var root = dispatcher.findNode(List.of("profile"));
        verifyPermissions(test, source, rule, root);
        boolean cir = ModList.get().isLoaded("create_cir_addition");
        if (cir) verifyPermissions(test, source, rule, dispatcher.findNode(List.of("profile", "create")));
        var previous = rule.value();
        try {
            for (String mode : rule.options) {
                rule.applyForSession(rule.parse(mode));
                int min = switch (mode) {
                    case "true" -> 0;
                    case "ops" -> 2;
                    default -> Integer.parseInt(mode);
                };
                for (int level = 0; level <= 4; level++) {
                    for (String path : List.of("profile", "profile health", "profile entities 20", "profile blockEntities 20",
                            "profile create 200", "profile create chunkloads minecraft:overworld")) {
                        if (!cir && path.startsWith("profile create")) continue;
                        var parsed = dispatcher.parse(path, source.withPermission(level));
                        boolean allowed = !parsed.getReader().canRead() && parsed.getContext().getCommand() != null;
                        test.assertTrue(allowed == (level >= min), path + " at level " + level + " with " + mode);
                    }
                }
            }
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "spark_permissions")
    public static void sparkPermissions(GameTestHelper test) throws ReflectiveOperationException {
        if (ModList.get().isLoaded("spark")) {
            var server = test.getLevel().getServer();
            var root = server.getCommands().getDispatcher().getRoot().getChild("spark");
            var command = root.getCommand();
            var check = command.getClass().getMethod("hasPermission", CommandSourceStack.class, String.class);
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(test.getLevel());
            var source = server.createCommandSourceStack().withEntity(player);
            var rule = CarpetSettings.commandSpark;
            var previous = rule.value();
            try {
                for (String selection : rule.options) {
                    rule.applyForSession(selection);
                    int minimum = switch (selection) {
                        case "true" -> 0;
                        case "ops" -> 2;
                        default -> Integer.parseInt(selection);
                    };
                    for (int level = 0; level <= 4; level++) {
                        test.assertTrue(root.canUse(source.withPermission(level)) == (level >= minimum),
                                "Spark command visibility mismatch for " + selection);
                        for (String node : List.of("spark", "spark.profiler", "spark.tps")) {
                            boolean allowed = (boolean) check.invoke(command, source.withPermission(level), node);
                            test.assertTrue(allowed == (level >= minimum), node + " permission mismatch for " + selection);
                        }
                    }
                    test.assertTrue((boolean) check.invoke(command, server.createCommandSourceStack(), "spark"),
                            "Server console must retain Spark access");
                }
            } finally {
                rule.applyForSession(previous);
            }
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void publicCheckAndOptionalCommandPermissions(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var dispatcher = server.getCommands().getDispatcher();
        var source = server.createCommandSourceStack();
        var versionCheck = dispatcher.findNode(List.of("carpet", "check"));
        test.assertTrue(versionCheck != null && versionCheck.getCommand() != null
                && versionCheck.canUse(source.withPermission(0)), "/carpet check must be public");

        ModList mods = ModList.get();
        test.assertTrue((dispatcher.findNode(List.of("carpet", "commandSpark")) != null) == mods.isLoaded("spark"),
                "commandSpark availability must match Spark");
        test.assertTrue(CarpetSettings.commandSpark.defaultValue.equals("ops")
                        && CarpetSettings.commandSpark.options.equals(List.of("true", "ops", "1", "2", "3", "4")),
                "Unexpected Spark permission options");
        if (mods.isLoaded("createoreexcavation")) {
            verifyPermissions(test, source, CarpetSettings.coeLocate, dispatcher.findNode(List.of("coe", "locate")));
            for (String write : List.of("setvein", "removevein")) {
                var nativeCommand = dispatcher.findNode(List.of("coe", write));
                test.assertTrue(nativeCommand != null && !nativeCommand.canUse(source.withPermission(0))
                        && nativeCommand.canUse(source.withPermission(2)), "COE write permission changed for " + write);
            }
        }
        if (mods.isLoaded("createdieselgenerators")) {
            verifyPermissions(test, source, CarpetSettings.cdgOilLocate,
                    dispatcher.findNode(List.of("cdg", "oil", "get")),
                    dispatcher.findNode(List.of("cdg", "oil", "locate")));
        }
        boolean hasInfernal = mods.isLoaded("infernalmobs");
        for (String path : List.of("infernalmobs", "infernalMobs")) {
            for (String leaf : List.of("bossBar", "maxHealthBreakLimit")) {
                test.assertTrue((dispatcher.findNode(List.of("carpet", path, leaf)) != null) == hasInfernal,
                        "Incorrect availability for " + path + " " + leaf);
            }
        }
        test.assertTrue((dispatcher.findNode(List.of("carpet", "maxHealthBreakLimit")) != null) != hasInfernal,
                "Standalone max health should remain available when Infernal Mobs is absent");
        var join = dispatcher.findNode(List.of("player", "player", "joinFTBTeam"));
        if (mods.isLoaded("ftbteams")) {
            verifyPermissions(test, source, CarpetSettings.fakePlayerJoinTeams, join);
        } else {
            test.assertTrue(join == null && dispatcher.findNode(List.of("ftbteams", "joinDefaultTeam")) == null,
                    "FTB commands were registered without FTB Teams");
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter")
    public static void legacyPermissionAndChineseRuleLayout(GameTestHelper test) {
        for (var rule : List.of(CarpetSettings.fakePlayerJoinTeams, CarpetSettings.coeLocate, CarpetSettings.cdgOilLocate)) {
            test.assertTrue(rule.defaultValue.equals("ops") && rule.parse("op").equals("ops")
                    && rule.acceptsForConfig("OP") && rule.suggestions().contains("ops")
                    && !rule.suggestions().contains("op"), rule.name + " must normalize legacy op");
        }
        for (String locale : List.of("zh_cn", "zh_tw")) {
            var lang = CarpetLanguage.byCode(locale);
            String help = lang.string("rules.apoth_invader_spawn_in_modded_dimensions");
            String text = lang.text("rules.changed", "apotheosis invaderSpawnInModdedDimensions",
                    "true", "default", help).append(lang.text("rules.quick_set")).getString();
            test.assertTrue(text.contains("\n" + help) && text.contains("\nneoforge_carpet-dimensions.toml\n"),
                    locale + " should put the filename on its own line before the quick actions");
        }
        test.succeed();
    }

    private static final class Feedback implements CommandSource {
        private Component last;

        @Override public void sendSystemMessage(Component message) { last = message; }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }

    @SafeVarargs
    private static void verifyPermissions(GameTestHelper test, CommandSourceStack source, Setting<String> rule,
                                          CommandNode<CommandSourceStack>... nodes) {
        String previous = rule.value();
        try {
            for (var entry : Map.of("true", 0, "ops", 2, "1", 1, "2", 2, "3", 3, "4", 4).entrySet()) {
                rule.applyForSession(rule.parse(entry.getKey()));
                for (var node : nodes) {
                    test.assertTrue(node != null, "Missing native command for " + rule.name);
                    for (int level = 0; level <= 4; level++) {
                        test.assertTrue(node.canUse(source.withPermission(level)) == (level >= entry.getValue()),
                                "Incorrect " + rule.name + " access for " + entry.getKey() + " at level " + level);
                    }
                }
            }
        } finally {
            rule.applyForSession(previous);
        }
    }

    @GameTest(template = "hopper_counter")
    public static void fakePlayerJoinsNativeFtbParty(GameTestHelper test) throws Exception {
        if (!ModList.get().isLoaded("ftbteams")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack().withLevel(level).withPermission(4);
        var players = server.getPlayerList();
        var position = Vec3.atBottomCenterOf(test.absolutePos(new BlockPos(2, 2, 2)));
        var ownerProfile = new GameProfile(UUID.randomUUID(), "CarpetFtbOwner");
        var memberProfile = new GameProfile(UUID.randomUUID(), "CarpetFtbMember");

        Object manager = Class.forName("dev.ftb.mods.ftbteams.data.TeamManagerImpl").getField("INSTANCE").get(null);
        Class<?> team = Class.forName("dev.ftb.mods.ftbteams.api.Team");
        Object party = null;
        var defaultTeam = CarpetSettings.ftbDefaultTeam;
        String oldDefault = defaultTeam.startupValue();
        String oldCurrent = defaultTeam.value();
        var joinerProfile = new GameProfile(UUID.randomUUID(), "CarpetSelfJoin");
        try {
            var owner = CarpetPlayer.spawn(level, ownerProfile, position, 0, 0, GameType.SURVIVAL, false);
            var member = CarpetPlayer.spawn(level, memberProfile, position, 0, 0, GameType.SURVIVAL, false);
            party = manager.getClass().getMethod("createParty", ServerPlayer.class, String.class)
                    .invoke(manager, owner, "Carpet Test Party");
            String id = (String) team.getMethod("getShortName").invoke(party);
            var joiner = CarpetPlayer.spawn(level, joinerProfile, position, 0, 0, GameType.SURVIVAL, false);
            CarpetLanguage.setPreference(joiner, CarpetLanguage.byCode("zh_cn"));
            var feedback = new Feedback();
            var self = joiner.createCommandSourceStack().withPermission(0).withSource(feedback);
            var commands = server.getCommands().getDispatcher();
            test.assertTrue(commands.findNode(List.of("ftbteams", "force-add")) != null,
                    "Native FTB root was replaced");
            test.assertTrue(commands.execute("carpet ftbteams removeDefaultTeam", source) > 0
                    && commands.execute("ftbteams joinDefaultTeam", self) == 0, "Unset party accepted a player");
            test.assertTrue(feedback.last != null && feedback.last.getString().equals("[Carpet]未指定默认团队！"),
                    "Incorrect unset party feedback");
            commands.execute("carpet ftbteams setDefaultTeam Carpet Test Party", source);
            test.assertTrue(id.equals(defaultTeam.value()), "Unique party name did not resolve to a short ID");
            commands.execute("carpet setDefault ftbteams setDefaultTeam " + id.replace('#', '@'), source);
            test.assertTrue(id.equals(defaultTeam.startupValue()), "Short ID alias did not persist");
            test.assertTrue(commands.execute("carpet ftbteams setDefaultTeam Unknown@12345", source) == 0
                    && id.equals(defaultTeam.value()), "Invalid party replaced the last valid one");
            feedback.last = null;
            test.assertTrue(commands.execute("ftbteams joinDefaultTeam", self) > 0
                    && ((java.util.Set<?>) team.getMethod("getMembers").invoke(party)).contains(joiner.getUUID()),
                    "Self-join did not add a level-zero player");
            test.assertTrue(feedback.last == null, "A successful join should be silent");
            test.assertTrue(commands.execute("ftbteams joinDefaultTeam", self) == 0, "Repeated join was not refused");
            test.assertTrue(feedback.last != null && feedback.last.getString().equals("[Carpet]您已经加入了这个团队！")
                            && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(feedback.last.getStyle().getColor()),
                    "Repeated join must return the localized error in red");
            commands.execute("carpet ftbteams removeDefaultTeam", source);
            test.assertTrue(defaultTeam.value().equals(CarpetSettings.NO_DEFAULT_TEAM)
                    && defaultTeam.startupValue().equals(CarpetSettings.NO_DEFAULT_TEAM)
                    && ((java.util.Set<?>) team.getMethod("getMembers").invoke(party)).contains(joiner.getUUID()),
                    "Removing the default must not change membership");
            String command = "player " + member.getScoreboardName() + " joinFTBTeam " + id;
            server.getCommands().performPrefixedCommand(source, command);
            test.assertTrue(((java.util.Set<?>) team.getMethod("getMembers").invoke(party)).contains(member.getUUID()),
                    "The native FTB party does not contain the fake player after the command");
            server.getCommands().performPrefixedCommand(source, "player " + member.getScoreboardName()
                    + " joinFTBTeam Carpet Test Party");
            test.assertTrue(((java.util.Set<?>) team.getMethod("getMembers").invoke(party)).contains(member.getUUID()),
                    "Repeating the join by team name changed the membership");
        } finally {
            try {
                if (party != null) {
                    party.getClass().getMethod("forceDisband", CommandSourceStack.class).invoke(party, source);
                }
            } finally {
                defaultTeam.apply(oldDefault);
                defaultTeam.applyForSession(oldCurrent);
                players.disconnectAllPlayersWithProfile(joinerProfile);
                players.disconnectAllPlayersWithProfile(memberProfile);
                players.disconnectAllPlayersWithProfile(ownerProfile);
            }
        }
        test.succeed();
    }
}
