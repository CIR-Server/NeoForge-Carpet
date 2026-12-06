package neoforge_carpet.mixin.rules.commands;

import java.util.function.Predicate;
import neoforge_carpet.command.ServerOwner;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.BanIpCommands;
import net.minecraft.server.commands.BanListCommands;
import net.minecraft.server.commands.BanPlayerCommands;
import net.minecraft.server.commands.KickCommand;
import net.minecraft.server.commands.PardonCommand;
import net.minecraft.server.commands.PardonIpCommand;
import net.minecraft.server.commands.WhitelistCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({KickCommand.class, BanPlayerCommands.class, BanIpCommands.class, BanListCommands.class,
        PardonCommand.class, PardonIpCommand.class, WhitelistCommand.class})
abstract class ServerAdministration_permissionMixin {
    @ModifyArg(method = "register", at = @At(value = "INVOKE",
            target = "Lcom/mojang/brigadier/builder/LiteralArgumentBuilder;requires"
                    + "(Ljava/util/function/Predicate;)Lcom/mojang/brigadier/builder/ArgumentBuilder;"),
            index = 0)
    private static Predicate<CommandSourceStack> carpet$allowServerOwner(Predicate<CommandSourceStack> vanilla) {
        return vanilla.or(ServerOwner::canManage);
    }
}
