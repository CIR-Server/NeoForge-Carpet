package neoforge_carpet.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import neoforge_carpet.compat.CreateTrainPermissions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.trains.station.StationBlockEntity", remap = false)
abstract class CreateStationSchedulePermissionMixin {
    @WrapOperation(method = "tryDisassembleTrain", require = 0,
            at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/trains/entity/Train;disassemble(Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean neoforgeCarpet$checkScheduleBeforeDisassembly(@Coerce Object train, Direction direction, BlockPos pos,
                                                                Operation<Boolean> original,
                                                                @Local(argsOnly = true) ServerPlayer player) {
        return CreateTrainPermissions.allowsManualScheduleReturn(player, train) && original.call(train, direction, pos);
    }
}
