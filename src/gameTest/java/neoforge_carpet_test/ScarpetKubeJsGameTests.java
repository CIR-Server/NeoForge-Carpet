package neoforge_carpet_test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.script.CarpetExpression;
import neoforge_carpet.script.ScarpetRuntime;
import neoforge_carpet.script.exception.CarpetExpressionException;
import neoforge_carpet.script.value.Value;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ScarpetKubeJsGameTests {
    private static final String BRIDGE_CALL =
            "kubejs_call('neoforge_carpet_test:round_trip', '007', [true, null, 3], {'key' -> '绊线'})";

    @GameTest(template = "hopper_counter", batch = "scarpet_kubejs")
    public static void loadsScarpetWithOrWithoutKubeJs(GameTestHelper test) throws IOException, CommandSyntaxException {
        var server = test.getLevel().getServer();
        CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
        var dispatcher = server.getCommands().getDispatcher();
        test.assertTrue(dispatcher.execute("script run 6 * 7", source) == 42, "Native Scarpet evaluation failed");

        if (!ModList.get().isLoaded("kubejs") || !ModList.get().isLoaded("rhino")) {
            assertRejected(test, source, BRIDGE_CALL, "kubejs_call");
            test.succeed();
            return;
        }

        Path scripts = FMLPaths.GAMEDIR.get().resolve("kubejs/server_scripts");
        Files.createDirectories(scripts);
        Path fixture = Files.createTempFile(scripts, "neoforge-carpet-test-", ".js");
        try {
            Files.writeString(fixture, """
                    ScarpetEvents.call('neoforge_carpet_test:round_trip', event => {
                      const args = event.args()
                      if (!Array.isArray(args) || args[0] !== '007' || args[1][0] !== true || args[1][1] !== null) {
                        throw new Error('Wrong argument types')
                      }
                      const scarpet = event.evaluate('[6 * 7, current_dimension()]')
                      event.exit({ total: scarpet[0] + args[1][2], dimension: scarpet[1], message: args[2].key })
                    })
                    ScarpetEvents.call('neoforge_carpet_test:removed', event => event.exit(1))
                    """);
            dispatcher.execute("kubejs reload server-scripts", source);
            var result = evaluate(source, BRIDGE_CALL).toJson().getAsJsonObject();
            test.assertTrue(result.get("total").getAsInt() == 45, "JavaScript did not return a numeric result");
            test.assertTrue(result.get("dimension").getAsString().equals(evaluate(source, "current_dimension()").getString()),
                    "JavaScript lost the original Scarpet command context");
            test.assertTrue(result.get("message").getAsString().equals("绊线"), "Map values or Unicode were lost in transit");
            assertRejected(test, source.withPermission(0), BRIDGE_CALL, "requires permission");
            test.assertTrue(evaluate(source, "kubejs_call('neoforge_carpet_test:removed')").getBoolean(),
                    "The callback to be replaced did not run");

            Files.writeString(fixture, """
                    ScarpetEvents.call('neoforge_carpet_test:round_trip', event => event.exit(73))
                    """);
            dispatcher.execute("kubejs reload server-scripts", source);
            test.assertTrue(dispatcher.execute("script run " + BRIDGE_CALL, source) == 73,
                    "Reload kept an old JavaScript result or failed to register the replacement");
            assertRejected(test, source, "kubejs_call('neoforge_carpet_test:removed')", "No KubeJS Scarpet function");
        } finally {
            Files.deleteIfExists(fixture);
            dispatcher.execute("kubejs reload server-scripts", source);
        }
        test.succeed();
    }

    private static Value evaluate(CommandSourceStack source, String expression) {
        var runtime = ScarpetRuntime.get(source.getServer());
        return new CarpetExpression(null, expression, source, BlockPos.ZERO)
                .scriptRunCommand(runtime.globalHost, BlockPos.containing(source.getPosition()));
    }

    private static void assertRejected(GameTestHelper test, CommandSourceStack source, String expression, String message) {
        try {
            evaluate(source, expression);
        } catch (CarpetExpressionException failure) {
            test.assertTrue(failure.getMessage().contains(message), "Unexpected Scarpet failure: " + failure.getMessage());
            return;
        }
        test.fail("Scarpet accepted an unavailable call: " + expression);
    }
}
