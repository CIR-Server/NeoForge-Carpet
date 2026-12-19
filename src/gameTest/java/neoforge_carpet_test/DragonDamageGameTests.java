package neoforge_carpet_test;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PortGameTests.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DragonDamageGameTests {
    @GameTest(template = "hopper_counter", batch = "ender_dragon_mob_damage")
    public static void dragonDamageAndSkulls(GameTestHelper test) {
        var level = test.getLevel();
        var server = level.getServer();
        var rule = CarpetSettings.enderDragonMobDamage;
        boolean previous = rule.value();
        var mob = EntityType.ZOMBIE.create(level);
        var melee = level.damageSources().mobAttack(mob);
        var charged = EntityType.CREEPER.create(level);
        charged.thunderHit(level, EntityType.LIGHTNING_BOLT.create(level));
        var ordinary = EntityType.CREEPER.create(level);
        var blast = level.damageSources().explosion(charged, charged);
        try {
            rule.applyForSession(false);
            var disabled = dragon(test);
            disabled.hurt(disabled.head, melee, 10);
            test.assertTrue(disabled.getHealth() == disabled.getMaxHealth(), "Rule off allowed mob damage");

            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                    "carpet enderDragonMobDamage true");
            test.assertTrue(rule.value(), "Cannot enable enderDragonMobDamage");
            var head = dragon(test);
            var body = dragon(test);
            head.hurt(head.head, melee, 10);
            body.hurt(melee, 10);
            test.assertTrue(head.getHealth() < body.getHealth() && body.getHealth() < body.getMaxHealth(),
                    "Head and body damage did not follow vanilla scaling");
            var other = dragon(test);
            other.hurt(other.head, level.damageSources().generic(), 10);
            test.assertTrue(other.getHealth() == other.getMaxHealth(), "Unrelated damage bypassed dragon immunity");

            checkDrop(test, level.damageSources().explosion(ordinary, ordinary), false, false);
            checkDrop(test, level.damageSources().mobAttack(charged), false, false);
            checkDrop(test, blast, true, false);
            test.assertTrue(!charged.canDropMobsSkull(), "Creeper still has its skull allowance");
            checkDrop(test, blast, false, false);
            var flyingKill = EntityType.CREEPER.create(level);
            flyingKill.thunderHit(level, EntityType.LIGHTNING_BOLT.create(level));
            checkDrop(test, level.damageSources().explosion(flyingKill, flyingKill), true, true);
            checkExplosion(test);
        } finally {
            rule.applyForSession(previous);
        }
        test.succeed();
    }

    private static void checkExplosion(GameTestHelper test) {
        var level = test.getLevel();
        var dragon = dragon(test);
        var charged = EntityType.CREEPER.create(level);
        charged.thunderHit(level, EntityType.LIGHTNING_BOLT.create(level));
        charged.setPos(dragon.position().add(1, 0, 0));
        dragon.setHealth(1);
        dragon.getPhaseManager().setPhase(EnderDragonPhase.SITTING_SCANNING);
        for (var part : dragon.getSubEntities()) part.setPos(dragon.position());
        test.assertTrue(level.addFreshEntity(dragon), "Cannot add multipart dragon");
        try {
            level.explode(charged, charged.getX(), charged.getY(), charged.getZ(), 6,
                    net.minecraft.world.level.Level.ExplosionInteraction.NONE);
            var drops = level.getEntitiesOfClass(ItemEntity.class, dragon.getBoundingBox().inflate(1),
                    drop -> drop.getItem().is(Items.DRAGON_HEAD));
            try {
                test.assertTrue(dragon.isDeadOrDying() && drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
                        "Charged blast against a multipart dragon should drop exactly one head");
            } finally {
                drops.forEach(ItemEntity::discard);
            }
        } finally {
            dragon.discard();
        }
    }

    private static EnderDragon dragon(GameTestHelper test) {
        var dragon = EntityType.ENDER_DRAGON.create(test.getLevel());
        dragon.setPos(test.absolutePos(new BlockPos(2, 3, 2)).getCenter());
        return dragon;
    }

    private static void checkDrop(GameTestHelper test, DamageSource source, boolean expectHead, boolean flying) {
        var dragon = dragon(test);
        dragon.getPhaseManager().setPhase(flying ? EnderDragonPhase.HOLDING_PATTERN : EnderDragonPhase.SITTING_SCANNING);
        dragon.setHealth(1);
        dragon.hurt(dragon.head, source, 20);
        var drops = test.getLevel().getEntitiesOfClass(ItemEntity.class, dragon.getBoundingBox().inflate(1),
                drop -> drop.getItem().is(Items.DRAGON_HEAD));
        try {
            test.assertTrue(flying ? dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING
                    : dragon.isDeadOrDying(), "Expected a lethal hit from " + source + ", flying=" + flying + " health=" + dragon.getHealth() + " phase=" + dragon.getPhaseManager().getCurrentPhase().getPhase());
            test.assertTrue(drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == (expectHead ? 1 : 0),
                    "Unexpected dragon head count for " + source + ", flying=" + flying);
        } finally {
            drops.forEach(ItemEntity::discard);
        }
    }
}
