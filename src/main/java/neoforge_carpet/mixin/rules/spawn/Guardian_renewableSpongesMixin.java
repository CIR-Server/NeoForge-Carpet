// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.spawn;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * renewableSponges: lightning on a regular guardian converts it into an elder guardian (which then
 * drops a sponge). Vanilla {@code Guardian} does not override {@code Entity#thunderHit}, so this
 * mixin adds the override; when the rule is off the vanilla super call is used verbatim.
 */
@Mixin(Guardian.class)
public abstract class Guardian_renewableSpongesMixin extends Monster {
    protected Guardian_renewableSpongesMixin(EntityType<? extends Monster> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void thunderHit(ServerLevel level, LightningBolt lightning) {
        if (!this.level().isClientSide
                && !this.isRemoved()
                && CarpetSettings.renewableSponges.value()
                // The Object cast keeps the compiler from rejecting the instanceof against a sibling class.
                && !(((Object) this) instanceof ElderGuardian)) {
            ElderGuardian elderGuardian = new ElderGuardian(EntityType.ELDER_GUARDIAN, this.level());
            elderGuardian.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), this.getXRot());
            elderGuardian.finalizeSpawn(level, this.level().getCurrentDifficultyAt(elderGuardian.blockPosition()),
                    MobSpawnType.CONVERSION, null);
            elderGuardian.setNoAi(this.isNoAi());
            if (this.hasCustomName()) {
                elderGuardian.setCustomName(this.getCustomName());
                elderGuardian.setCustomNameVisible(this.isCustomNameVisible());
            }
            this.level().addFreshEntity(elderGuardian);
            this.discard();
        } else {
            super.thunderHit(level, lightning);
        }
    }
}
