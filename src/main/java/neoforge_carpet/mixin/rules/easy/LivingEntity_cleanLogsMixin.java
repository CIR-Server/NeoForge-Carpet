// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Deviation (documented): upstream returned `hasCustomName() && cleanLogs`, which suppresses the
// "Named entity died" console line when the rule is OFF. That breaks the rule-off-is-vanilla
// requirement, so the condition is inverted here: cleanLogs = suppress the line, off = vanilla.
// This is a server-side log line, so the mixin belongs to the common list even though the rule is
// also listed under the client category.
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
abstract class LivingEntity_cleanLogsMixin extends Entity {
    protected LivingEntity_cleanLogsMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Redirect(method = "die", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hasCustomName()Z"))
    private boolean neoforgeCarpet$cleanLogs(LivingEntity entity) {
        return entity.hasCustomName() && !CarpetSettings.cleanLogs.value();
    }
}
