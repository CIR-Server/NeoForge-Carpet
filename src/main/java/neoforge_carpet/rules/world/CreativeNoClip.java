package neoforge_carpet.rules.world;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CreativeNoClip {
    private CreativeNoClip() {
    }

    public static boolean enabled(Player player) {
        return player.level().isClientSide()
                ? ClientRuleCache.bool(CarpetSettings.creativeNoClip.name, false)
                : CarpetSettings.creativeNoClip.value();
    }

    public static boolean active(Entity entity) {
        return entity instanceof Player player && player.isCreative() && player.getAbilities().flying && enabled(player);
    }

    public static boolean unobstructedExceptPlayer(LevelReader level, BlockState state, BlockPos pos,
                                                    CollisionContext context, Player player) {
        VoxelShape shape = state.getCollisionShape(level, pos, context);
        return shape.isEmpty() || level.isUnobstructed(player, shape.move(pos.getX(), pos.getY(), pos.getZ()));
    }
}
