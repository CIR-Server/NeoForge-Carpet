package neoforge_carpet.mixin.rules.spawn;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import neoforge_carpet.rules.ai.AnchorChunk;
import neoforge_carpet.rules.commands.FastTravelSpawning;
import neoforge_carpet.rules.commands.PerimeterSpawning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunk.class)
abstract class PerimeterChunkMixin implements PerimeterSpawning.Access, FastTravelSpawning.Terrain, AnchorChunk.Holder {
    @Unique private AnchorChunk carpet$anchorChunk;

    @Override public AnchorChunk carpet$anchorChunk() {
        if (carpet$anchorChunk == null) carpet$anchorChunk = new AnchorChunk();
        return carpet$anchorChunk;
    }

    @Unique private int carpet$terrain;

    @Override public int carpet$terrain() { return carpet$terrain; }
    @Override public void carpet$terrain(int value) { carpet$terrain = value; }

    @Unique private PerimeterSpawning carpet$perimeterState;

    @Override
    public PerimeterSpawning carpet$perimeter(boolean create) {
        if (create && carpet$perimeterState == null) carpet$perimeterState = new PerimeterSpawning();
        return carpet$perimeterState;
    }

    @ModifyReturnValue(method = "setBlockState", at = @At("RETURN"))
    private BlockState carpet$invalidatePerimeter(BlockState previous, BlockPos pos, BlockState next, boolean moving) {
        if (previous != null && pos.getY() > 120 && previous.isAir() != next.isAir()) carpet$terrain = 0;
        if (previous != null && carpet$perimeterState != null) {
            carpet$perimeterState.blockChanged((LevelChunk) (Object) this, pos, previous, next);
        }
        return previous;
    }
}
