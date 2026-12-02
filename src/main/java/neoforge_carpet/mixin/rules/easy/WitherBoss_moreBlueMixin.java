// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(WitherBoss.class)
abstract class WitherBoss_moreBlueMixin {
    // moreBlueSkulls: the blue-skull roll in performRangedAttack uses random.nextFloat() < 0.001F
    // in vanilla; dividing the roll by 100 raises the chance to ~10% for testing.
    @Redirect(method = "performRangedAttack(ILnet/minecraft/world/entity/LivingEntity;)V", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/RandomSource;nextFloat()F"))
    private float neoforgeCarpet$moreBlueSkulls(RandomSource random) {
        float roll = random.nextFloat();
        return CarpetSettings.moreBlueSkulls.value() ? roll / 100.0F : roll;
    }
}
