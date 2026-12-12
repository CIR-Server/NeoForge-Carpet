package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.jesz.createdieselgenerators.commands.CDGCommands", remap = false)
abstract class CdgOilLocatePermissionMixin {
    @ModifyExpressionValue(method = "<init>(Lcom/mojang/brigadier/CommandDispatcher;)V", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/Commands;literal"
                    + "(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"))
    private LiteralArgumentBuilder<CommandSourceStack> neoforgeCarpet$oilQueryNode(
            LiteralArgumentBuilder<CommandSourceStack> command) {
        if (command.getLiteral().equals("get") || command.getLiteral().equals("locate")) {
            command.requires(source -> CarpetSettings.allows(source, CarpetSettings.cdgOilLocate));
        }
        return command;
    }

    @WrapOperation(method = {"getOilChunk(Lnet/minecraft/commands/CommandSourceStack;)I",
            "locateOilChunk(Lnet/minecraft/commands/CommandSourceStack;)I"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/CommandSourceStack;hasPermission(I)Z"))
    private boolean neoforgeCarpet$oilQueryPermission(CommandSourceStack source, int level,
                                                    Operation<Boolean> original) {
        return CarpetSettings.allows(source, CarpetSettings.cdgOilLocate);
    }
}
