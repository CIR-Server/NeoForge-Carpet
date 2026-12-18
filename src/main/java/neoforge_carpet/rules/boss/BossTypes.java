package neoforge_carpet.rules.boss;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.Tags;

/** Resolve inherited boss bars once per modded class, including custom ServerBossEvent subclasses. */
public final class BossTypes {
    private static final ClassValue<List<Field>> BARS = new ClassValue<>() {
        @Override
        protected List<Field> computeValue(Class<?> type) {
            List<Field> result = new ArrayList<>();
            for (Class<?> owner = type; owner != null && owner != LivingEntity.class; owner = owner.getSuperclass()) {
                Field[] fields;
                try {
                    fields = owner.getDeclaredFields();
                } catch (LinkageError | SecurityException ignored) {
                    // Optional types referenced by a third-party class may be absent on dedicated servers.
                    continue;
                }
                for (Field field : fields) {
                    if (!Modifier.isStatic(field.getModifiers()) && ServerBossEvent.class.isAssignableFrom(field.getType())
                            && field.trySetAccessible()) {
                        result.add(field);
                    }
                }
            }
            return List.copyOf(result);
        }
    };

    private BossTypes() {}

    public static boolean isBoss(LivingEntity entity) {
        var type = entity.getType();
        if (type == EntityType.WITHER || type == EntityType.ENDER_DRAGON) {
            return true;
        }
        return !BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft")
                && (type.is(Tags.EntityTypes.BOSSES) || !BARS.get(entity.getClass()).isEmpty());
    }

    static List<Field> bars(LivingEntity entity) {
        return BARS.get(entity.getClass());
    }
}
