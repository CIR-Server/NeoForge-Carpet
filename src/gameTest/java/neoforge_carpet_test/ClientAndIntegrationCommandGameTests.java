package neoforge_carpet_test;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.tree.CommandNode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.commands.CommandSourceStack;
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
    @GameTest(template = "hopper_counter")
    public static void publicCheckAndOptionalCommandPermissions(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var dispatcher = server.getCommands().getDispatcher();
        var source = server.createCommandSourceStack();
        var versionCheck = dispatcher.findNode(List.of("carpet", "check"));
        test.assertTrue(versionCheck != null && versionCheck.getCommand() != null
                && versionCheck.canUse(source.withPermission(0)), "/carpet check must be public");

        ModList mods = ModList.get();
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
        var join = dispatcher.findNode(List.of("player", "player", "joinFTBTeam"));
        if (mods.isLoaded("ftbteams")) {
            verifyPermissions(test, source, CarpetSettings.fakePlayerJoinTeams, join);
        } else {
            test.assertTrue(join == null, "/player joinFTBTeam was registered without FTB Teams");
        }
        test.succeed();
    }

    @SafeVarargs
    private static void verifyPermissions(GameTestHelper test, CommandSourceStack source, Setting<String> rule,
                                          CommandNode<CommandSourceStack>... nodes) {
        test.assertTrue(rule.defaultValue.equals("op"), rule.name + " must default to op");
        String previous = rule.value();
        try {
            for (var entry : Map.of("true", 0, "op", 2, "1", 1, "2", 2, "3", 3, "4", 4).entrySet()) {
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
        try {
            var owner = CarpetPlayer.spawn(level, ownerProfile, position, 0, 0, GameType.SURVIVAL, false);
            var member = CarpetPlayer.spawn(level, memberProfile, position, 0, 0, GameType.SURVIVAL, false);
            party = manager.getClass().getMethod("createParty", ServerPlayer.class, String.class)
                    .invoke(manager, owner, "Carpet Test Party");
            String id = (String) team.getMethod("getShortName").invoke(party);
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
                players.disconnectAllPlayersWithProfile(memberProfile);
                players.disconnectAllPlayersWithProfile(ownerProfile);
            }
        }
        test.succeed();
    }
}
