package neoforge_carpet.metrics.lifetime;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public record StructureLocation(UUID id, Component name, BlockPos position, boolean loaded) {
}
