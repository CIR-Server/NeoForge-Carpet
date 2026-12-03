// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Independent from rules.easy.PrimedTntMixin: this file carries only the mergeTNT half of
// upstream's PrimedTntMixin so the easy-area mixin (TNT angle / primer momentum) stays untouched.
package neoforge_carpet.mixin.rules.r1.blockB;

import neoforge_carpet.api.TntMergeAccess;

import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * mergeTNT: stationary primed TNT standing in exactly the same spot with the same fuse merges into
 * a single entity, which then detonates once per merged TNT.
 *
 * <p>Injection points were verified against the 1.21.1 {@code PrimedTnt#tick} bytecode: the second
 * {@code setDeltaMovement(Vec3)} call (after ground damping) and the single {@code setFuse(I)} call.
 * The extra explosions reuse upstream's position offset ({@code bbHeight / 16}).</p>
 */
@Mixin(PrimedTnt.class)
public abstract class PrimedTntMergeMixin extends Entity implements TntMergeAccess {
    private boolean neoforgeCarpet$mergeable;
    private int neoforgeCarpet$mergedCount = 1;

    protected PrimedTntMergeMixin(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    @Shadow
    public abstract int getFuse();
    // Runs before tick() applies the on-ground damping: the same point upstream uses.
    @Inject(method = "tick", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/PrimedTnt;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V",
            ordinal = 1
    ))
    private void neoforgeCarpet$mergeStationaryTnt(CallbackInfo ci) {
        if (this.getType() != EntityType.TNT || !CarpetSettings.mergeTNT.value()
                || this.level().isClientSide || !this.neoforgeCarpet$mergeable) {
            return;
        }
        Vec3 velocity = this.getDeltaMovement();
        if (velocity.x != 0.0D || velocity.y != 0.0D || velocity.z != 0.0D) {
            return;
        }
        for (Entity entity : this.level().getEntities(this, this.getBoundingBox())) {
            if (!(entity instanceof PrimedTnt other) || other.getType() != EntityType.TNT || other.isRemoved()) {
                continue;
            }
            Vec3 otherVelocity = other.getDeltaMovement();
            if (otherVelocity.x == 0.0D && otherVelocity.y == 0.0D && otherVelocity.z == 0.0D
                    && this.getX() == other.getX() && this.getY() == other.getY() && this.getZ() == other.getZ()
                    && this.getFuse() == other.getFuse()) {
                this.neoforgeCarpet$mergedCount += ((TntMergeAccess) other).neoforgeCarpet$mergedCount();
                other.discard();
            }
        }
    }

    // Runs before tick() lowers the fuse: marks this TNT as having had a chance to move.
    @Inject(method = "tick", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/PrimedTnt;setFuse(I)V"
    ))
    private void neoforgeCarpet$markMergeable(CallbackInfo ci) {
        Vec3 velocity = this.getDeltaMovement();
        if (this.getType() == EntityType.TNT && !this.level().isClientSide
                && (velocity.x != 0.0D || velocity.y != 0.0D || velocity.z != 0.0D)) {
            this.neoforgeCarpet$mergeable = true;
        }
    }

    @Inject(method = "explode", at = @At("HEAD"))
    private void neoforgeCarpet$detonateMergedTnt(CallbackInfo ci) {
        for (int i = 1; i < this.neoforgeCarpet$mergedCount; i++) {
            this.level().explode(this, this.getX(), this.getY() + (double) (this.getBbHeight() / 16.0F),
                    this.getZ(), 4.0F, Level.ExplosionInteraction.TNT);
        }
    }

    @Override
    public int neoforgeCarpet$mergedCount() {
        return this.neoforgeCarpet$mergedCount;
    }
}
