package neoforge_carpet.counter;

import java.util.Locale;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.DyeColor;
import net.neoforged.fml.ModList;

/** Yield calculator for Create transfer counters and manually supplied input totals. */
public final class YieldCalculator {
    private YieldCalculator() {
    }

    public static int counterTutorial(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        tell(source, language.text("counter.tutorial.title"));
        tell(source, language.text("counter.tutorial.1"));
        tell(source, language.text("counter.tutorial.2"));
        tell(source, language.text("counter.tutorial.3"));
        tell(source, language.text("counter.tutorial.4"));
        tell(source, language.text("counter.tutorial.5"));
        return 1;
    }

    public static int yieldTutorial(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        tell(source, language.text("counter.yield.tutorial.title"));
        tell(source, language.text("counter.yield.tutorial.1"));
        tell(source, language.text("counter.yield.tutorial.2"));
        tell(source, language.text("counter.yield.tutorial.3"));
        tell(source, language.text("counter.yield.tutorial.4"));
        tell(source, language.text("counter.yield.tutorial.5"));
        return 1;
    }

    public static int create(CommandSourceStack source, BlockPos pos, String colorName, String multiplierText) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!ModList.get().isLoaded("create")) {
            return fail(source, "rules.create_required");
        }
        if (!CarpetSettings.createTransferCounters.value()) {
            return fail(source, "counter.yield.create_disabled");
        }
        HopperCounter input = CreateTransferCounters.get(source.getServer()).points()
                .get(GlobalPos.of(source.getLevel().dimension(), pos));
        if (input == null || !input.hasData() || input.getTotalItems() <= 0) {
            return fail(source, "counter.yield.no_input_create", pos.toShortString());
        }
        double multiplier = parseMultiplier(multiplierText);
        if (Double.isNaN(multiplier)) {
            return fail(source, "counter.yield.bad_multiplier");
        }
        return calculate(source, language, input.getTotalItems(), colorName, multiplier,
                language.string("counter.yield.source_create", pos.toShortString()));
    }

    public static int manual(CommandSourceStack source, long inputCount, String colorName, String multiplierText) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (inputCount <= 0) {
            return fail(source, "counter.yield.bad_input");
        }
        double multiplier = parseMultiplier(multiplierText);
        if (Double.isNaN(multiplier)) {
            return fail(source, "counter.yield.bad_multiplier");
        }
        return calculate(source, language, inputCount, colorName, multiplier,
                language.string("counter.yield.source_manual"));
    }

    private static int calculate(CommandSourceStack source, CarpetLanguage language, long inputCount,
                                 String colorName, double multiplier, String sourceLabel) {
        if (!CarpetSettings.hopperCounters.value()) {
            return fail(source, "counter.yield.hopper_disabled");
        }
        if (!(multiplier > 0) || !Double.isFinite(multiplier)) {
            return fail(source, "counter.yield.bad_multiplier");
        }
        DyeColor color = DyeColor.byName(colorName.toLowerCase(Locale.ROOT), null);
        if (color == null) {
            return fail(source, "counter.yield.bad_color", colorName);
        }
        HopperCounter output = HopperCounter.getCounter(color);
        if (!output.hasData() || output.getTotalItems() <= 0) {
            return fail(source, "counter.yield.no_output", colorName);
        }
        double adjustedInput = inputCount * multiplier;
        double ratio = adjustedInput <= 0 ? 0 : output.getTotalItems() / adjustedInput * 100;
        tell(source, language.text("counter.yield.title"));
        tell(source, language.text("counter.yield.source", sourceLabel));
        tell(source, language.text("counter.yield.input", Long.toString(inputCount)));
        tell(source, language.text("counter.yield.multiplier", format(multiplier)));
        tell(source, language.text("counter.yield.adjusted_input", format(adjustedInput)));
        tell(source, language.text("counter.yield.output", colorName, Long.toString(output.getTotalItems())));
        tell(source, language.text("counter.yield.ratio", format(ratio)));
        return 1;
    }

    private static double parseMultiplier(String text) {
        try {
            String value = text.trim();
            int slash = value.indexOf('/');
            if (slash < 0) {
                return Double.parseDouble(value);
            }
            double numerator = Double.parseDouble(value.substring(0, slash));
            double denominator = Double.parseDouble(value.substring(slash + 1));
            if (denominator == 0) {
                return Double.NaN;
            }
            return numerator / denominator;
        } catch (NumberFormatException ex) {
            return Double.NaN;
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static int fail(CommandSourceStack source, String key, Object... args) {
        source.sendFailure(CarpetLanguage.forSource(source).text(key, args));
        return 0;
    }

    private static void tell(CommandSourceStack source, net.minecraft.network.chat.Component component) {
        source.sendSuccess(() -> component, false);
    }
}
