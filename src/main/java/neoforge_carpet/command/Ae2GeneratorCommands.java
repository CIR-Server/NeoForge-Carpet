package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.rules.compat.ae2.Ae2GeneratorControl;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /carpet ae2Generators — moved from Create CIR Addition. */
public final class Ae2GeneratorCommands {
    private static final String CIR_MOD_ID = "create_cir_addition";
    private static final String CIR_NEW_VERSION = "3.5.5";

    private Ae2GeneratorCommands() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return literal("ae2Generators")
                .requires(source -> source.hasPermission(4))
                .executes(context -> status(context.getSource()))
                .then(literal("crystalResonance")
                        .then(argument("enabled", BoolArgumentType.bool())
                                .executes(context -> crystal(context.getSource(),
                                        BoolArgumentType.getBool(context, "enabled")))))
                .then(literal("vibrationChamber")
                        .then(argument("tier", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider
                                        .suggest(List.of("low", "normal", "boost"), builder))
                                .executes(context -> vibration(context.getSource(),
                                        StringArgumentType.getString(context, "tier")))))
                .then(literal("refresh").executes(context -> refresh(context.getSource())));
    }

    private static int status(CommandSourceStack source) {
        if (blocked(source)) {
            return 0;
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!Ae2GeneratorControl.isAvailable()) {
            source.sendFailure(language.text("rules.ae2gen_unavailable"));
            return 0;
        }
        boolean off = Ae2GeneratorControl.isCrystalGeneratorOff();
        double rate = Ae2GeneratorControl.crystalGeneratorRate();
        double[] values = Ae2GeneratorControl.currentVibrationValues();
        Ae2GeneratorControl.VibrationTier tier = Ae2GeneratorControl.currentVibrationTier();
        source.sendSuccess(() -> language.text("rules.ae2gen_status_title").withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> language.text("rules.ae2gen_status_crystal",
                language.text(off ? "rules.ae2gen_off" : "rules.ae2gen_on")
                        .withStyle(off ? ChatFormatting.RED : ChatFormatting.GREEN),
                format(rate)), false);
        source.sendSuccess(() -> language.text("rules.ae2gen_status_vibration",
                language.text(tierKey(tier)),
                values.length >= 3 ? format(values[0]) : "?",
                values.length >= 3 ? format(values[1]) : "?",
                values.length >= 3 ? format(values[2]) : "?"), false);
        return 1;
    }

    private static int crystal(CommandSourceStack source, boolean enabled) {
        if (blocked(source)) {
            return 0;
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!Ae2GeneratorControl.isAvailable()) {
            source.sendFailure(language.text("rules.ae2gen_unavailable"));
            return 0;
        }
        if (!Ae2GeneratorControl.setCrystalGeneratorEnabled(enabled)) {
            source.sendFailure(language.text("rules.ae2gen_reflect_failed"));
            return 0;
        }
        source.sendSuccess(() -> language.text("rules.ae2gen_crystal_toggled",
                language.text(enabled ? "rules.ae2gen_on" : "rules.ae2gen_off"),
                format(Ae2GeneratorControl.crystalGeneratorRate())), true);
        return 1;
    }

    private static int vibration(CommandSourceStack source, String raw) {
        if (blocked(source)) {
            return 0;
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        Ae2GeneratorControl.VibrationTier tier = parseTier(raw);
        if (tier == null) {
            source.sendFailure(language.text("rules.ae2gen_bad_tier", raw));
            return 0;
        }
        if (!Ae2GeneratorControl.isAvailable()) {
            source.sendFailure(language.text("rules.ae2gen_unavailable"));
            return 0;
        }
        int refreshed = Ae2GeneratorControl.setVibrationTier(tier, source.getServer());
        if (refreshed < 0) {
            source.sendFailure(language.text("rules.ae2gen_reflect_failed"));
            return 0;
        }
        double[] values = Ae2GeneratorControl.currentVibrationValues();
        source.sendSuccess(() -> language.text("rules.ae2gen_vibration_set",
                language.text(tierKey(tier)),
                values.length >= 3 ? format(values[0]) : "?",
                values.length >= 3 ? format(values[1]) : "?",
                values.length >= 3 ? format(values[2]) : "?"), true);
        if (refreshed > 0) {
            source.sendSuccess(() -> language.text("rules.ae2gen_refreshed", refreshed), false);
        }
        return 1;
    }

    private static int refresh(CommandSourceStack source) {
        if (blocked(source)) {
            return 0;
        }
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!Ae2GeneratorControl.isAvailable()) {
            source.sendFailure(language.text("rules.ae2gen_unavailable"));
            return 0;
        }
        int refreshed = Ae2GeneratorControl.refreshLoadedChambers(source.getServer());
        source.sendSuccess(() -> language.text("rules.ae2gen_refreshed", refreshed), true);
        return 1;
    }

    private static boolean blocked(CommandSourceStack source) {
        if (!oldCIR()) {
            return false;
        }
        source.sendFailure(CarpetLanguage.forSource(source).text("rules.ae2gen_old_cir"));
        return true;
    }

    private static boolean oldCIR() {
        var container = ModList.get().getModContainerById(CIR_MOD_ID);
        if (container.isEmpty()) {
            return false;
        }
        return compare(container.get().getModInfo().getVersion().toString(), CIR_NEW_VERSION) < 0;
    }

    private static int compare(String left, String right) {
        int[] a = numbers(left);
        int[] b = numbers(right);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) {
                return Integer.compare(a[i], b[i]);
            }
        }
        return 0;
    }

    private static int[] numbers(String version) {
        String base = version == null ? "" : version.strip().split("-", 2)[0];
        base = base.replaceAll("[^0-9.].*$", "");
        String[] parts = base.split("\\.");
        int[] result = new int[3];
        for (int i = 0; i < 3 && i < parts.length; i++) {
            try {
                result[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException ignored) {
                result[i] = 0;
            }
        }
        return result;
    }

    private static Ae2GeneratorControl.VibrationTier parseTier(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.toLowerCase(Locale.ROOT)) {
            case "low" -> Ae2GeneratorControl.VibrationTier.LOW;
            case "normal" -> Ae2GeneratorControl.VibrationTier.NORMAL;
            case "boost" -> Ae2GeneratorControl.VibrationTier.BOOST;
            default -> null;
        };
    }

    private static String tierKey(Ae2GeneratorControl.VibrationTier tier) {
        return switch (tier) {
            case LOW -> "rules.ae2gen_tier_low";
            case NORMAL -> "rules.ae2gen_tier_normal";
            case BOOST -> "rules.ae2gen_tier_boost";
            case CUSTOM -> "rules.ae2gen_tier_custom";
        };
    }

    private static String format(double value) {
        if (Double.isNaN(value)) {
            return "?";
        }
        if (value == Math.rint(value) && Math.abs(value) < 1.0E15D) {
            return String.valueOf((long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
