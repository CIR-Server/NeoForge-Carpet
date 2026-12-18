package neoforge_carpet.mixin.compat;

import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.blockEntity.SmartBlockEntity", remap = false)
public interface CreateSmartBlockEntityAccess {
    @Accessor("initialized") boolean carpet$initialized();
    @Accessor("behaviours") Map<?, ?> carpet$behaviours();
}
