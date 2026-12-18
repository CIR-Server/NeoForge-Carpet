package neoforge_carpet.rules.boss;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import neoforge_carpet.api.InfernalBossLink;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class ModdedBossBars {
    private static final Set<LivingEntity> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());

    private ModdedBossBars() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ModdedBossBars::join);
        NeoForge.EVENT_BUS.addListener(ModdedBossBars::leave);
        NeoForge.EVENT_BUS.addListener(ModdedBossBars::tick);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> TRACKED.clear());
    }

    private static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity mob)
                || BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")
                || BossTypes.bars(mob).isEmpty()) return;
        TRACKED.add(mob);
        bind(mob);
    }

    private static void leave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof LivingEntity mob) TRACKED.remove(mob);
    }

    private static void tick(ServerTickEvent.Post event) {
        // Catch late modifiers, newly created bars and rule changes without scanning worlds.
        if (event.getServer().getTickCount() % 10 == 0 && !TRACKED.isEmpty()) TRACKED.forEach(ModdedBossBars::bind);
    }

    private static void bind(LivingEntity mob) {
        for (var field : BossTypes.bars(mob)) {
            try {
                if (field.get(mob) instanceof ServerBossEvent bar) {
                    ((InfernalBossLink) bar).neoforgeCarpet$bindInfernalBoss(mob);
                }
            } catch (IllegalAccessException ignored) {
                // A third-party bar may be inaccessible. Leave its normal rendering alone.
            }
        }
    }
}
