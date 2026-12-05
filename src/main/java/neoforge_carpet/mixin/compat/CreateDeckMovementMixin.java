package neoforge_carpet.mixin.compat;

import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.player.CreateDeckCollision;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class CreateDeckMovementMixin {
    @ModifyVariable(method = "collide", at = @At("HEAD"), argsOnly = true)
    private Vec3 neoforgeCarpet$clipAgainstCreateDeck(Vec3 movement) {
        if ((Object) this instanceof CarpetPlayer bot && movement.lengthSqr() > 1.0E-12
                && bot.server.isSameThread()) {
            Entity carriage = bot.createDeck();
            if (carriage != null) {
                return CreateDeckCollision.clip(bot, carriage, movement);
            }
        }
        return movement;
    }
}
