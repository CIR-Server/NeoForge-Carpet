package neoforge_carpet.script;

import neoforge_carpet.script.access.EntityInterface;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.neoforged.neoforge.event.entity.living.LivingSwapItemsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;

import static neoforge_carpet.script.CarpetEventServer.Event.*;

final class ScarpetPlayerEvents {
    private ScarpetPlayerEvents() {
    }

    static void register(IEventBus bus) {
        bus.addListener((LivingJumpEvent event) -> {
            if (PLAYER_JUMPS.isNeeded() && event.getEntity() instanceof ServerPlayer player) {
                PLAYER_JUMPS.onPlayerEvent(player);
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            var entity = event.getEntity();
            var callbacks = ((EntityInterface) entity).getEventContainerIfPresent();
            if (callbacks != null && entity.getServer() != null && entity.getServer().isSameThread()) {
                callbacks.onEvent(EntityEventsGroup.Event.ON_DEATH, event.getSource().getMsgId());
            }
            if (PLAYER_DIES.isNeeded() && entity instanceof ServerPlayer player) {
                PLAYER_DIES.onPlayerEvent(player);
            }
        });
        bus.addListener((PlayerRespawnEvent event) -> {
            if (PLAYER_RESPAWNS.isNeeded() && event.getEntity() instanceof ServerPlayer player) {
                PLAYER_RESPAWNS.onPlayerEvent(player);
            }
        });
        bus.addListener((AttackEntityEvent event) -> {
            if (PLAYER_ATTACKS_ENTITY.isNeeded() && event.getEntity() instanceof ServerPlayer player
                    && event.getTarget().isAttackable() && PLAYER_ATTACKS_ENTITY.onEntityHandAction(player, event.getTarget(), null)) {
                event.setCanceled(true);
            }
        });
        bus.addListener((EntityInteract event) -> {
            if (PLAYER_INTERACTS_WITH_ENTITY.isNeeded() && event.getEntity() instanceof ServerPlayer player
                    && PLAYER_INTERACTS_WITH_ENTITY.onEntityHandAction(player, event.getTarget(), event.getHand())) {
                event.setCancellationResult(InteractionResult.PASS);
                event.setCanceled(true);
            }
        });
        bus.addListener((RightClickBlock event) -> {
            if (PLAYER_RIGHT_CLICKS_BLOCK.isNeeded() && event.getEntity() instanceof ServerPlayer player
                    && PLAYER_RIGHT_CLICKS_BLOCK.onBlockHit(player, event.getHand(), event.getHitVec())) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        bus.addListener((RightClickItem event) -> {
            if (PLAYER_USES_ITEM.isNeeded() && event.getEntity() instanceof ServerPlayer player
                    && PLAYER_USES_ITEM.onItemAction(player, event.getHand(), event.getItemStack().copy())) {
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        bus.addListener((BreakEvent event) -> {
            if (PLAYER_BREAK_BLOCK.isNeeded() && event.getPlayer() instanceof ServerPlayer player
                    && PLAYER_BREAK_BLOCK.onBlockBroken(player, event.getPos(), event.getState())) {
                event.setCanceled(true);
            }
        });
        // Fired while the chat message is being submitted, before it reaches the player list.
        // getRawText() is the text the player sent, matching upstream's signedContent() argument.
        bus.addListener((ServerChatEvent event) -> {
            if (PLAYER_MESSAGE.isNeeded() && PLAYER_MESSAGE.onPlayerMessage(event.getPlayer(), event.getRawText())) {
                event.setCanceled(true);
            }
        });
        // NeoForge moved the item swap behind this event; it replaces upstream's packet hook.
        bus.addListener((LivingSwapItemsEvent.Hands event) -> {
            if (PLAYER_SWAPS_HANDS.isNeeded() && event.getEntity() instanceof ServerPlayer player
                    && PLAYER_SWAPS_HANDS.onPlayerEvent(player)) {
                event.setCanceled(true);
            }
        });
    }
}
