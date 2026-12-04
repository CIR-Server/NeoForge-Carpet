// Adapted from Fabric Carpet 1.4.147 and Carpet: NeoForged 1.0.8 (MIT).
package neoforge_carpet.mixin.rules.world;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.rules.world.CreativeNoClip;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StandingAndWallBlockItem.class)
public abstract class StandingAndWallBlockItem_creativeNoClipMixin {
    @WrapOperation(method = "getPlacementState", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelReader;isUnobstructed(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Z"
    ))
    private boolean neoforgeCarpet$ignorePlacingPlayer(LevelReader level, BlockState state, BlockPos pos,
                                                       CollisionContext context, Operation<Boolean> original,
                                                       @Local(argsOnly = true) BlockPlaceContext placement) {
        Player player = placement.getPlayer();
        return CreativeNoClip.active(player)
                ? CreativeNoClip.unobstructedExceptPlayer(level, state, pos, context, player)
                : original.call(level, state, pos, context);
    }
}
