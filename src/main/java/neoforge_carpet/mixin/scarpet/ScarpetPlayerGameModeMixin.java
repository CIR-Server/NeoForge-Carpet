package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.access.ServerPlayerInteractionManagerInterface;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerPlayerGameMode.class)
abstract class ScarpetPlayerGameModeMixin implements ServerPlayerInteractionManagerInterface {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;
    @Shadow private boolean isDestroyingBlock;
    @Shadow private BlockPos destroyPos;
    @Shadow private int lastSentState;

    @Override
    public BlockPos getCurrentBreakingBlock() {
        return isDestroyingBlock ? destroyPos : null;
    }

    @Override
    public int getCurrentBlockBreakingProgress() {
        return isDestroyingBlock ? lastSentState : -1;
    }

    @Override
    public void setBlockBreakingProgress(int progress) {
        lastSentState = Mth.clamp(progress, -1, 10);
        level.destroyBlockProgress(-player.getId(), destroyPos, lastSentState);
    }
}
