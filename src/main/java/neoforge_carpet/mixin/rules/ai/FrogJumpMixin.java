package neoforge_carpet.mixin.rules.ai;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import neoforge_carpet.rules.ai.FrogJumpIndex;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.behavior.LongJumpToPreferredBlock;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos.PossibleJump;
import net.minecraft.world.entity.animal.frog.Frog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LongJumpToRandomPos.class)
abstract class FrogJumpMixin {
    @Shadow protected List<PossibleJump> jumpCandidates;
    @Unique private FrogJumpIndex carpet$jumpIndex;

    @Inject(method = "start(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Mob;J)V", at = @At("RETURN"))
    private void carpet$indexFrogCandidates(ServerLevel level, Mob mob, long time, CallbackInfo ci) {
        // Limit this to vanilla's 9 x 5 x 9 search volume, excluding the frog itself.
        carpet$jumpIndex = mob.getClass() == Frog.class && ((Object) this).getClass() == LongJumpToPreferredBlock.class
                && jumpCandidates.getClass() == ArrayList.class && jumpCandidates.size() == 404
                ? new FrogJumpIndex(jumpCandidates) : null;
    }

    @WrapMethod(method = "getJumpCandidate")
    private Optional<PossibleJump> carpet$drawFrogCandidate(ServerLevel level, Operation<Optional<PossibleJump>> original) {
        if (carpet$jumpIndex != null && carpet$jumpIndex.matches(jumpCandidates)) {
            return Optional.of(carpet$jumpIndex.draw(level.random));
        }
        carpet$jumpIndex = null;
        return original.call(level);
    }
}
