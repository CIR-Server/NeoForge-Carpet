package neoforge_carpet.metrics.lifetime;

import neoforge_carpet.mixin.rules.lifetime.LifetimeEntitySelectorAccess;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

final class LifetimeFilters {
    private static final int ALL_MATCHES = Integer.MAX_VALUE;
    private Entry global;
    private final Map<EntityType<?>, Entry> typed = new HashMap<>();

    boolean allows(Entity entity) {
        Entry entry = typed.get(entity.getType());
        return (global == null || global.matches(entity)) && (entry == null || entry.matches(entity));
    }

    void set(EntityType<?> type, Entry entry) {
        if (type == null) {
            global = entry;
        } else if (entry == null) {
            typed.remove(type);
        } else {
            typed.put(type, entry);
        }
    }

    Entry get(EntityType<?> type) {
        return type == null ? global : typed.get(type);
    }

    Map<EntityType<?>, Entry> typed() {
        return Map.copyOf(typed);
    }

    static Entry compile(CommandSourceStack source, EntitySelector selector, String text) {
        // A stream of newly joined entities has no meaningful nearest or limited result set.
        if (!selector.usesSelector() || !selector.includesEntities() || selector.isSelfSelector()
                || selector.getMaxResults() != ALL_MATCHES) {
            return null;
        }
        var access = (LifetimeEntitySelectorAccess) selector;
        var level = source.getLevel();
        var origin = access.neoforgeCarpet$selectorPosition().apply(source.getPosition());
        var type = access.neoforgeCarpet$selectorType();
        var predicate = access.neoforgeCarpet$selectorPredicate(origin, access.neoforgeCarpet$absoluteBounds(origin),
                level.enabledFeatures());
        return new Entry(text, selector.isWorldLimited() ? level.dimension() : null,
                entity -> type.tryCast(entity) != null && predicate.test(entity));
    }

    record Entry(String text, ResourceKey<Level> dimension, Predicate<Entity> predicate) {
        boolean matches(Entity entity) {
            return (dimension == null || dimension.equals(entity.level().dimension())) && predicate.test(entity);
        }
    }
}
