package neoforge_carpet_test;

import neoforge_carpet.compat.LaserRange;
import neoforge_carpet.compat.RuleModRequirements;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("neoforge_carpet_test")
@PrefixGameTestTemplate(false)
public final class LaserRangeGameTests {
    private static Entity beam(GameTestHelper test) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("cataclysm", "laser_beam"));
        Entity b = type.create(test.getLevel());
        test.assertTrue(b != null, "Missing Cataclysm laser");
        b.setPos(test.absolutePos(new BlockPos(1, 32, 1)).getCenter());
        return b;
    }

    @GameTest(template = "hopper_counter", batch = "laser_range")
    public static void laserBudget(GameTestHelper test) {
        var rule = CarpetSettings.cataclysmLaserRangeLimit;
        boolean installed = ModList.get().isLoaded("cataclysm");
        test.assertTrue(rule.defaultValue, "Default must be enabled");
        test.assertTrue(RuleModRequirements.available(rule) == installed, "Wrong mod gate");
        test.assertTrue("cataclysm laserRangeLimit".equals(RuleModRequirements.Group.primary(rule).path(rule)), "Wrong command");
        test.assertTrue(LaserRange.stepScale(0, Double.NaN) == 0 && LaserRange.stepScale(0, Double.POSITIVE_INFINITY) == 0,
                "Nonfinite motion");
        if (installed) {
            boolean old = rule.value();
            try {
                rule.applyForSession(true);
                Entity b = beam(test);
                b.getPersistentData().putDouble(LaserRange.KEY, 996);
                b.setDeltaMovement(0, 2, 0);
                b.tick();
                test.assertTrue(!b.isRemoved() && b.getPersistentData().getDouble(LaserRange.KEY) == 998, "First leg");
                CompoundTag tag = b.saveWithoutId(new CompoundTag());
                b = beam(test);
                b.load(tag);
                b.setDeltaMovement(0, -2, 0);
                b.tick();
                test.assertTrue(!b.isRemoved() && b.getPersistentData().getDouble(LaserRange.KEY) == 1000, "Reload, turn or 1000 boundary");
                b.tick();
                test.assertTrue(b.isRemoved(), "Did not expire on crossing");
                b = beam(test);
                b.getPersistentData().putDouble(LaserRange.KEY, 999);
                double y = b.getY();
                b.setDeltaMovement(0, 9, 0);
                b.tick();
                test.assertTrue(b.isRemoved() && Math.abs(b.getY() - y - 1) < 1e-6, "Final segment was not clipped");
                b = beam(test);
                b.setDeltaMovement(0, 500000, 0);
                b.tick();
                test.assertTrue(b.isRemoved() && b.getY() == y, "Extreme velocity reached movement");
                rule.applyForSession(false);
                b = beam(test);
                b.getPersistentData().putDouble(LaserRange.KEY, 999);
                b.setDeltaMovement(0, 4, 0);
                b.tick();
                test.assertTrue(!b.isRemoved() && b.getY() == y+4, "Disabled rule changed movement");
            } finally {
                rule.applyForSession(old);
            }
        }
        test.succeed();
    }
}
