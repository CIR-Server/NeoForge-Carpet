package neoforge_carpet.rules.compat;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * Removes Cataclysm invaders from the Apotheosis candidate registry while the
 * rule is on. Unlike cancelling EntityJoinLevelEvent, this lets boss spawners
 * pick another valid invader instead of failing after consuming the spawner.
 */
public final class ApothInvaderCataclysmRules {
    private static final Map<ResourceLocation, Object> REMOVED = new HashMap<>();

    private ApothInvaderCataclysmRules() {
    }

    public static void register() {
        CarpetSettings.apothInvaderCataclysmDisabled.onChange(
                ApothInvaderCataclysmRules::apply);
        NeoForge.EVENT_BUS.addListener(ApothInvaderCataclysmRules::onServerStarted);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        apply(CarpetSettings.apothInvaderCataclysmDisabled.value());
    }

    private static void apply(boolean disabled) {
        try {
            Class<?> registryClass = Class.forName("dev.shadowsoffire.apotheosis.mobs.registries.InvaderRegistry");
            Object registry = registryClass.getField("INSTANCE").get(null);
            Class<?> dynamicClass = Class.forName("dev.shadowsoffire.placebo.reload.DynamicRegistry");
            Field field = dynamicClass.getDeclaredField("registry");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<ResourceLocation, Object> entries = (Map<ResourceLocation, Object>) field.get(registry);
            if (disabled) {
                com.google.common.collect.BiMap<ResourceLocation, Object> filtered =
                        com.google.common.collect.HashBiMap.create(entries.size());
                for (Map.Entry<ResourceLocation, Object> entry : entries.entrySet()) {
                    if (isCataclysm(entry.getValue())) {
                        REMOVED.put(entry.getKey(), entry.getValue());
                    } else {
                        filtered.put(entry.getKey(), entry.getValue());
                    }
                }
                field.set(registry, filtered);
            } else {
                for (Map.Entry<ResourceLocation, Object> entry : REMOVED.entrySet()) {
                    entries.putIfAbsent(entry.getKey(), entry.getValue());
                }
                REMOVED.clear();
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            NeoForgeCarpet.LOGGER.warn("Failed to filter Cataclysm invaders from Apotheosis registry", exception);
        }
    }

    private static boolean isCataclysm(Object invader) {
        try {
            Method entity = invader.getClass().getMethod("entity");
            Object value = entity.invoke(invader);
            return value instanceof EntityType<?> type
                    && BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("cataclysm");
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
