package neoforge_carpet.mixin.rules;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootParams;
import net.neoforged.fml.util.thread.EffectiveSide;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Makes the Apotheosis boss spawner behave like obsidian when the rule is on,
 * and suppresses its drops. Uses the runtime block-state methods so Create's
 * contraption drills see the same hardness as players.
 */
@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase")
abstract class BossSpawnerHardnessMixin {
    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$obsidianHardness(BlockGetter level, BlockPos pos,
                                                 CallbackInfoReturnable<Float> cir) {
        if (neoforgeCarpet$enabled() && neoforgeCarpet$isBossSpawner()) {
            cir.setReturnValue(50.0F);
        }
    }

    @Inject(method = "getDrops", at = @At("HEAD"), cancellable = true)
    private void neoforgeCarpet$noDrops(LootParams.Builder params,
                                        CallbackInfoReturnable<List<ItemStack>> cir) {
        if (neoforgeCarpet$enabled() && neoforgeCarpet$isBossSpawner()) {
            cir.setReturnValue(List.of());
        }
    }

    private static boolean neoforgeCarpet$enabled() {
        if (EffectiveSide.get().isClient()) {
            return ClientRuleCache.bool("apotheosisBossSpawnerBreakable", false);
        }
        return CarpetSettings.apotheosisBossSpawnerBreakable.value();
    }

    private boolean neoforgeCarpet$isBossSpawner() {
        BlockBehaviour.BlockStateBase state = (BlockBehaviour.BlockStateBase) (Object) this;
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("apotheosis:boss_spawner");
    }
}
