package neoforge_carpet.rules;

import neoforge_carpet.rules.boss.BossTypes;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class ExtendedMaxHealth {
    // A zero-value modifier travels with this boss through saves and vanilla attribute packets.
    // It does not depend on the client's current rule or change the boss's base health.
    private static final AttributeModifier LOW = marker(2048);
    private static final AttributeModifier MEDIUM = marker(4096);
    private static final AttributeModifier HIGH = marker(65536);

    private ExtendedMaxHealth() {}

    private static AttributeModifier marker(int limit) {
        return new AttributeModifier(ResourceLocation.fromNamespaceAndPath("neoforge_carpet", "boss_health_" + limit),
                0.0, AttributeModifier.Operation.ADD_VALUE);
    }

    public static int limit(AttributeInstance attribute) {
        if (attribute.hasModifier(LOW.id())) return 2048;
        if (attribute.hasModifier(MEDIUM.id())) return 4096;
        return attribute.hasModifier(HIGH.id()) ? 65536 : 0;
    }

    public static void initialize(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel)) return;
        AttributeModifier selected = switch (CarpetSettings.maxHealthBreakLimit.value()) {
            case "2048" -> LOW;
            case "4096" -> MEDIUM;
            case "true" -> HIGH;
            default -> null;
        };
        if (selected == null || !BossTypes.isBoss(entity)) return;
        var health = entity.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        boolean full = entity.getHealth() == entity.getMaxHealth();
        health.addPermanentModifier(selected);
        if (full) entity.setHealth(entity.getMaxHealth());
    }

    public static void restore(LivingEntity entity) {
        // AttributeMap.load merges into the constructor's attributes. A save without
        // a marker must not inherit a newly enabled rule when its chunk reloads.
        if (!(entity.level() instanceof ServerLevel) || !entity.getAttributes().hasModifier(Attributes.MAX_HEALTH, LOW.id())
                && !entity.getAttributes().hasModifier(Attributes.MAX_HEALTH, MEDIUM.id())
                && !entity.getAttributes().hasModifier(Attributes.MAX_HEALTH, HIGH.id())) return;
        var health = entity.getAttribute(Attributes.MAX_HEALTH);
        if (health == null) return;
        health.removeModifier(LOW.id());
        health.removeModifier(MEDIUM.id());
        health.removeModifier(HIGH.id());
    }

    public static void migrate(LivingEntity entity, CompoundTag tag) {
        // RC2 had one global toggle. Preserve legacy bosses already above the vanilla cap.
        if (!(entity.level() instanceof ServerLevel) || tag.getFloat("Health") <= 1024 || !BossTypes.isBoss(entity)) return;
        var health = entity.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && limit(health) == 0) health.addPermanentModifier(HIGH);
    }
}
