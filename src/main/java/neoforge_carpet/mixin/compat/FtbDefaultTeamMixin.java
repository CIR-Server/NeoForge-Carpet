package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.UUID;
import neoforge_carpet.command.FtbTeamCommands;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbteams.data.PartyTeam", remap = false)
abstract class FtbDefaultTeamMixin {
    // FTB's force-add broadcasts from PartyTeam.join even for a silent command source.
    @WrapWithCondition(method = "join(Lnet/minecraft/server/level/ServerPlayer;Lcom/mojang/authlib/GameProfile;)I",
            require = 0, at = @At(value = "INVOKE",
            target = "Ldev/ftb/mods/ftbteams/data/PartyTeam;sendMessage(Ljava/util/UUID;Lnet/minecraft/network/chat/Component;)V"))
    private boolean neoforgeCarpet$announceJoin(@Coerce Object party, UUID except, Component message) {
        return !FtbTeamCommands.isSilentPartyJoin(party);
    }
}
