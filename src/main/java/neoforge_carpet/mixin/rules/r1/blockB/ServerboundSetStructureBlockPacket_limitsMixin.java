// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
// Adaptation: the client-side limit is read through ClientRuleCache first, so a dedicated client
// follows the server value once structureBlockLimit is part of ClientRuleSync's rule set.
package neoforge_carpet.mixin.rules.r1.blockB;

import neoforge_carpet.network.ClientRuleCache;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ServerboundSetStructureBlockPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * structureBlockLimit: lets the structure block GUI send offsets/sizes above vanilla's 48.
 *
 * <p>Vanilla writes offset/size as single bytes and clamps them to ±48 / 0..48 on both sides, so
 * the larger rule value has to travel in six extra {@code int}s appended to the packet. The
 * constructor re-reads them (when present) and clamps to the rule, the write appends them while the
 * effective limit differs from vanilla's 48. Both sides need this mod and the same limit: the extra
 * bytes are only appended by our client half.</p>
 */
@Mixin(ServerboundSetStructureBlockPacket.class)
public abstract class ServerboundSetStructureBlockPacket_limitsMixin {
    @Mutable
    @Final
    @Shadow
    private BlockPos offset;

    @Mutable
    @Final
    @Shadow
    private Vec3i size;

    @Inject(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V", at = @At("TAIL"))
    private void neoforgeCarpet$readLimitExtension(FriendlyByteBuf buf, CallbackInfo ci) {
        if (buf.readableBytes() != 6 * Integer.BYTES) {
            // Vanilla packet (or another mod's trailing data): keep the byte-clamped values.
            return;
        }
        int limit = CarpetSettings.structureBlockLimit.value();
        this.offset = new BlockPos(
                Mth.clamp(buf.readInt(), -limit, limit),
                Mth.clamp(buf.readInt(), -limit, limit),
                Mth.clamp(buf.readInt(), -limit, limit));
        this.size = new Vec3i(
                Mth.clamp(buf.readInt(), 0, limit),
                Mth.clamp(buf.readInt(), 0, limit),
                Mth.clamp(buf.readInt(), 0, limit));
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void neoforgeCarpet$writeLimitExtension(FriendlyByteBuf buf, CallbackInfo ci) {
        int limit = ClientRuleCache.integer("structureBlockLimit", CarpetSettings.structureBlockLimit.value());
        if (limit == StructureBlockEntity.MAX_SIZE_PER_AXIS) {
            return;
        }
        buf.writeInt(this.offset.getX());
        buf.writeInt(this.offset.getY());
        buf.writeInt(this.offset.getZ());
        buf.writeInt(this.size.getX());
        buf.writeInt(this.size.getY());
        buf.writeInt(this.size.getZ());
    }
}
