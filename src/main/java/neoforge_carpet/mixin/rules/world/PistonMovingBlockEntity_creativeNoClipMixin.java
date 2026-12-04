// Creative player behavior adapted from Carpet: NeoForged 1.0.8 (MIT).
package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.world.CreativeNoClip;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.material.PushReaction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonMovingBlockEntity_creativeNoClipMixin {
    @WrapOperation(method = {"moveCollidedEntities", "matchesStickyCritera"}, at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getPistonPushReaction()Lnet/minecraft/world/level/material/PushReaction;"
    ))
    private static PushReaction neoforgeCarpet$skipFlyingPlayer(Entity entity, Operation<PushReaction> original) {
        return CreativeNoClip.active(entity) ? PushReaction.IGNORE : original.call(entity);
    }
}
