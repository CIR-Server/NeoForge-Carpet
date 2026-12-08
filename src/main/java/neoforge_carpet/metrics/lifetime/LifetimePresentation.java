package neoforge_carpet.metrics.lifetime;

import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;

import java.util.Locale;
import java.util.Map;

public final class LifetimePresentation {
    private LifetimePresentation() {
    }

    static Component removal(CarpetLanguage language, LifetimeTracker.Removal reason) {
        if (reason == LifetimeTracker.Removal.CREEPER_EXPLOSION) {
            return language.text("lifetime.event.creeper")
                    .withStyle(style -> style.withColor(0xAAFF3C))
                    .append(language.text("lifetime.event.explosion")
                            .withStyle(style -> style.withColor(0xFF5555)));
        }
        return language.text("lifetime.cause." + lower(reason)).withStyle(style -> style.withColor(reason.color));
    }

    static Component source(CarpetLanguage language, SpawnSource reason) {
        return language.text("lifetime.source." + lower(reason)).withStyle(style -> style.withColor(reason.color));
    }

    static Component mobSpawn(CarpetLanguage language, MobSpawnType reason) {
        int color = switch (reason) {
            case NATURAL, CHUNK_GENERATION -> 0x88D986;
            case SPAWNER, TRIAL_SPAWNER -> 0x65B8EC;
            case BREEDING, BUCKET, SPAWN_EGG, DISPENSER -> 0xF2BC78;
            case COMMAND -> 0xB59BFF;
            default -> 0x90D6D4;
        };
        return language.text("lifetime.mob_spawn." + lower(reason)).withStyle(style -> style.withColor(color));
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static Component tabFooter(ServerLevel level, CarpetLanguage language) {
        var run = LifetimeTracker.forServer(level.getServer());
        if (run == null) {
            return language.text("lifetime.never_started");
        }
        var entries = run.byDimension.getOrDefault(level.dimension(), Map.of());
        long started = 0, ended = 0, open = 0;
        for (var stats : entries.values()) {
            started += stats.started;
            ended += stats.ended;
            open += stats.open;
        }
        var footer = language.text("lifetime.hud", started, ended, open);
        var items = entries.get(EntityType.ITEM);
        if (items != null) {
            items.removals.entrySet().stream().sorted(Map.Entry.<LifetimeTracker.Removal, Long>comparingByValue().reversed())
                    .limit(2)
                    .forEach(entry -> footer.append("  ·  ").append(removal(language, entry.getKey()))
                            .append(" ×" + entry.getValue()));
        }
        return footer;
    }
}
