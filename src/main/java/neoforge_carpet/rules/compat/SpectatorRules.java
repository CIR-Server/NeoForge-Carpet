package neoforge_carpet.rules.compat;

import com.mojang.brigadier.CommandDispatcher;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

import static net.minecraft.commands.Commands.literal;

/**
 * Saves a player's position/dimension/mode, switches them to spectator, and
 * silently restores the saved state on stop. Everything is vanilla server-side.
 */
public final class SpectatorRules {
    private static final String X_KEY = "neoforge_carpet:spectator_x";
    private static final String Y_KEY = "neoforge_carpet:spectator_y";
    private static final String Z_KEY = "neoforge_carpet:spectator_z";
    private static final String DIMENSION_KEY = "neoforge_carpet:spectator_dimension";
    private static final String YAW_KEY = "neoforge_carpet:spectator_yaw";
    private static final String PITCH_KEY = "neoforge_carpet:spectator_pitch";

    private SpectatorRules() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("spectator")
                .requires(source -> CarpetSettings.allows(source, CarpetSettings.allowSpectator))
                .then(literal("start").executes(context -> start(context.getSource())))
                .then(literal("stop").executes(context -> stop(context.getSource()))));
    }

    private static int start(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (player.isSpectator()) {
            source.sendFailure(language.text("spectator.already"));
            return 0;
        }
        CompoundTag data = player.getPersistentData();
        if (data.contains(DIMENSION_KEY)) {
            source.sendFailure(language.text("spectator.already_saved"));
            return 0;
        }
        data.putDouble(X_KEY, player.getX());
        data.putDouble(Y_KEY, player.getY());
        data.putDouble(Z_KEY, player.getZ());
        data.putString(DIMENSION_KEY, player.level().dimension().location().toString());
        data.putFloat(YAW_KEY, player.getYRot());
        data.putFloat(PITCH_KEY, player.getXRot());
        player.setGameMode(GameType.SPECTATOR);
        source.sendSuccess(() -> language.text("spectator.started"), false);
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        CompoundTag data = player.getPersistentData();
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!data.contains(DIMENSION_KEY)) {
            source.sendFailure(language.text("spectator.no_saved"));
            return 0;
        }
        ResourceLocation id = ResourceLocation.tryParse(data.getString(DIMENSION_KEY));
        if (id == null) {
            clear(data);
            source.sendFailure(language.text("spectator.invalid_dimension"));
            return 0;
        }
        ServerLevel target = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (target == null) {
            clear(data);
            source.sendFailure(language.text("spectator.invalid_dimension"));
            return 0;
        }
        double x = data.getDouble(X_KEY);
        double y = data.getDouble(Y_KEY);
        double z = data.getDouble(Z_KEY);
        float yaw = data.getFloat(YAW_KEY);
        float pitch = data.getFloat(PITCH_KEY);
        player.teleportTo(target, x, y, z, yaw, pitch);
        player.setGameMode(GameType.SURVIVAL);
        clear(data);
        return 1;
    }

    private static void clear(CompoundTag data) {
        data.remove(X_KEY);
        data.remove(Y_KEY);
        data.remove(Z_KEY);
        data.remove(DIMENSION_KEY);
        data.remove(YAW_KEY);
        data.remove(PITCH_KEY);
    }
}
