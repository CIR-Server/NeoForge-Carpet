package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseSpawner.class)
abstract class FastSpawnerMixin {
    @Shadow private int spawnDelay;

    // This write occurs only on the active, positive-delay branch. Never run the
    // spawn loop twice, change saved min/max delays or consume the -1 reset value.
    @Inject(method = "serverTick", require = 1, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/BaseSpawner;spawnDelay:I", opcode = Opcodes.PUTFIELD,
            shift = At.Shift.AFTER))
    private void neoforgeCarpet$cooldown(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (spawnDelay <= 0) return;
        int extra = switch (CarpetSettings.fastSpawner.value()) {
            case "2x" -> 1;
            case "4x" -> 3;
            default -> 0;
        };
        if (extra == 0) return;
        var owner = ((BaseSpawner) (Object) this).getOwner();
        if (owner != null && owner.left().orElse(null) instanceof SpawnerBlockEntity block
                && block.getBlockState().is(Blocks.SPAWNER)) {
            spawnDelay = Math.max(0, spawnDelay - extra);
        }
    }
}
