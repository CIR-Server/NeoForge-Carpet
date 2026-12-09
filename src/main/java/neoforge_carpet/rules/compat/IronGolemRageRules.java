package neoforge_carpet.rules.compat;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Iron golems gain attack damage from health actually lost to entity attacks.
 * Non-entity damage is ignored, healing never lowers the accumulated total, and
 * the bonus is capped at +10 (one +2.5 step per 20 lost health).
 */
public final class IronGolemRageRules {
    private static final String LOST_KEY = "neoforge_carpet:iron_golem_lost_health";
    private static final ResourceLocation MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("neoforge_carpet", "iron_golem_rage");
    private static final Map<IronGolem, Float> PRE_DAMAGE = new WeakHashMap<>();

    private IronGolemRageRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, IronGolemRageRules::onPreDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, IronGolemRageRules::onPostDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, IronGolemRageRules::onJoinLevel);
    }

    private static void onPreDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof IronGolem golem
                && !golem.level().isClientSide
                && CarpetSettings.ironGolemRageDamage.value()) {
            PRE_DAMAGE.put(golem, golem.getHealth());
        }
    }

    private static void onPostDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof IronGolem golem) || golem.level().isClientSide) {
            return;
        }
        Float before = PRE_DAMAGE.remove(golem);
        if (before == null || event.getSource().getEntity() == null) {
            return;
        }
        double lost = Math.max(0.0, before - golem.getHealth());
        if (lost <= 0.0) {
            return;
        }
        var data = golem.getPersistentData();
        double total = data.getDouble(LOST_KEY) + lost;
        data.putDouble(LOST_KEY, total);
        applyBonus(golem, total);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof IronGolem golem)) {
            return;
        }
        if (!CarpetSettings.ironGolemRageDamage.value()) {
            removeBonus(golem);
            return;
        }
        applyBonus(golem, golem.getPersistentData().getDouble(LOST_KEY));
    }

    private static void applyBonus(IronGolem golem, double totalLost) {
        AttributeInstance attack = golem.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null) {
            return;
        }
        double bonus = Math.min(10.0, Math.floor(totalLost / 20.0) * 2.5);
        if (bonus <= 0.0) {
            attack.removeModifier(MODIFIER_ID);
            return;
        }
        attack.addOrUpdateTransientModifier(new AttributeModifier(
                MODIFIER_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
    }

    private static void removeBonus(IronGolem golem) {
        AttributeInstance attack = golem.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack != null) {
            attack.removeModifier(MODIFIER_ID);
        }
    }
}
