package neoforge_carpet.rules.scarpet;

import java.util.List;
import neoforge_carpet.rules.logging.ExplosionLogHelper.ExplosionAccess;
import neoforge_carpet.script.CarpetEventServer.Event;
import neoforge_carpet.script.EntityEventsGroup;
import neoforge_carpet.script.access.EntityInterface;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

public final class ScarpetRuleEvents {
    private ScarpetRuleEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScarpetRuleEvents::explosionStarting);
        NeoForge.EVENT_BUS.addListener(ScarpetRuleEvents::chunkLoaded);
        NeoForge.EVENT_BUS.addListener(ScarpetRuleEvents::chunkUnloaded);
    }

    private static void chunkLoaded(ChunkEvent.Load event) {
        boolean generated = event.isNewChunk();
        if (!(Event.CHUNK_LOADED.isNeeded() || generated && Event.CHUNK_GENERATED.isNeeded())
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        var pos = event.getChunk().getPos();
        var server = level.getServer();
        // The FULL chunk future completes after NeoForge posts Load. Scripts may access the chunk.
        server.tell(new TickTask(server.getTickCount(), () -> {
            if (server.getLevel(level.dimension()) != level) {
                return;
            }
            if (generated && Event.CHUNK_GENERATED.isNeeded()) {
                Event.CHUNK_GENERATED.onChunkEvent(level, pos, true);
            }
            if (Event.CHUNK_LOADED.isNeeded()) {
                Event.CHUNK_LOADED.onChunkEvent(level, pos, generated);
            }
        }));
    }

    private static void chunkUnloaded(ChunkEvent.Unload event) {
        if (Event.CHUNK_UNLOADED.isNeeded() && event.getLevel() instanceof ServerLevel level
                && level.getServer().isSameThread()) {
            Event.CHUNK_UNLOADED.onChunkEvent(level, event.getChunk().getPos(), false);
        }
    }

    // The amount at the armor step matches Carpet and can still be canceled by a script.
    public static boolean beforeDamage(LivingEntity target, DamageSource source, float amount) {
        var callbacks = ((EntityInterface) target).getEventContainerIfPresent();
        boolean takes = Event.PLAYER_TAKES_DAMAGE.isNeeded() && target instanceof ServerPlayer;
        boolean deals = Event.PLAYER_DEALS_DAMAGE.isNeeded() && source.getEntity() instanceof ServerPlayer;
        if ((!takes && !deals && callbacks == null) || !(target.level() instanceof ServerLevel level)
                || !level.getServer().isSameThread()) {
            return false;
        }
        if (callbacks != null) {
            callbacks.onEvent(EntityEventsGroup.Event.ON_DAMAGE, amount, source);
        }
        boolean canceled = takes && Event.PLAYER_TAKES_DAMAGE.onDamage(target, amount, source);
        return (deals && Event.PLAYER_DEALS_DAMAGE.onDamage(target, amount, source)) || canceled;
    }

    private static void explosionStarting(ExplosionEvent.Start event) {
        if (Event.EXPLOSION.isNeeded() && event.getLevel() instanceof ServerLevel level
                && level.getServer().isSameThread()) {
            var explosion = event.getExplosion();
            reportExplosion(Event.EXPLOSION, level, explosion, List.of(), List.of());
        }
    }

    public static void reportExplosionOutcome(ServerLevel level, Explosion explosion, List<Entity> affectedEntities) {
        List<BlockPos> affectedBlocks = explosion.interactsWithBlocks() ? explosion.getToBlow() : List.of();
        reportExplosion(Event.EXPLOSION_OUTCOME, level, explosion, affectedBlocks, affectedEntities);
    }

    private static void reportExplosion(Event event, ServerLevel level, Explosion explosion,
                                        List<BlockPos> affectedBlocks, List<Entity> affectedEntities) {
        var center = explosion.center();
        event.onExplosion(level, explosion.getDirectSourceEntity(), explosion::getIndirectSourceEntity,
                center.x, center.y, center.z, explosion.radius(),
                ((ExplosionAccess) explosion).neoforgeCarpet$createsFire(), affectedBlocks, affectedEntities,
                explosion.getBlockInteraction());
    }
}
