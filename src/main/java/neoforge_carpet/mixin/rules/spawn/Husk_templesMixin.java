// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.rules.medium.MediumRulesSpawn;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * huskSpawningInTemples: husks require sky access to spawn, which blocks every desert pyramid
 * interior. Treat a position inside a desert pyramid as if it could see the sky.
 */
@Mixin(Husk.class)
public class Husk_templesMixin {
    @Redirect(method = "checkHuskSpawnRules",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/ServerLevelAccessor;canSeeSky(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean carpet$isSkylightOrTempleVisible(ServerLevelAccessor level, BlockPos pos) {
        if (level.canSeeSky(pos)) {
            return true;
        }
        // NaturalSpawner always hands us a ServerLevel; the instanceof keeps a stray accessor from
        // throwing a ClassCastException out of the spawn path.
        return CarpetSettings.huskSpawningInTemples.value()
                && level instanceof ServerLevel serverLevel
                && MediumRulesSpawn.isInStructure(serverLevel, BuiltinStructures.DESERT_PYRAMID, pos);
    }
}
