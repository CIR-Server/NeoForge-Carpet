package neoforge_carpet.compat;

import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import java.lang.ref.WeakReference;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Per-engine snapshot of the last successful Create shaft update. No world or chunk cache. */
public final class BoilerEngineState {
    private WeakReference<FluidTankBlockEntity> controller;
    private BlockPos enginePos, memberPos, shaftPos, shaftKey;
    private BlockState engineState, shaftState;
    private int heat, engines, size, direction, shaftDirection, remaining;
    private float water, speed, efficiency;
    private boolean passive, driven;

    public void remember(SteamEngineBlockEntity engine, FluidTankBlockEntity tank,
                         PoweredShaftBlockEntity shaft, int rotation) {
        var member = engine.source.get();
        if (member == null || member.getClass() != FluidTankBlockEntity.class || tank.boiler.attachedEngines == 0
                || tank.getClass() != FluidTankBlockEntity.class || shaft.getClass() != PoweredShaftBlockEntity.class
                || shaft.enginePos == null || !shaft.canBePoweredBy(engine.getBlockPos())) return;

        if (controller == null || controller.get() != tank) controller = new WeakReference<>(tank);
        enginePos = engine.getBlockPos();
        memberPos = member.getBlockPos();
        shaftPos = shaft.getBlockPos();
        engineState = engine.getBlockState();
        shaftState = shaft.getBlockState();
        shaftKey = shaft.enginePos;
        shaftDirection = shaft.movementDirection;
        efficiency = shaft.engineEfficiency;
        driven = shaft.hasSource();
        speed = shaft.getTheoreticalSpeed();
        direction = rotation;
        var boiler = tank.boiler;
        water = boiler.waterSupply;
        heat = boiler.activeHeat;
        passive = boiler.passiveHeat;
        engines = boiler.attachedEngines;
        size = tank.getTotalTankSize();
        // Run the full path at least once per second for advancement and add-on hooks.
        remaining = 19;
    }

    public boolean unchanged(SteamEngineBlockEntity engine, int rotation) {
        if (remaining <= 0 || rotation != direction || engine.getBlockState() != engineState
                || !enginePos.equals(engine.getBlockPos())) return false;
        var member = engine.source.get();
        var shaft = engine.target.get();
        var tank = controller.get();
        if (member == null || shaft == null || tank == null || member.isRemoved() || tank.isRemoved()
                || shaft.isRemoved() || member.isChunkUnloaded() || shaft.isChunkUnloaded() || tank.isChunkUnloaded()
                || member.getLevel() != engine.getLevel() || shaft.getLevel() != engine.getLevel()
                || tank.getLevel() != engine.getLevel() || !memberPos.equals(member.getBlockPos())
                || !shaftPos.equals(shaft.getBlockPos()) || !tank.isController()
                || !tank.getBlockPos().equals(member.getController())) return false;

        // PoweredShaftBlockEntity.update replaces enginePos even when output stays
        // constant. A competing writer or a shaft reset must wake this engine.
        if (shaft.enginePos != shaftKey || shaft.initialTicks != 0 || shaft.getBlockState() != shaftState
                || shaft.movementDirection != shaftDirection || shaft.engineEfficiency != efficiency
                || shaft.hasSource() != driven || shaft.getTheoreticalSpeed() != speed) return false;
        var boiler = tank.boiler;
        remaining--;
        return !boiler.needsHeatLevelUpdate && water == boiler.waterSupply && heat == boiler.activeHeat
                && passive == boiler.passiveHeat && engines == boiler.attachedEngines && size == tank.getTotalTankSize();
    }

    public void invalidate() {
        remaining = 0;
    }
}
