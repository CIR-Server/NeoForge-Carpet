// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.worldA;

import neoforge_carpet.rules.r1.R1WorldRules;
import neoforge_carpet.settings.CarpetSettings;

import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.level.border.BorderChangeListener;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * tickSyncedWorldBorders: world border lerps advance with game ticks instead of wall-clock time.
 *
 * <p>Upstream swaps the border's {@code BorderExtent} for a {@code TickSyncedBorderExtent}
 * (requires an access transformer for the package-private {@code WorldBorder$BorderExtent}/
 * {@code $StaticBorderExtent}; this port has neither by default). The observable behaviour is
 * reproduced here without touching those types: the vanilla extent is still created, and while
 * this border is in a tick-synced lerp the border reports size/edges/collision shape from the tick
 * progress, ends the lerp when the tick budget is used up, and re-notifies listeners every 20
 * ticks using the current TPS estimate so clients (which keep lerping in real time) track the
 * server.</p>
 *
 * <p>Rule off: every injection is a no-op and vanilla wall-clock behaviour is untouched.</p>
 */
@Mixin(WorldBorder.class)
public abstract class WorldBorder_tickSyncedWorldBorderMixin {

    @Shadow
    protected abstract List<BorderChangeListener> getListeners();

    @Unique
    private boolean carpet$tickSynced;
    @Unique
    private double carpet$tickSyncFrom;
    @Unique
    private double carpet$tickSyncTo;
    @Unique
    private long carpet$tickSyncDuration;
    @Unique
    private int carpet$tickSyncTicks;

    @Inject(method = "lerpSizeBetween", at = @At("HEAD"))
    private void neoforgeCarpet$startTickSyncedLerp(double from, double to, long duration, CallbackInfo ci) {
        if (CarpetSettings.tickSyncedWorldBorders.value() && from != to) {
            this.carpet$tickSyncFrom = from;
            this.carpet$tickSyncTo = to;
            this.carpet$tickSyncDuration = duration;
            this.carpet$tickSyncTicks = 0;
            this.carpet$tickSynced = true;
        } else {
            this.carpet$tickSynced = false;
        }
    }

    @Inject(method = "setSize", at = @At("HEAD"))
    private void neoforgeCarpet$clearTickSyncedLerp(double size, CallbackInfo ci) {
        this.carpet$tickSynced = false;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void neoforgeCarpet$advanceTickSyncedLerp(CallbackInfo ci) {
        if (!this.carpet$tickSynced) {
            return;
        }
        this.carpet$tickSyncTicks++;
        double tickDuration = this.carpet$tickSyncDuration / 50.0D;
        if (this.carpet$tickSyncTicks >= tickDuration) {
            // Same end state as vanilla's MovingBorderExtent#update: a static extent at the target
            // size. Upstream swaps extents directly; setSize is the public equivalent.
            this.carpet$tickSynced = false;
            ((WorldBorder) (Object) this).setSize(this.carpet$tickSyncTo);
            return;
        }
        if (this.carpet$tickSyncTicks % 20 == 0) {
            // The client lerps in real time; replaying the lerp with the current TPS estimate keeps
            // it in sync while the server's tick rate differs from 20. Delegating listeners are
            // skipped like upstream does: they would re-issue the lerp on other dimensions' borders.
            for (BorderChangeListener listener : this.getListeners()) {
                if (!(listener instanceof BorderChangeListener.DelegateBorderChangeListener)) {
                    listener.onBorderSizeLerping((WorldBorder) (Object) this,
                            this.carpet$tickSyncFrom, this.carpet$tickSyncTo, this.carpet$tickSyncDuration);
                }
            }
        }
    }

    @Inject(method = "getSize", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedSize(CallbackInfoReturnable<Double> cir) {
        if (!this.carpet$tickSynced) {
            return;
        }
        double tickDuration = this.carpet$tickSyncDuration / 50.0D;
        double progress = tickDuration <= 0.0D ? 1.0D : this.carpet$tickSyncTicks / tickDuration;
        cir.setReturnValue(progress < 1.0D
                ? Mth.lerp(progress, this.carpet$tickSyncFrom, this.carpet$tickSyncTo)
                : this.carpet$tickSyncTo);
    }

    @Inject(method = "getMinX", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedMinX(CallbackInfoReturnable<Double> cir) {
        if (this.carpet$tickSynced) {
            cir.setReturnValue(neoforgeCarpet$clampedCenterMin(((WorldBorder) (Object) this).getCenterX()));
        }
    }

    @Inject(method = "getMaxX", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedMaxX(CallbackInfoReturnable<Double> cir) {
        if (this.carpet$tickSynced) {
            cir.setReturnValue(neoforgeCarpet$clampedCenterMax(((WorldBorder) (Object) this).getCenterX()));
        }
    }

    @Inject(method = "getMinZ", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedMinZ(CallbackInfoReturnable<Double> cir) {
        if (this.carpet$tickSynced) {
            cir.setReturnValue(neoforgeCarpet$clampedCenterMin(((WorldBorder) (Object) this).getCenterZ()));
        }
    }

    @Inject(method = "getMaxZ", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedMaxZ(CallbackInfoReturnable<Double> cir) {
        if (this.carpet$tickSynced) {
            cir.setReturnValue(neoforgeCarpet$clampedCenterMax(((WorldBorder) (Object) this).getCenterZ()));
        }
    }

    @Inject(method = "getLerpRemainingTime", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedRemainingTime(CallbackInfoReturnable<Long> cir) {
        if (!this.carpet$tickSynced) {
            return;
        }
        double remainingTicks = this.carpet$tickSyncDuration / 50.0D - this.carpet$tickSyncTicks;
        if (remainingTicks <= 0.0D) {
            cir.setReturnValue(0L);
            return;
        }
        double tps = 1000.0D / Math.max(R1WorldRules.millisecondsPerTick(), 1.0D);
        cir.setReturnValue((long) (remainingTicks / tps * 1000.0D));
    }

    @Inject(method = "getCollisionShape", at = @At("RETURN"), cancellable = true)
    private void neoforgeCarpet$tickSyncedCollisionShape(CallbackInfoReturnable<VoxelShape> cir) {
        if (!this.carpet$tickSynced) {
            return;
        }
        WorldBorder border = (WorldBorder) (Object) this;
        cir.setReturnValue(Shapes.join(
                Shapes.INFINITY,
                Shapes.box(
                        Math.floor(border.getMinX()), Double.NEGATIVE_INFINITY, Math.floor(border.getMinZ()),
                        Math.ceil(border.getMaxX()), Double.POSITIVE_INFINITY, Math.ceil(border.getMaxZ())),
                BooleanOp.ONLY_FIRST));
    }

    @Unique
    private double neoforgeCarpet$clampedCenterMin(double center) {
        WorldBorder border = (WorldBorder) (Object) this;
        double maxSize = border.getAbsoluteMaxSize();
        return Mth.clamp(center - border.getSize() / 2.0D, -maxSize, maxSize);
    }

    @Unique
    private double neoforgeCarpet$clampedCenterMax(double center) {
        WorldBorder border = (WorldBorder) (Object) this;
        double maxSize = border.getAbsoluteMaxSize();
        return Mth.clamp(center + border.getSize() / 2.0D, -maxSize, maxSize);
    }
}
