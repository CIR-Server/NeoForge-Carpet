package neoforge_carpet.config;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

/** A mod ID enables boss detection, never its entire entity registry. */
public final class BossExperienceConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> MODS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ENTITIES;

    static {
        var builder = new ModConfigSpec.Builder();
        MODS = builder.comment("Detect bosses from these mods using c:bosses or a ServerBossEvent field.",
                        "Only the wither and Ender Dragon are detected as vanilla bosses.")
                .defineListAllowEmpty("bossMods", List.of("minecraft", "cataclysm", "twilightforest", "aether_ii"),
                        () -> "examplemod", value -> value instanceof String id && id.matches("[a-z0-9_.-]+"));
        ENTITIES = builder.comment("Additional entity IDs, even without a boss bar or tag, e.g. examplemod:guardian.")
                .defineListAllowEmpty("entityIds", List.<String>of(), () -> "examplemod:guardian",
                        value -> value instanceof String id && id.indexOf(':') > 0 && ResourceLocation.tryParse(id) != null);
        SPEC = builder.build();
    }

    private BossExperienceConfig() {}
}
