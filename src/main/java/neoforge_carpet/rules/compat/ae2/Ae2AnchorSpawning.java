package neoforge_carpet.rules.compat.ae2;

import neoforge_carpet.mixin.rules.spawn.ForcedTicketsAccess;
import neoforge_carpet.mixin.rules.spawn.TicketKeyAccess;
import neoforge_carpet.mixin.rules.spawn.TicketOwnerAccess;
import neoforge_carpet.script.access.ChunkTicketManagerInterface;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;

/** Read the live per-level ticket set. No chunk lookup, world scan or second ticket lifetime to maintain. */
public final class Ae2AnchorSpawning {
    // AE2 19.2.x SpatialAnchorBlockEntity uses a block-owned ticking ticket from ChunkLoadingService.
    private static final ResourceLocation CONTROLLER = ResourceLocation.fromNamespaceAndPath("ae2", "default");

    private Ae2AnchorSpawning() {}

    public static boolean blocked(ServerLevel level, long chunk) {
        if (!CarpetSettings.ae2SpatialAnchorNoSpawning.value() || !level.getServer().isSameThread()) return false;
        return anchorOnly(level, chunk);
    }

    // The AI and natural spawning paths must agree, including on the first tick after a
    // ticket is released. Never cache a negative result on a mob or across dimensions.
    private static boolean anchorOnly(ServerLevel level, long chunk) {
        var manager = level.getChunkSource().chunkMap.getDistanceManager();
        var forced = ((ForcedTicketsAccess) manager).carpet$forcedTickets().get(chunk);
        if (forced == null || forced.isEmpty() || !fromAnchor(forced.first())) return false;

        // The force-ticking subset alone does not include player tickets or /forceload.
        var tickets = ((ChunkTicketManagerInterface) manager).getTicketsByPosition().get(chunk);
        if (tickets == null || tickets.isEmpty()) return false;
        if (tickets.size() > 1) {
            for (Ticket<?> ticket : tickets) {
                if (ticket.getType() == TicketType.PLAYER || ticket.getType() == TicketType.FORCED) return false;
                // Ignore temporary UNKNOWN tickets created by a normal getChunk call.
                Object key = ((TicketKeyAccess) (Object) ticket).carpet$ticketKey();
                if ((ticket.isForceTicks() || key instanceof TicketOwnerAccess) && !fromAnchor(ticket)) return false;
            }
        }
        // A new player can be present before the view tickets are propagated. Their
        // simulation distance can also exceed view distance. Include Carpet players.
        var players = level.players();
        if (players.isEmpty()) return true;
        var settings = level.getServer().getPlayerList();
        int radius = Math.max(settings.getViewDistance(), settings.getSimulationDistance());
        int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
        for (int i = 0; i < players.size(); i++) {
            var player = players.get(i);
            var pos = player.chunkPosition();
            if (player.isRemoved() || Math.abs(pos.x - x) > radius || Math.abs(pos.z - z) > radius) continue;
            if (player.isSpectator() && !level.getGameRules().getBoolean(GameRules.RULE_SPECTATORSGENERATECHUNKS)) continue;
            if (player.isCreative() && !CarpetSettings.creativePlayersLoadChunks.value()) continue;
            return false;
        }
        return true;
    }

    private static boolean fromAnchor(Ticket<?> ticket) {
        Object key = ((TicketKeyAccess) (Object) ticket).carpet$ticketKey();
        return key instanceof TicketOwnerAccess owner && CONTROLLER.equals(owner.carpet$controllerId())
                && owner.carpet$owner() instanceof BlockPos;
    }
}
