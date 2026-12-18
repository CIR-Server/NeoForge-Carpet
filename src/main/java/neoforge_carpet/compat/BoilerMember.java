package neoforge_carpet.compat;

import net.minecraft.world.level.block.entity.BlockEntityTicker;

/** Implemented only by Create tanks. The vanilla ticker must also load without Create. */
public interface BoilerMember {
    boolean carpet$canSleep(BlockEntityTicker<?> ticker);
}
