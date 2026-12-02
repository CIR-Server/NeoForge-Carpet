// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.commands;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.PerfCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the hardcoded level-4 check of {@code /perf} with {@code perfPermissionLevel}.
 *
 * <p>The target is the synthetic lambda of {@code PerfCommand.register}, so the injected
 * method name is bytecode-specific and must not be remapped (same as upstream).</p>
 */
@Mixin(PerfCommand.class)
public class PerfCommand_permissionMixin {
    @Inject(method = "lambda$register$0", at = @At("HEAD"), cancellable = true, remap = false)
    private static void canRun(CommandSourceStack source, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(source.hasPermission(CarpetSettings.perfPermissionLevel.value()));
    }
}
