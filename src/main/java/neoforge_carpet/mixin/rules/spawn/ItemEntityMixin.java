// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * lightningKillsDropsFix: freshly dropped items (age &lt;= 8 ticks) survive a lightning strike,
 * matching the vanilla design where a strike destroys only items that have been lying around.
 *
 * <p>Does not implement {@code script.access.ItemEntityInterface}: the pickup-delay accessor is
 * already provided by {@code scarpet.ScarpetItemEntityMixin}, and a second implementation would add a
 * duplicate method to {@code ItemEntity}.</p>
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin extends Entity {
    @Shadow
    private int age;

    public ItemEntityMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
        if (!CarpetSettings.lightningKillsDropsFix.value() || this.age > 8) {
            super.thunderHit(level, lightning);
        }
    }
}
