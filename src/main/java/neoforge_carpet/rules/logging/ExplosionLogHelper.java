package neoforge_carpet.rules.logging;

import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import neoforge_carpet.metrics.MetricsHud;
import neoforge_carpet.metrics.MetricsHud.Kind;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.MinecartTNT;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ExplosionEvent;

// Adapted from Carpet: NeoForged 1.0.8's ExplosionLogHelper (MIT).
public final class ExplosionLogHelper {
    private static int lastServerTick = Integer.MIN_VALUE;
    private static int explosionsThisTick;

    private final Object2IntLinkedOpenHashMap<EntityImpact> impacts;
    private boolean tnt;

    public ExplosionLogHelper(boolean detailed) {
        impacts = detailed ? new Object2IntLinkedOpenHashMap<>() : null;
    }

    public boolean recordsImpacts() {
        return impacts != null;
    }

    public void onEntityImpacted(Entity entity, Vec3 impulse) {
        impacts.addTo(new EntityImpact(entity.position(), entity.getType(), impulse), 1);
    }

    public void onExplosionDone(ServerLevel level, Explosion explosion, boolean fire) {
        boolean affectsBlocks = explosion.interactsWithBlocks() && !explosion.getToBlow().isEmpty();
        publish(level, explosion, fire, affectsBlocks, null);
    }

    public static void onDetonate(ExplosionEvent.Detonate event) {
        boolean logExplosions = MetricsHud.isActive(Kind.EXPLOSIONS);
        boolean logTnt = MetricsHud.isActive(Kind.TNT);
        if ((!logExplosions && !logTnt) || !(event.getLevel() instanceof ServerLevel level)
                || !level.getServer().isSameThread()) {
            return;
        }
        Explosion explosion = event.getExplosion();
        Entity source = explosion.getDirectSourceEntity();
        boolean tnt = isDelayedTnt(source);
        if (logTnt && tnt && source instanceof TNTLogHelper.TrackedTnt primed) {
            primed.neoforgeCarpet$logDetonation();
        }
        if (!logExplosions) {
            return;
        }
        var access = (ExplosionAccess) explosion;
        var nativeLog = access.neoforgeCarpet$nativeLog();
        if (nativeLog != null) {
            nativeLog.tnt = tnt;
            return;
        }
        // A custom explosion can post Detonate and handle entities and terrain itself.
        var modLog = new ExplosionLogHelper(false);
        modLog.tnt = tnt;
        modLog.publish(level, explosion, access.neoforgeCarpet$createsFire(), false, event);
    }

    private static boolean isDelayedTnt(Entity source) {
        // Detonate is the proof of an explosion. These sources also have a known fuse.
        return (source instanceof PrimedTnt || (source instanceof MinecartTNT cart && cart.isPrimed()))
                && BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).getPath().contains("tnt");
    }

    private void publish(ServerLevel level, Explosion explosion, boolean fire, boolean affectsBlocks,
                         ExplosionEvent.Detonate event) {
        if (!MetricsHud.isActive(Kind.EXPLOSIONS)) {
            return;
        }
        int tick = level.getServer().getTickCount();
        boolean newTick = lastServerTick != tick;
        if (newTick) {
            lastServerTick = tick;
            explosionsThisTick = 0;
        }
        int number = ++explosionsThisTick;
        MetricsHud.log(Kind.EXPLOSIONS, option -> {
            List<Component> messages = new ArrayList<>();
            if (newTick) {
                messages.add(Component.literal("Tick: ").append(Component.literal(Long.toString(level.getGameTime()))
                        .withStyle(ChatFormatting.DARK_PURPLE)));
            }

            Vec3 center = explosion.center();
            MutableComponent summary = Component.literal("#" + number).withStyle(ChatFormatting.DARK_PURPLE)
                    .append(Component.literal(" → ").withStyle(ChatFormatting.GRAY))
                    .append(LogFormat.shortCoords(ChatFormatting.YELLOW, center.x, center.y, center.z))
                    .append(Component.literal(" " + level.dimension().location()).withStyle(ChatFormatting.GRAY));
            if (tnt) {
                summary.append(Component.literal(" TNT").withStyle(ChatFormatting.RED));
            }
            if (event != null) {
                summary.append(Component.literal(" (mod detonation, " + explosion.getBlockInteraction() + ")")
                        .withStyle(ChatFormatting.GRAY));
            } else if (option.equals("brief")) {
                summary.append(Component.literal(affectsBlocks ? " (affects blocks)" : " (doesn't affect blocks)")
                        .withStyle(ChatFormatting.GRAY));
            }
            messages.add(summary);
            if (option.equals("full")) {
                if (event == null) {
                    messages.add(Component.literal("  Affects blocks: " + affectsBlocks));
                } else {
                    messages.add(Component.literal("  Block candidates reported by the event: "
                            + event.getAffectedBlocks().size()));
                }
                messages.add(Component.literal("  Creates fire: " + fire));
                messages.add(Component.literal("  Power: " + explosion.radius()));
                messages.add(Component.literal("  Block interaction: " + explosion.getBlockInteraction()));
                Entity source = explosion.getDirectSourceEntity();
                if (source != null) {
                    messages.add(Component.literal("  Source: " + BuiltInRegistries.ENTITY_TYPE.getKey(source.getType())));
                }
                if (event == null) {
                    appendImpacts(messages);
                } else {
                    messages.add(Component.literal("  Entity candidates reported by the event: "
                            + event.getAffectedEntities().size()));
                }
            }
            return messages.toArray(Component[]::new);
        });
    }

    private void appendImpacts(List<Component> messages) {
        if (impacts == null || impacts.isEmpty()) {
            messages.add(Component.literal("  Affected entities: none"));
            return;
        }
        messages.add(Component.literal("  Affected entities:"));
        impacts.object2IntEntrySet().fastForEach(entry -> {
            EntityImpact hit = entry.getKey();
            int count = entry.getIntValue();
            MutableComponent line = Component.literal("  - " + BuiltInRegistries.ENTITY_TYPE.getKey(hit.type))
                    .append(LogFormat.shortCoords(ChatFormatting.YELLOW, hit.position.x, hit.position.y, hit.position.z))
                    .append(Component.literal(" Δv"))
                    .append(LogFormat.shortCoords(ChatFormatting.DARK_PURPLE, hit.impulse.x, hit.impulse.y, hit.impulse.z));
            if (count > 1) {
                line.append(Component.literal(" ×" + count).withStyle(ChatFormatting.GRAY));
            }
            messages.add(line);
        });
    }

    static void clear() {
        lastServerTick = Integer.MIN_VALUE;
        explosionsThisTick = 0;
    }

    private record EntityImpact(Vec3 position, EntityType<?> type, Vec3 impulse) {
    }

    public interface ExplosionAccess {
        ExplosionLogHelper neoforgeCarpet$nativeLog();

        boolean neoforgeCarpet$createsFire();
    }
}
