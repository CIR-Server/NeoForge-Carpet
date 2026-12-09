package neoforge_carpet.rules.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.lang.reflect.Method;
import java.util.function.BiFunction;

/**
 * CarryOn integration: spectators cannot pick up entities/blocks, and switching
 * to spectator drops a carried entity in front of the player or at their feet.
 */
public final class CarryOnSpectatorRules {
    private CarryOnSpectatorRules() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CarryOnSpectatorRules::onGameModeChange);
    }

    private static void onGameModeChange(PlayerEvent.PlayerChangeGameModeEvent event) {
        if (event.isCanceled()
                || event.getNewGameMode() != GameType.SPECTATOR
                || !(event.getEntity() instanceof ServerPlayer player)
                || !neoforge_carpet.settings.CarpetSettings.carryOnSpectatorNoCarry.value()
                || !ModList.get().isLoaded("carryon")) {
            return;
        }
        try {
            Class<?> manager = Class.forName("tschipp.carryon.common.carry.CarryOnDataManager");
            Object data = manager.getMethod("getCarryData", net.minecraft.world.entity.player.Player.class)
                    .invoke(null, player);
            Class<?> dataClass = data.getClass();
            Class<?> carryType = Class.forName(
                    "tschipp.carryon.common.carry.CarryOnData$CarryType");
            Method isCarrying = dataClass.getMethod("isCarrying", carryType);
            boolean carryingEntity = (boolean) isCarrying.invoke(data,
                    Enum.valueOf((Class<? extends Enum>) carryType, "ENTITY"));
            boolean carryingPlayer = (boolean) isCarrying.invoke(data,
                    Enum.valueOf((Class<? extends Enum>) carryType, "PLAYER"));
            boolean carryingBlock = (boolean) isCarrying.invoke(data,
                    Enum.valueOf((Class<? extends Enum>) carryType, "BLOCK"));
            if (!carryingEntity && !carryingPlayer && !carryingBlock) {
                return;
            }

            Class<?> placement = Class.forName("tschipp.carryon.common.carry.PlacementHandler");
            boolean placed = false;
            if (carryingBlock) {
                BiFunction<BlockPos, BlockState, Boolean> allowBlock = (position, state) -> true;
                placed = (boolean) placement
                        .getMethod("tryPlaceBlock", ServerPlayer.class, BlockPos.class, net.minecraft.core.Direction.class,
                                BiFunction.class)
                        .invoke(null, player, player.blockPosition(), player.getDirection(), allowBlock);
            } else {
                BiFunction<Vec3, Entity, Boolean> allow = (position, entity) -> true;
                placed = (boolean) placement
                        .getMethod("tryPlaceEntity", ServerPlayer.class, BlockPos.class,
                                net.minecraft.core.Direction.class, BiFunction.class)
                        .invoke(null, player, player.blockPosition(), player.getDirection(), allow);
            }
            if (!placed) {
                placement.getMethod("placeCarried", ServerPlayer.class).invoke(null, player);
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) {
            // CarryOn API changes must not break the game-mode switch.
        }
    }
}
