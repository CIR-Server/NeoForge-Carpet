package neoforge_carpet.mixin.scarpet;

import neoforge_carpet.script.access.EntityInterface;
import neoforge_carpet.script.access.PortalProcessorInterface;
import neoforge_carpet.script.EntityEventsGroup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PortalProcessor;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class Entity_scarpetEventsMixin implements EntityInterface
{
    //@Shadow public boolean removed;

    @Shadow private int portalCooldown;

    @Shadow public abstract boolean isRemoved();

    @Shadow private Vec3 position, deltaMovement;

    @Shadow @Nullable public PortalProcessor portalProcess;
    @Unique private boolean neoforgeCarpet$permanentVehicle;

    @Unique private EntityEventsGroup neoforgeCarpet$events;

    @Unique private Vec3 neoforgeCarpet$previousPosition;
    @Unique private Vec3 neoforgeCarpet$previousMotion;

    @Override
    public EntityEventsGroup getEventContainer()
    {
        if (neoforgeCarpet$events == null) {
            neoforgeCarpet$events = new EntityEventsGroup((Entity) (Object) this);
        }
        return neoforgeCarpet$events;
    }

    @Override
    @Nullable
    public EntityEventsGroup getEventContainerIfPresent() {
        return neoforgeCarpet$events;
    }

    @Override
    public boolean isPermanentVehicle()
    {
        return neoforgeCarpet$permanentVehicle;
    }

    @Override
    public void setPermanentVehicle(boolean permanent)
    {
        neoforgeCarpet$permanentVehicle = permanent;
    }

    @Override
    public int getPublicNetherPortalCooldown()
    {
        return portalCooldown;
    }

    @Override
    public void setPublicNetherPortalCooldown(int what)
    {
        portalCooldown = what;
    }

    @Override
    public int getPortalTimer()
    {
        return portalProcess == null ? 0 : portalProcess.getPortalTime();
    }

    @Override
    public void setPortalTimer(int amount)
    {
        if (portalProcess != null) {
            ((PortalProcessorInterface) portalProcess).setPortalTime(amount);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTickCall(CallbackInfo ci)
    {
        if (neoforgeCarpet$events != null) {
            neoforgeCarpet$events.onEvent(EntityEventsGroup.Event.ON_TICK);
        }
    }


    @Inject(method = "remove", at = @At("HEAD"))
    private void onRemove(CallbackInfo ci)
    {
        if (neoforgeCarpet$events != null && !isRemoved()) {
            neoforgeCarpet$events.onEvent(EntityEventsGroup.Event.ON_REMOVED);
        }
    }


    @Inject(method = "setPosRaw", at = @At("HEAD"))
    private void firstPos(CallbackInfo ci)
    {
        if (neoforgeCarpet$events != null) {
            neoforgeCarpet$previousPosition = position;
            neoforgeCarpet$previousMotion = deltaMovement;
        }
    }

    @Inject(method = "setPosRaw", at = @At("TAIL"))
    private void secondPos(CallbackInfo ci)
    {
        if (neoforgeCarpet$events != null && neoforgeCarpet$previousPosition != position) {
            neoforgeCarpet$events.onEvent(EntityEventsGroup.Event.ON_MOVE,
                    neoforgeCarpet$previousMotion, neoforgeCarpet$previousPosition, position);
        }
    }
}
