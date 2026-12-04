package neoforge_carpet.mixin.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.mutable.MutableInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Map;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.AbstractContraptionEntity", remap = false)
public interface CreateContraptionMotionAccess {
    @Accessor("collidingEntities")
    Map<Entity, MutableInt> neoforgeCarpet$deckContacts();

    @Invoker("registerColliding")
    void neoforgeCarpet$registerColliding(Entity entity);

    @Invoker("canCollideWith")
    boolean neoforgeCarpet$canCollideWith(Entity entity);

    @Invoker("toLocalVector")
    Vec3 neoforgeCarpet$toLocal(Vec3 position, float partialTick);

    @Invoker("toGlobalVector")
    Vec3 neoforgeCarpet$toGlobal(Vec3 position, float partialTick);
}
