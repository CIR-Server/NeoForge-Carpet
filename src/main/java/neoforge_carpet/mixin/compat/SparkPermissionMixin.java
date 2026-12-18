package neoforge_carpet.mixin.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Spark checks subcommands and completions through its own server permission bridge. */
@Pseudo
@Mixin(targets = "me.lucko.spark.neoforge.plugin.NeoForgeServerSparkPlugin", remap = false)
abstract class SparkPermissionMixin {
    @Inject(method = "hasPermission(Lnet/minecraft/commands/CommandSourceStack;Ljava/lang/String;)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void neoforgeCarpet$spark(CommandSourceStack source, String node, CallbackInfoReturnable<Boolean> cir) {
        if (source.getPlayer() != null && (node.equals("spark") || node.startsWith("spark."))) {
            cir.setReturnValue(CarpetSettings.allows(source, CarpetSettings.commandSpark));
        }
    }
}
