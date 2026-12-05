package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.function.Predicate;
import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.cirserver.createciraddition.home.HomeEvents", remap = false)
abstract class CirCommandPermissionMixin {
    @WrapOperation(method = "onRegisterCommands", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires"
                    + "(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"))
    private static ArgumentBuilder<CommandSourceStack, ?> neoforgeCarpet$applyCirPermission(
            LiteralArgumentBuilder<CommandSourceStack> command, Predicate<CommandSourceStack> requirement,
            Operation<ArgumentBuilder<CommandSourceStack, ?>> original) {
        Setting<String> rule = switch (command.getLiteral()) {
            case "cleanup" -> CarpetSettings.cirCleanup;
            case "forceCleanup" -> CarpetSettings.cirForceCleanup;
            case "setHome" -> CarpetSettings.cirSetHome;
            case "ae2Generator" -> CarpetSettings.ae2Generators;
            case "redstoneLinkOptimization" -> CarpetSettings.cirRedstoneLinkOptimization;
            case "quantum" -> CarpetSettings.cirQuantumScan;
            default -> null;
        };
        Predicate<CommandSourceStack> effective = rule == null ? requirement : source -> CarpetSettings.allows(source, rule);
        return original.call(command, effective);
    }
}
