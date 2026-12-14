package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import neoforge_carpet.compat.DisplayLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity", remap = false)
abstract class CreateDisplayLinkMixin implements DisplayLinks.Link {
    @Shadow protected BlockPos targetOffset;

    @Inject(method = {"target", "read"}, at = @At("RETURN"), require = 0)
    private void carpet$remember(CallbackInfo ci) {
        if (ModList.get().isLoaded("sable")) DisplayLinks.track((BlockEntity) (Object) this);
    }

    @Unique private boolean carpet$registered;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void carpet$trackLoaded(CallbackInfo ci) {
        // read() can run before the level has been attached.
        if (!carpet$registered) {
            carpet$registered = true;
            if (ModList.get().isLoaded("sable")) DisplayLinks.track((BlockEntity) (Object) this);
        }
    }

    @Inject(method = "invalidate", at = @At("HEAD"), require = 0)
    private void carpet$forget(CallbackInfo ci) {
        carpet$registered = false;
        DisplayLinks.forget((BlockEntity) (Object) this);
    }

    @Override
    public BlockPos carpet$rawTarget() {
        return ((BlockEntity) (Object) this).getBlockPos().offset(targetOffset);
    }

    @Override
    public void carpet$setTarget(BlockPos target) {
        DisplayLinkBlockEntity link = (DisplayLinkBlockEntity) (Object) this;
        link.target(target);
        link.notifyUpdate();
    }
}
