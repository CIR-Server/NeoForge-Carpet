package neoforge_carpet.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import neoforge_carpet.player.FakePlayerNetHandler;
import neoforge_carpet.player.CarpetPlayer;

import java.util.Optional;

@Mixin(PlayerList.class)
public abstract class PlayerListFakePlayersMixin
{
    @Inject(method = "load", at = @At("RETURN"))
    private void neoforgeCarpet$afterPlayerLoad(ServerPlayer player, CallbackInfoReturnable<Optional<CompoundTag>> result) {
        if (player instanceof CarpetPlayer fake) {
            fake.restoreStartingPosition(result.getReturnValue().isPresent());
        }
    }

    @Redirect(method = "placeNewPlayer", at = @At(value = "NEW", target = "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/network/Connection;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/network/CommonListenerCookie;)Lnet/minecraft/server/network/ServerGamePacketListenerImpl;"))
    private ServerGamePacketListenerImpl replaceNetworkHandler(MinecraftServer server, Connection clientConnection, ServerPlayer playerIn, CommonListenerCookie cookie)
    {
        if (playerIn instanceof CarpetPlayer fake)
        {
            return new FakePlayerNetHandler(server, clientConnection, fake, cookie);
        }
        else
        {
            return new ServerGamePacketListenerImpl(server, clientConnection, playerIn, cookie);
        }
    }

    @Redirect(method = "respawn", at = @At(value = "NEW", target = "(Lnet/minecraft/server/MinecraftServer;Lnet/minecraft/server/level/ServerLevel;Lcom/mojang/authlib/GameProfile;Lnet/minecraft/server/level/ClientInformation;)Lnet/minecraft/server/level/ServerPlayer;"))
    public ServerPlayer makePlayerForRespawn(MinecraftServer minecraftServer, ServerLevel serverLevel, GameProfile gameProfile, ClientInformation cli, ServerPlayer serverPlayer, boolean i)
    {
        if (serverPlayer instanceof CarpetPlayer fake) {
            return CarpetPlayer.respawnFake(serverLevel, gameProfile, cli, fake);
        }
        return new ServerPlayer(minecraftServer, serverLevel, gameProfile, cli);
    }
}
