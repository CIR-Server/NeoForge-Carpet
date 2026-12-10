// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.world;

import neoforge_carpet.api.LevelEntityLimitAccess;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import neoforge_carpet.settings.CarpetSettings;

@Mixin(LivingEntity.class)
public abstract class LivingEntity_maxCollisionsMixin extends Entity
{

    public LivingEntity_maxCollisionsMixin(EntityType<?> entityType, Level level)
    {
        super(entityType, level);
    }

    @Shadow
    protected abstract void doPush(Entity entity);

    @Inject(method = "pushEntities", cancellable = true, at = @At("HEAD"))
    private void tickPushingReplacement(CallbackInfo ci)
    {
        if (CarpetSettings.maxEntityCollisions.value() == 0)
        {
            return;
        }
        List<Entity> entities;
        int maxEntityCramming = -1;
        if (CarpetSettings.maxEntityCollisions.value() > 0)
        {
            maxEntityCramming = this.level().getGameRules().getInt(GameRules.RULE_MAX_ENTITY_CRAMMING);
            entities = ((LevelEntityLimitAccess) this.level()).getOtherEntitiesLimited(
                    this,
                    this.getBoundingBox(),
                    EntitySelector.pushableBy(this),
                    Math.max(CarpetSettings.maxEntityCollisions.value(), maxEntityCramming));
        }
        else
        {
            entities = this.level().getEntities(this, this.getBoundingBox(), EntitySelector.pushableBy(this));
        }

        if (!entities.isEmpty())
        {
            if (maxEntityCramming < 0)
            {
                maxEntityCramming = this.level().getGameRules().getInt(GameRules.RULE_MAX_ENTITY_CRAMMING);
            }
            if (maxEntityCramming > 0 && entities.size() > maxEntityCramming - 1 && this.random.nextInt(4) == 0)
            {
                int candidates = 0;

                for (Entity entity : entities)
                {
                    if (!entity.isPassenger())
                    {
                        ++candidates;
                    }
                }

                if (candidates > maxEntityCramming - 1)
                {
                    this.hurt(damageSources().cramming(), 6.0F);
                }
            }
            if (CarpetSettings.maxEntityCollisions.value() > 0 && entities.size() > CarpetSettings.maxEntityCollisions.value())
            {
                for (Entity entity : entities.subList(0, CarpetSettings.maxEntityCollisions.value()))
                {
                    this.doPush(entity);
                }
            }
            else
            {
                for (Entity entity : entities)
                {
                    this.doPush(entity);
                }
            }
        }
        ci.cancel();
    }
}
