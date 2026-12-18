package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import neoforge_carpet.config.BossExperienceConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.EventHooks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MaxHealthGameTests {
    @GameTest(template = "hopper_counter", batch = "extended_health")
    public static void snapshotsBossHealthAtSpawn(GameTestHelper test) {
        var rule = CarpetSettings.maxHealthBreakLimit;
        var previous = rule.value();
        try {
            double armorLimit = Attributes.ARMOR.value().sanitizeValue(70000);
            double nanFallback = Attributes.MAX_HEALTH.value().sanitizeValue(Double.NaN);
            for (String mode : rule.options) {
                rule.applyForSession(mode);
                int limit = switch (mode) {
                    case "true" -> 65536;
                    case "false" -> 1024;
                    default -> Integer.parseInt(mode);
                };
                var wither = EntityType.WITHER.create(test.getLevel());
                var health = wither.getAttribute(Attributes.MAX_HEALTH);
                health.setBaseValue(1000);
                health.addTransientModifier(new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(PortGameTests.MOD_ID, "double_health"),
                        1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                test.assertTrue(wither.getMaxHealth() == Math.min(2000, limit), "Final modifier cap for " + mode);
                health.setBaseValue(80000);
                wither.setHealth(limit - 5);
                test.assertTrue(wither.getMaxHealth() == limit, "Spawn limit for " + mode);
                rule.applyForSession(mode.equals("false") ? "true" : "false");
                health.setBaseValue(70000);
                test.assertTrue(wither.getMaxHealth() == limit && wither.getHealth() == limit - 5,
                        "Changing rule affected an existing boss for " + mode);
                var copy = EntityType.WITHER.create(test.getLevel());
                copy.load(wither.saveWithoutId(new CompoundTag()));
                test.assertTrue(copy.getMaxHealth() == limit && copy.getHealth() == limit - 5,
                        "Reload failed to preserve " + mode);
            }
            rule.applyForSession("true");
            var cow = EntityType.COW.create(test.getLevel());
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(3000);
            test.assertTrue(cow.getMaxHealth() == 1024, "Non-boss health changed");
            test.assertTrue(Attributes.MAX_HEALTH.value().sanitizeValue(Double.NaN) == nanFallback,
                    "Must preserve NaN handling");
            test.assertTrue(Attributes.ARMOR.value().sanitizeValue(70000) == armorLimit,
                    "Must not change armor limits");
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    @GameTest(template = "hopper_counter", batch = "boss_experience")
    public static void scalesOnlyBossPayouts(GameTestHelper test) {
        var rule = CarpetSettings.bossMoreExperience;
        var previous = rule.value();
        var ids = BossExperienceConfig.ENTITIES.get();
        var namespaces = BossExperienceConfig.MODS.get();
        try {
            BossExperienceConfig.ENTITIES.set(java.util.List.of());
            BossExperienceConfig.MODS.set(java.util.List.of("minecraft"));
            var wither = EntityType.WITHER.create(test.getLevel());
            var dragon = EntityType.ENDER_DRAGON.create(test.getLevel());
            var cow = EntityType.COW.create(test.getLevel());
            for (int multiplier : new int[]{1, 2, 4, 8, 16}) {
                rule.applyForSession(multiplier == 1 ? "false" : multiplier + "x");
                test.assertTrue(EventHooks.getExperienceDrop(wither, null, 50) == 50 * multiplier, "Wither payout");
                test.assertTrue(EventHooks.getExperienceDrop(dragon, null, 40) == 40 * multiplier, "Dragon installment");
                test.assertTrue(EventHooks.getExperienceDrop(cow, null, 3) == 3, "Ordinary mob got a bonus");
                test.assertTrue(EventHooks.getExperienceDrop(wither, null, 0) == 0, "Created experience from zero");
            }
            BossExperienceConfig.MODS.set(java.util.List.of());
            BossExperienceConfig.ENTITIES.set(java.util.List.of("minecraft:cow"));
            test.assertTrue(EventHooks.getExperienceDrop(wither, null, 50) == 50, "Disabled namespace still active");
            test.assertTrue(EventHooks.getExperienceDrop(cow, null, 3) == 48, "Explicit ID was ignored");
        } finally {
            BossExperienceConfig.MODS.set(namespaces);
            BossExperienceConfig.ENTITIES.set(ids);
            rule.applyForSession(previous);
        }
        test.succeed();
    }
}
