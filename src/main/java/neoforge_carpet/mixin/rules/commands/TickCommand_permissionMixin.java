package neoforge_carpet.mixin.rules.commands;

import java.util.function.Predicate;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.TickCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(TickCommand.class)
abstract class TickCommand_permissionMixin {
    @ModifyArg(method = "register", at = @At(value = "INVOKE",
            target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires"
                    + "(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"),
            index = 0)
    private static Predicate<CommandSourceStack> carpet$tickPermission(Predicate<CommandSourceStack> vanilla) {
        return source -> CarpetSettings.allows(source, CarpetSettings.commandTick);
    }
}
