package neoforge_carpet.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/** Editable allow-list used when apothInvaderSpawnInModdedDimensions = true. */
public final class ApothInvaderDimensionConfig {
    public static final List<String> DEFAULT_DIMENSIONS = List.of(
            "twilightforest:twilight_forest",
            "deeperdarker:otherside",
            "aether:the_aether",
            "undergarden:undergarden",
            "blue_skies:everbright",
            "blue_skies:everdawn",
            "the_bumblezone:the_bumblezone",
            "eternal_starlight:starlight",
            "theabyss:the_abyss",
            "theabyss:pocket_dimension",
            "callfromthedepth_:depth",
            "the_deep_void:deep_void",
            "aoa3:abyss",
            "aoa3:barathos",
            "aoa3:celeve",
            "aoa3:crystevia",
            "aoa3:deeplands",
            "aoa3:dustopia",
            "aoa3:lborean",
            "aoa3:lelyetia",
            "aoa3:precasia"
    );

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DIMENSIONS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DIMENSIONS = builder
                .comment("Dimensions allowed to spawn Apotheosis invaders when",
                        "apothInvaderSpawnInModdedDimensions = true.",
                        "Vanilla dimensions are always allowed; aoa3:nowhere is deliberately omitted.")
                .defineListAllowEmpty("moddedAdventureDimensions", DEFAULT_DIMENSIONS,
                        () -> "minecraft:overworld",
                        value -> value instanceof String text
                                && net.minecraft.resources.ResourceLocation.tryParse(text) != null);
        SPEC = builder.build();
    }

    private ApothInvaderDimensionConfig() {
    }
}
