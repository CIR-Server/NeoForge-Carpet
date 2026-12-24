package neoforge_carpet.mixin.rules;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractArrow.class)
public interface ProjectileArrowAccess {
    @Accessor("inGround")
    boolean carpet$embedded();
}
