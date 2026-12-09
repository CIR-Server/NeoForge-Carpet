package neoforge_carpet.rules.compat;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Gives newly spawned iron golems a random armor value from 8 to 20.
 * A persistent marker keeps chunk reloads from rerolling the same golem.
 */
public final class IronGolemArmorRules {
    private static final String APPLIED_KEY = "neoforge_carpet:random_armor";

    private IronGolemArmorRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, IronGolemArmorRules::onJoinLevel);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!neoforge_carpet.settings.CarpetSettings.ironGolemRandomArmor.value()
                || event.getLevel().isClientSide
                || !(event.getEntity() instanceof IronGolem golem)
                || golem.getType() != EntityType.IRON_GOLEM
                || golem.getPersistentData().getBoolean(APPLIED_KEY)) {
            return;
        }
        var armor = golem.getAttribute(Attributes.ARMOR);
        if (armor == null) {
            return;
        }
        armor.setBaseValue(8 + golem.getRandom().nextInt(13));
        golem.getPersistentData().putBoolean(APPLIED_KEY, true);
    }
}
