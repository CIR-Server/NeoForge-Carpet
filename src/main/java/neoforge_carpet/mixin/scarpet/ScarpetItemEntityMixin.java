package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.access.ItemEntityInterface;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemEntity.class)
public interface ScarpetItemEntityMixin extends ItemEntityInterface {
    @Override
    @Accessor("pickupDelay")
    int getPickupDelayCM();
}
