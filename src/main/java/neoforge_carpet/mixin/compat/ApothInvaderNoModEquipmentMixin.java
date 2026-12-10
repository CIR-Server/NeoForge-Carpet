package neoforge_carpet.mixin.compat;

import neoforge_carpet.rules.compat.InvaderEquipmentRules;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces modded invader weapons/armor with vanilla equipment, using the
 * invader's LootRarity to pick iron/diamond/netherite gear.
 */
@Pseudo
@Mixin(targets = "dev.shadowsoffire.apotheosis.mobs.types.Invader", remap = false)
abstract class ApothInvaderNoModEquipmentMixin {
    @Inject(method = "initBoss", at = @At("RETURN"), require = 0)
    private void neoforgeCarpet$replaceModGear(Mob mob, @Coerce Object context,
                                                @Coerce Object rarity, CallbackInfo ci) {
        if (mob.level().isClientSide) {
            return;
        }
        String weaponRule = CarpetSettings.apothInvaderNoModWeapon.value();
        String armorRule = CarpetSettings.apothInvaderNoModArmor.value();
        replaceIfBlocked(mob, EquipmentSlot.MAINHAND, weaponRule, rarity);
        replaceIfBlocked(mob, EquipmentSlot.OFFHAND, weaponRule, rarity);
        replaceIfBlocked(mob, EquipmentSlot.HEAD, armorRule, rarity);
        replaceIfBlocked(mob, EquipmentSlot.CHEST, armorRule, rarity);
        replaceIfBlocked(mob, EquipmentSlot.LEGS, armorRule, rarity);
        replaceIfBlocked(mob, EquipmentSlot.FEET, armorRule, rarity);
    }

    private static void replaceIfBlocked(Mob mob, EquipmentSlot slot, String rule, Object rarity) {
        var stack = mob.getItemBySlot(slot);
        if (InvaderEquipmentRules.blocks(rule, stack)) {
            float dropChance = InvaderEquipmentRules.dropChance(mob, slot);
            mob.setItemSlot(slot, InvaderEquipmentRules.replacement(mob, slot, rarity, stack));
            InvaderEquipmentRules.restoreDropChance(mob, slot, dropChance);
        }
    }
}
