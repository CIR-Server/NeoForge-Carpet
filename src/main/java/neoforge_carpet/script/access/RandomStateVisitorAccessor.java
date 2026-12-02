package neoforge_carpet.script.access;

import net.minecraft.world.level.levelgen.DensityFunction;

public interface RandomStateVisitorAccessor {
    DensityFunction.Visitor getVisitor();
}
