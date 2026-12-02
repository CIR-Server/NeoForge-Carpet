// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Deviation (documented): rule-off is vanilla-exact - the aiStep re-check reproduces the whole
// vanilla condition (including powder snow) and the hurt path calls the original method. With the
// rule on, parrots stay on the shoulder until the player takes damage, matching the rule text
// "Parrots stay on the shoulder until real damage" (upstream's `||` grouping still dropped them
// in water / while flying / while sleeping, which contradicts that description).
package neoforge_carpet.mixin.rules.easy;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class Player_parrotMixin extends LivingEntity {
    @Shadow
    @Final
    private Abilities abilities;

    @Shadow
    protected abstract void removeEntitiesOnShoulder();

    @Shadow
    public abstract CompoundTag getShoulderEntityLeft();

    @Shadow
    protected abstract void setShoulderEntityLeft(CompoundTag tag);

    @Shadow
    public abstract CompoundTag getShoulderEntityRight();

    @Shadow
    protected abstract void setShoulderEntityRight(CompoundTag tag);

    @Shadow
    protected abstract void respawnEntityOnShoulder(CompoundTag tag);

    @Unique
    private float neoforgeCarpet$hurtAmount;

    protected Player_parrotMixin(EntityType<? extends LivingEntity> entityType, Level level) {
        super(entityType, level);
    }

    // The drop is re-evaluated right after the shoulder sound calls, so the vanilla call in the
    // impossible-to-read `if` chain is cancelled and replaced by the exact same condition below.
    @Redirect(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;removeEntitiesOnShoulder()V"))
    private void neoforgeCarpet$cancelShoulderDrop(Player player) {
        // Intentionally empty; neoforgeCarpet$recheckShoulderDrop runs the condition instead.
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", shift = At.Shift.AFTER, ordinal = 1,
            target = "Lnet/minecraft/world/entity/player/Player;playShoulderEntityAmbientSound(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void neoforgeCarpet$recheckShoulderDrop(CallbackInfo ci) {
        boolean willDrop = !CarpetSettings.persistentParrots.value() || this.abilities.invulnerable;
        if (!willDrop) {
            return;
        }
        // Mirrors the two vanilla checks exactly (1.21.1 bytecode):
        //   if (!level.isClientSide && (fallDistance > 0.5F || isInWater())) remove();
        //   if (abilities.flying || isSleeping() || isInPowderSnow) remove();
        if (!this.level().isClientSide && (this.fallDistance > 0.5F || this.isInWater())) {
            this.removeEntitiesOnShoulder();
        }
        if (this.abilities.flying || this.isSleeping() || this.isInPowderSnow) {
            this.removeEntitiesOnShoulder();
        }
    }

    @Inject(method = "hurt", at = @At("HEAD"))
    private void neoforgeCarpet$captureHurtAmount(DamageSource source, float amount,
                                                   CallbackInfoReturnable<Boolean> cir) {
        this.neoforgeCarpet$hurtAmount = amount;
    }

    @Redirect(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;removeEntitiesOnShoulder()V"))
    private void neoforgeCarpet$damageDismount(Player player) {
        if (!CarpetSettings.persistentParrots.value()) {
            // Vanilla: any damage drops both parrots.
            this.removeEntitiesOnShoulder();
            return;
        }
        if (!this.isShiftKeyDown()) {
            // Persistent parrots: only real damage can knock them off, one shoulder at a time.
            float amount = this.neoforgeCarpet$hurtAmount;
            if (this.random.nextFloat() < amount / 15.0F) {
                this.neoforgeCarpet$dismountLeft();
            }
            if (this.random.nextFloat() < amount / 15.0F) {
                this.neoforgeCarpet$dismountRight();
            }
        }
    }

    @Unique
    private void neoforgeCarpet$dismountLeft() {
        this.respawnEntityOnShoulder(this.getShoulderEntityLeft());
        this.setShoulderEntityLeft(new CompoundTag());
    }

    @Unique
    private void neoforgeCarpet$dismountRight() {
        this.respawnEntityOnShoulder(this.getShoulderEntityRight());
        this.setShoulderEntityRight(new CompoundTag());
    }
}
