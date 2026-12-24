package neoforge_carpet.mixin.rules.lifetime;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.metrics.lifetime.LifetimeTracker;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
abstract class ItemEntityLifetimeMixin {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;onDestroyed(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void neoforgeCarpet$recordDestruction(ItemStack stack, ItemEntity entity, DamageSource source,
                                                  Operation<Void> original) {
        LifetimeTracker.Removal removal = damageCause(source);
        if (removal != null) {
            LifetimeTracker.markRemoval(entity, removal);
        }
        original.call(stack, entity, source);
    }

    private static LifetimeTracker.Removal damageCause(DamageSource source) {
        if (source.is(DamageTypeTags.IS_LIGHTNING)) return LifetimeTracker.Removal.STRUCK_BY_LIGHTNING;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return LifetimeTracker.Removal.EXPLOSION;
        if (source.is(DamageTypes.LAVA)) return LifetimeTracker.Removal.LAVA;
        if (source.is(DamageTypeTags.IS_FIRE)) return LifetimeTracker.Removal.FIRE;
        if (source.is(DamageTypes.CACTUS)) return LifetimeTracker.Removal.CACTUS;
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) return LifetimeTracker.Removal.VOID;
        return null;
    }

    @WrapOperation(method = "playerTouch",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private void neoforgeCarpet$recordPickup(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.PLAYER_PICKUP);
        original.call(entity);
    }

    @WrapOperation(method = "merge(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V"))
    private static void neoforgeCarpet$recordMerge(ItemEntity entity, Operation<Void> original) {
        LifetimeTracker.markRemoval(entity, LifetimeTracker.Removal.ITEM_MERGED);
        original.call(entity);
    }
}
