package neoforge_carpet.mixin.rules.commands;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.command.ServerOwnerCommands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.dedicated.DedicatedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DedicatedServer.class)
abstract class DedicatedServer_consoleOwnerMixin {
    @WrapOperation(method = "handleConsoleInputs", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/commands/Commands;performPrefixedCommand"
                    + "(Lnet/minecraft/commands/CommandSourceStack;Ljava/lang/String;)V"))
    private void carpet$markConsoleOwnerInput(Commands commands, CommandSourceStack source, String input,
                                             Operation<Void> original) {
        ServerOwnerCommands.runConsoleInput(source, input, () -> original.call(commands, source, input));
    }
}
