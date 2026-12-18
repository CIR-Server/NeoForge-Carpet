package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the server command tree in sync with Spark's own subcommand checks. */
@Pseudo
@Mixin(targets = "me.lucko.spark.neoforge.plugin.NeoForgeSparkPlugin", remap = false)
abstract class SparkCommandMixin {
    @ModifyExpressionValue(method = "registerCommands", require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;literal(Ljava/lang/String;)Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;"))
    private static LiteralArgumentBuilder<CommandSourceStack> neoforgeCarpet$sparkRoot(
            LiteralArgumentBuilder<CommandSourceStack> root) {
        if ("spark".equals(root.getLiteral())) {
            root.requires(source -> CarpetSettings.allows(source, CarpetSettings.commandSpark));
        }
        return root;
    }
}
