package neoforge_carpet_test;

import java.util.Map;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class TickCommandGameTests {
    @GameTest(template = "hopper_counter")
    public static void commandTickSetsNativeTickRootPermission(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var root = server.getCommands().getDispatcher().getRoot().getChild("tick");
        test.assertTrue(root != null && root.getChild("query") != null, "Native /tick query was not registered");
        var rule = CarpetSettings.commandTick;
        test.assertTrue(rule.defaultValue.equals("2"), "Default /tick permission must be 2");
        String previous = rule.value();
        try {
            for (var entry : Map.of("true", 0, "ops", 2, "1", 1, "2", 2, "3", 3, "4", 4).entrySet()) {
                rule.apply(rule.parse(entry.getKey()));
                for (int level = 0; level <= 4; level++) {
                    var source = server.createCommandSourceStack().withPermission(level);
                    test.assertTrue(root.canUse(source) == (level >= entry.getValue()),
                            "Wrong /tick permission for " + entry.getKey() + " at level " + level);
                }
            }
        } finally {
            rule.apply(previous);
        }
        test.succeed();
    }
}
