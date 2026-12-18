package neoforge_carpet.mixin.rules;

import neoforge_carpet.rules.ExtendedMaxHealth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class RangedAttribute_maxHealthMixin {
    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void neoforgeCarpet$spawnLimit(CallbackInfo ci) {
        ExtendedMaxHealth.initialize((LivingEntity) (Object) this);
    }

    @Inject(method = "readAdditionalSaveData", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/attributes/AttributeMap;load(Lnet/minecraft/nbt/ListTag;)V"), require = 1)
    private void neoforgeCarpet$clearSpawnLimit(CompoundTag tag, CallbackInfo ci) {
        ExtendedMaxHealth.restore((LivingEntity) (Object) this);
    }

    @Inject(method = "readAdditionalSaveData", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/ai/attributes/AttributeMap;load(Lnet/minecraft/nbt/ListTag;)V"), require = 1)
    private void neoforgeCarpet$legacyLimit(CompoundTag tag, CallbackInfo ci) {
        ExtendedMaxHealth.migrate((LivingEntity) (Object) this, tag);
    }
}
