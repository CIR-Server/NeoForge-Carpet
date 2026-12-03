package neoforge_carpet.mixin.rules.lifetime;

import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.function.Function;
import java.util.function.Predicate;

@Mixin(EntitySelector.class)
public interface LifetimeEntitySelectorAccess {
    @Accessor("position")
    Function<Vec3, Vec3> neoforgeCarpet$selectorPosition();

    @Accessor("type")
    EntityTypeTest<Entity, ?> neoforgeCarpet$selectorType();

    @Invoker("getAbsoluteAabb")
    AABB neoforgeCarpet$absoluteBounds(Vec3 origin);

    @Invoker("getPredicate")
    Predicate<Entity> neoforgeCarpet$selectorPredicate(Vec3 origin, AABB bounds, FeatureFlagSet features);
}
