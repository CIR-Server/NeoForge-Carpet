package neoforge_carpet.rules.compat;

import neoforge_carpet.compat.SableSubLevels;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.BedBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Blocks right-click interaction with beds that live inside a Sable/Create
 * Aeronautics physical structure, including the vanilla spawn-point path.
 */
public final class PhysicsStructureBedRules {
    private PhysicsStructureBedRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PhysicsStructureBedRules::onRightClickBlock);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!CarpetSettings.physicsStructureBedsDisabled.value()
                || event.getLevel().isClientSide
                || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof BedBlock)) {
            return;
        }
        try {
            if (SableSubLevels.contains(event.getLevel(), event.getPos())) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        } catch (RuntimeException ignored) {
            // A missing/broken Sable API must not break ordinary bed interaction.
        }
    }
}
