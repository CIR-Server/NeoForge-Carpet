package neoforge_carpet.mixin.compat;

import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.CommandEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Only gates WorldEdit commands. NeoForgeWorldEdit's CommandEvent listener is
 * called for every command, so checking the event alone would also swallow
 * /gamemode and other vanilla commands.
 */
@Pseudo
@Mixin(targets = "com.sk89q.worldedit.neoforge.NeoForgeWorldEdit", remap = false)
public abstract class WorldEditRulesMixin {
    private static final Object WORLDEDIT_FAKE_COMMAND = carpet$findFakeCommand();

    @Inject(method = "onCommandEvent", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void carpet$blockSurvivalCommand(CommandEvent event, CallbackInfo ci) {
        if (!(event.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer player)
                || player.isCreative() || CarpetSettings.allowWorldEditInSurvival.value()
                || !carpet$isWorldEditCommand(event)) {
            return;
        }
        event.setCanceled(true);
        player.sendSystemMessage(CarpetLanguage.forPlayer(player).text("rules.worldedit_survival_blocked"));
        ci.cancel();
    }

    private static boolean carpet$isWorldEditCommand(CommandEvent event) {
        if (WORLDEDIT_FAKE_COMMAND != null) {
            return event.getParseResults().getContext().getCommand() == WORLDEDIT_FAKE_COMMAND;
        }
        return event.getParseResults().getReader().getString().startsWith("//");
    }

    private static Object carpet$findFakeCommand() {
        try {
            Class<?> wrapper = Class.forName("com.sk89q.worldedit.neoforge.CommandWrapper");
            return wrapper.getField("FAKE_COMMAND").get(null);
        } catch (ReflectiveOperationException | LinkageError ex) {
            return null;
        }
    }
}
