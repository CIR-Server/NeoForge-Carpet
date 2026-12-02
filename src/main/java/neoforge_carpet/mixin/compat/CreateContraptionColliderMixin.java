package neoforge_carpet.mixin.compat;

import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
abstract class CreateContraptionColliderMixin {
    @Redirect(method = "getPlayerType", at = @At(value = "CONSTANT",
            args = "classValue=net.minecraft.world.entity.player.Player"), require = 1)
    private static boolean neoforgeCarpet$solveServerCollision(Object entity, Class<?> type) {
        return entity instanceof Player && !(entity instanceof CarpetPlayer);
    }
}
