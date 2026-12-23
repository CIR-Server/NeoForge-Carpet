package neoforge_carpet.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableCommentedConfig;
import neoforge_carpet.settings.CarpetSettings;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Translate renamed keys before NeoForge drops unknown entries during config correction. */
public record CarpetServerConfig(ModConfigSpec spec) implements IConfigSpec {
    private static void migrate(CommentedConfig config) {
        String key = CarpetSettings.ae2SpatialAnchorLazyMobs.name;
        if (!config.contains(key) && config.get(CarpetSettings.LEGACY_AE2_ANCHOR_KEY) instanceof Boolean enabled) {
            config.set(key, enabled);
        }
        // Leave the obsolete entry for NeoForge to remove and persist in its normal correction pass.
    }

    @Override
    public boolean isEmpty() {
        return spec.isEmpty();
    }

    @Override
    public void validateSpec(ModConfig config) {
        spec.validateSpec(config);
    }

    @Override
    public boolean isCorrect(UnmodifiableCommentedConfig config) {
        return spec.isCorrect(config);
    }

    @Override
    public void correct(CommentedConfig config) {
        migrate(config);
        spec.correct(config);
    }

    @Override
    public void acceptConfig(ILoadedConfig loaded) {
        // Synced configs can bypass ConfigTracker.correct. Null signals a world unload.
        if (loaded != null) {
            migrate(loaded.config());
        }
        spec.acceptConfig(loaded);
    }
}
