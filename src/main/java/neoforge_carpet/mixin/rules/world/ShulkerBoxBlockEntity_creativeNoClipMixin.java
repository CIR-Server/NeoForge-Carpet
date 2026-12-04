// Adapted from Fabric Carpet 1.4.147 and Carpet: NeoForged 1.0.8 (MIT).
package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.world.CreativeNoClip;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShulkerBoxBlockEntity.class)
public abstract class ShulkerBoxBlockEntity_creativeNoClipMixin {
    @WrapOperation(method = "moveCollidedEntities", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;"
    ))
    private PushReaction neoforgeCarpet$skipFlyingPlayer(Entity entity, Operation<PushReaction> original) {
        return CreativeNoClip.active(entity) ? PushReaction.IGNORE : original.call(entity);
    }
}
