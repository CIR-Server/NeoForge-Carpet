package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.commands.FillCommand;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** fillLimit: raises the vanilla commandModificationBlockLimit for /fill. */
@Mixin(FillCommand.class)
public abstract class FillCommand_fillLimitMixin {
    @Redirect(method = "fillBlocks", require = 0, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getInt(Lnet/minecraft/world/level/GameRules$Key;)I"
    ))
    private static int neoforgeCarpet$raiseFillLimit(GameRules rules, GameRules.Key<GameRules.IntegerValue> key) {
        return Math.max(rules.getInt(key), CarpetSettings.fillLimit.value());
    }
}
