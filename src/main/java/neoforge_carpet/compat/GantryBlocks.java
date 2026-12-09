package neoforge_carpet.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** Shared block-id test for gantry shafts and Create-style scaffolding. */
public final class GantryBlocks {
    private GantryBlocks() {
    }

    public static boolean isProtected(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id.getNamespace().equals("create")) {
            return id.getPath().equals("gantry_shaft") || id.getPath().contains("scaffolding");
        }
        return id.getNamespace().equals("createprism") && id.getPath().contains("scaffolding");
    }
}
