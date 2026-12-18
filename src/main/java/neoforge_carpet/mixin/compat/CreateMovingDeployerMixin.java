package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import neoforge_carpet.compat.MovingDeployer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour", remap = false)
abstract class CreateMovingDeployerMixin {
    @ModifyExpressionValue(method = "getPlayer", require = 0, at = @At(value = "NEW",
            target = "com/simibubi/create/content/kinetics/deployer/DeployerFakePlayer"))
    private DeployerFakePlayer carpet$markActor(DeployerFakePlayer player) {
        if (player instanceof MovingDeployer actor) actor.carpet$markMoving();
        return player;
    }
}
