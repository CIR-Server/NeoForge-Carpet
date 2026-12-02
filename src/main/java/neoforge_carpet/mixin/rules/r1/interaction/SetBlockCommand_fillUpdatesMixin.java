// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import neoforge_carpet.settings.CarpetSettings;

import net.minecraft.core.BlockPos;
import net.minecraft.server.commands.SetBlockCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** fillUpdates: {@code /setblock} only sends neighbour updates when the rule is on. */
@Mixin(SetBlockCommand.class)
public class SetBlockCommand_fillUpdatesMixin {

    @Redirect(method = "setBlock", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;blockUpdated(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;)V"
    ))
    private static void conditionalUpdating(ServerLevel serverLevel, BlockPos pos, Block block) {
        if (CarpetSettings.fillUpdates.value()) {
            serverLevel.blockUpdated(pos, block);
        }
    }
}
