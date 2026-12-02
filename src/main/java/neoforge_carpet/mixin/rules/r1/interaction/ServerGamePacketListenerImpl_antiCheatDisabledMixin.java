// Ported from Carpet: NeoForged 1.0.8 (MIT); behaviour matches Fabric Carpet 1.4.147.
package neoforge_carpet.mixin.rules.r1.interaction;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * antiCheatDisabled: trust the client's movement a little more - no rubberbanding after a lag
 * spike and no "flying is not enabled" kick. Rule off keeps the vanilla counters and checks.
 *
 * <p>The two wrap operations weaken, not remove, the vanilla guards: the per-tick
 * {@code aboveGroundTickCount} decay still stops at 70, so a player who keeps pretending to fly
 * is still kicked eventually. {@code handleMovePlayer} contains two
 * {@code isChangingDimension} calls in 1.21.1; both are wrapped, matching upstream.</p>
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerImpl_antiCheatDisabledMixin extends ServerCommonPacketListenerImpl {
    @Shadow
    private int aboveGroundTickCount;

    @Shadow
    private int aboveGroundVehicleTickCount;

    public ServerGamePacketListenerImpl_antiCheatDisabledMixin(final MinecraftServer minecraftServer,
                                                               final Connection connection,
                                                               CommonListenerCookie cookie) {
        super(minecraftServer, connection, cookie);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void restrictFloatingBits(CallbackInfo ci) {
        if (CarpetSettings.antiCheatDisabled.value()) {
            if (aboveGroundTickCount > 70) {
                aboveGroundTickCount--;
            }
            if (aboveGroundVehicleTickCount > 70) {
                aboveGroundVehicleTickCount--;
            }
        }
    }

    @WrapOperation(method = "handleMoveVehicle", at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;isSingleplayerOwner()Z"
    ))
    private boolean isServerTrusting(ServerGamePacketListenerImpl instance, Operation<Boolean> original) {
        return original.call(instance) || CarpetSettings.antiCheatDisabled.value();
    }

    @WrapOperation(method = "handleMovePlayer", require = 0, // don't crash with mods that rewrite movement
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;isChangingDimension()Z"
            ))
    private boolean relaxMoveRestrictions(ServerPlayer serverPlayer, Operation<Boolean> original) {
        return CarpetSettings.antiCheatDisabled.value() || original.call(serverPlayer);
    }
}
