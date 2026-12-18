package neoforge_carpet.rules.boss;

import neoforge_carpet.config.BossExperienceConfig;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

public final class BossExperience {
    private BossExperience() {}

    public static void onDrop(LivingExperienceDropEvent event) {
        int multiplier = switch (CarpetSettings.bossMoreExperience.value()) {
            case "2x" -> 2;
            case "4x" -> 4;
            case "8x" -> 8;
            case "16x" -> 16;
            default -> 1;
        };
        var mob = event.getEntity();
        if (multiplier == 1 || event.getDroppedExperience() <= 0 || mob instanceof Player || mob.level().isClientSide) {
            return;
        }
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (BossExperienceConfig.ENTITIES.get().contains(id.toString())
                || BossExperienceConfig.MODS.get().contains(id.getNamespace()) && BossTypes.isBoss(mob)) {
            // Scale each existing payout (including dragon installments) without creating extra orbs ourselves.
            event.setDroppedExperience((int) Math.min(Integer.MAX_VALUE, (long) event.getDroppedExperience() * multiplier));
        }
    }
}
