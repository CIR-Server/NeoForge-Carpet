package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Predicate;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.diagnostics.DiagnosticsCommands", remap = false)
abstract class CirProfilePermissionMixin {
    @WrapOperation(method = "register(Lnet/neoforged/neoforge/event/RegisterCommandsEvent;)V", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires"
                    + "(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
    private static ArgumentBuilder<CommandSourceStack, ?> neoforgeCarpet$profilePermission(
            LiteralArgumentBuilder<CommandSourceStack> command, Predicate<CommandSourceStack> originalRequirement,
            Operation<ArgumentBuilder<CommandSourceStack, ?>> original) {
        Predicate<CommandSourceStack> requirement = command.getLiteral().equals("create")
                ? source -> CarpetSettings.allows(source, CarpetSettings.commandProfile)
                : originalRequirement;
        return original.call(command, requirement);
    }
}
