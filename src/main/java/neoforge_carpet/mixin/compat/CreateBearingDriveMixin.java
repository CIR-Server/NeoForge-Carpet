package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import neoforge_carpet.compat.BearingOptimizer;
import neoforge_carpet.rules.ai.MobActivity;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity", remap = false)
abstract class CreateBearingDriveMixin implements BearingOptimizer.Owner {
    @Unique private BearingOptimizer carpet$drive;

    @Override
    public BearingOptimizer carpet$drive(boolean create) {
        if (create && carpet$drive == null) {
            carpet$drive = new BearingOptimizer();
            ((MechanicalBearingBlockEntity) (Object) this).setChanged();
        }
        return carpet$drive;
    }

    @Override
    public void carpet$invalidateDrive() {
        if (carpet$drive == null) return;
        carpet$drive = null;
        ((MechanicalBearingBlockEntity) (Object) this).setChanged();
    }

    // A stopped bearing can have no contraption entity at all. Players can still edit it.
    @Inject(method = "tick", at = @At("HEAD"), require = 1)
    private void carpet$checkStoppedDrive(CallbackInfo ci) {
        if (carpet$drive == null) return;
        var drive = (MechanicalBearingBlockEntity) (Object) this;
        if (drive.isRunning() && drive.getMovedContraption() != null && CarpetSettings.createBearingCollisionOptimization.value()) return;
        if (drive.getLevel() instanceof ServerLevel level
                && MobActivity.playerInChunks(level, new ChunkPos(drive.getBlockPos()), false)) carpet$invalidateDrive();
    }

    @Inject(method = "write", at = @At("RETURN"), require = 1)
    private void carpet$saveDrive(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (!clientPacket && carpet$drive != null) {
            var pos = ((MechanicalBearingBlockEntity) (Object) this).getBlockPos();
            tag.put(BearingOptimizer.KEY, carpet$drive.save(pos));
        }
    }

    @Inject(method = "read", at = @At("RETURN"), require = 1)
    private void carpet$loadDrive(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (clientPacket) return;
        var pos = ((MechanicalBearingBlockEntity) (Object) this).getBlockPos();
        var data = tag.getCompound(BearingOptimizer.KEY);
        carpet$drive = data.contains("Position") && data.getLong("Position") == pos.asLong()
                ? BearingOptimizer.load(data) : null;
    }
}
