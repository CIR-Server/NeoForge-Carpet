package neoforge_carpet.mixin.compat;

import neoforge_carpet.player.CarpetPlayer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.sublevel.entity_collision.SubLevelEntityCollision", remap = false)
abstract class SableCollisionMixin {
    @Redirect(method = "collide", at = @At(value = "CONSTANT",
            args = "classValue=net.minecraft.server.level.ServerPlayer"), require = 1)
    private static boolean neoforgeCarpet$useServerPhysics(Object entity, Class<?> type) {
        return entity instanceof ServerPlayer && !(entity instanceof CarpetPlayer);
    }
}
