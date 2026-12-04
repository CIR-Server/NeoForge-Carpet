package neoforge_carpet.mixin.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider", remap = false)
public interface CreateContraptionCollisionAccess {
    @Invoker("collide")
    static Vec3 neoforgeCarpet$clipMovement(Vec3 motion, Entity entity) {
        throw new AssertionError();
    }
}
