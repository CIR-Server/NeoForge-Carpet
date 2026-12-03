package neoforge_carpet.mixin.rules.lifetime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.server.commands.KillCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KillCommand.class)
abstract class KillCommandLifetimeMixin {
    @WrapOperation(method = "kill", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;kill()V"))
    private static void neoforgeCarpet$recordCleanup(Entity entity, Operation<Void> original) {
        if (entity instanceof ItemEntity) {
            LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.COMMAND_CLEANUP);
        }
        original.call(entity);
    }
}
