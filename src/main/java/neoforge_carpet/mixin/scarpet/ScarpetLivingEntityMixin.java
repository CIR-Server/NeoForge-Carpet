package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.access.LivingEntityInterface;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LivingEntity.class)
abstract class ScarpetLivingEntityMixin implements LivingEntityInterface {
    @Shadow protected boolean jumping;
    @Shadow protected abstract void jumpFromGround();

    @Override
    public boolean isJumpingCM() {
        return jumping;
    }

    @Override
    public void doJumpCM() {
        jumpFromGround();
    }
}
