package neoforge_carpet.rules;

import neoforge_carpet.rules.compat.InvaderEquipmentRules;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Replaces netherite equipment on newly spawned mobs with diamond equivalents.
 *
 * <p>false: disabled. exceptNether: only the Nether may keep netherite gear.
 * true: replace it in every dimension. Mobs loaded from disk are not touched.</p>
 */
public final class MobSpawnNetheriteGearRules {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private MobSpawnNetheriteGearRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MobSpawnNetheriteGearRules::onJoinLevel);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk()
                || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        String mode = CarpetSettings.mobSpawnNetheriteGear.value();
        if (mode.equals("false")) {
            return;
        }
        if (mode.equals("exceptNether") && event.getLevel().dimension() == Level.NETHER) {
            return;
        }
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (!stack.isEmpty()
                    && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().contains("netherite")) {
                mob.setItemSlot(slot, InvaderEquipmentRules.replacementFor(mob, slot, "diamond"));
            }
        }
    }
}
