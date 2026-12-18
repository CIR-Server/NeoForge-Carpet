package neoforge_carpet.mixin.compat;

import com.simibubi.create.content.fluids.tank.BoilerData;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.advancement.AdvancementBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntityTicker;
import neoforge_carpet.compat.BoilerMember;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.tank.FluidTankBlockEntity", remap = false)
abstract class CreateBoilerTankMixin implements BoilerMember {
    @Shadow protected IFluidHandler fluidCapability;
    @Shadow protected BlockPos lastKnownPos;
    @Shadow protected boolean updateConnectivity;
    @Shadow protected boolean updateCapability;
    @Shadow protected boolean queuedSync;
    @Shadow protected int syncCooldown;

    @Override
    public boolean carpet$canSleep(BlockEntityTicker<?> ticker) {
        // The member already caches its controller's handler. Never look up a
        // controller in the world here or keep a second list of loaded tanks.
        if (!(fluidCapability instanceof BoilerData.BoilerFluidHandler) || updateConnectivity
                || updateCapability || queuedSync || syncCooldown != 0 || !CarpetSettings.createBetterBoiler.value()) {
            return false;
        }
        var tank = (FluidTankBlockEntity) (Object) this;
        if (tank.getClass() != FluidTankBlockEntity.class || ticker.getClass() != SmartBlockEntityTicker.class
                || !(tank.getLevel() instanceof ServerLevel) || tank.isController() || tank.isVirtual()
                || tank.isChunkUnloaded() || !tank.getBlockPos().equals(lastKnownPos)) return false;

        var smart = (CreateSmartBlockEntityAccess) this;
        if (!smart.carpet$initialized()) return false;
        var behaviours = smart.carpet$behaviours();
        return behaviours.isEmpty() || (behaviours.size() == 1
                && behaviours.get(AdvancementBehaviour.TYPE) instanceof AdvancementBehaviour);
    }
}
