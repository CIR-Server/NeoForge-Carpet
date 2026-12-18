package neoforge_carpet.mixin.rules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.rules.ExtendedMaxHealth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AttributeInstance.class)
abstract class AttributeInstanceAccess {
    @WrapOperation(method = "calculateValue", require = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/attributes/Attribute;sanitizeValue(D)D"))
    private double neoforgeCarpet$limitHealth(Attribute attribute, double value, Operation<Double> original) {
        if (value > 1024 && attribute == Attributes.MAX_HEALTH.value()) {
            int limit = ExtendedMaxHealth.limit((AttributeInstance) (Object) this);
            if (limit > 0) return Math.min(value, limit);
        }
        return original.call(attribute, value);
    }
}
