package neoforge_carpet.mixin.compat;

import neoforge_carpet.compat.MovingDeployer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer", remap = false)
abstract class CreateDeployerPlayerMixin implements MovingDeployer {
    @Unique private boolean carpet$moving;
    @Override public void carpet$markMoving() { carpet$moving = true; }
    @Override public boolean carpet$isMoving() { return carpet$moving; }
}
