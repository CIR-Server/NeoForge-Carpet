package neoforge_carpet.settings;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A single Carpet rule.
 *
 * <p>The live value is held by a getter/setter pair so the backing store can be the
 * NeoForge server config, which is loaded per world and therefore doubles as the
 * Carpet {@code carpet.conf} startup override. Rules are constructed as static
 * fields in {@link CarpetSettings}; {@link CarpetSettings#define} binds each one to
 * its config entry exactly once.</p>
 */
public final class Setting<T> {
    private static final List<Setting<?>> REGISTRY = new ArrayList<>();

    public final String name;
    public final List<String> categories;
    public final String description;
    public final T defaultValue;
    public final List<String> options;
    private final Function<String, T> parser;
    private final boolean strict;
    private final int intMin;
    private final int intMax;
    private final double doubleMin;
    private final double doubleMax;
    private Supplier<T> getter;
    private Consumer<T> setter = value -> {
    };
    private Consumer<T> onChange = value -> {
    };

    private Setting(String name, List<String> categories, String description, T defaultValue,
                    List<String> options, Function<String, T> parser, boolean strict,
                    int intMin, int intMax, double doubleMin, double doubleMax) {
        this.name = name;
        this.categories = List.copyOf(categories);
        this.description = description;
        this.defaultValue = defaultValue;
        this.options = List.copyOf(options);
        this.parser = parser;
        this.strict = strict;
        this.intMin = intMin;
        this.intMax = intMax;
        this.doubleMin = doubleMin;
        this.doubleMax = doubleMax;
        this.getter = () -> this.defaultValue;
        REGISTRY.add(this);
    }

    public static Setting<Boolean> bool(String name, List<String> categories, String description, boolean defaultValue) {
        return new Setting<>(name, categories, description, defaultValue, List.of("true", "false"),
                Setting::parseBoolean, true, 0, 0, 0, 0);
    }

    public static Setting<Integer> integer(String name, List<String> categories, String description,
                                           int defaultValue, int min, int max, String... options) {
        return new Setting<>(name, categories, description, defaultValue, List.of(options),
                raw -> {
                    int value = Integer.parseInt(raw.strip());
                    if (value < min || value > max) {
                        throw new IllegalArgumentException("value must be between " + min + " and " + max);
                    }
                    return value;
                }, false, min, max, 0, 0);
    }

    public static Setting<Double> decimal(String name, List<String> categories, String description,
                                          double defaultValue, double min, double max, String... options) {
        return new Setting<>(name, categories, description, defaultValue, List.of(options),
                raw -> {
                    double value = Double.parseDouble(raw.strip());
                    if (Double.isNaN(value) || value < min || value > max) {
                        throw new IllegalArgumentException("value must be between " + min + " and " + max);
                    }
                    return value;
                }, false, 0, 0, min, max);
    }

    public static Setting<String> text(String name, List<String> categories, String description,
                                       String defaultValue, boolean strict, String... options) {
        List<String> allowed = List.of(options);
        return new Setting<>(name, categories, description, defaultValue, allowed,
                raw -> {
                    String value = raw.strip();
                    if (strict && !allowed.contains(value)) {
                        throw new IllegalArgumentException("value must be one of " + String.join(", ", allowed));
                    }
                    return value;
                }, strict, 0, 0, 0, 0);
    }

    public static Setting<String> text(String name, List<String> categories, String description,
                                       String defaultValue, Function<String, String> parser, String... options) {
        return new Setting<>(name, categories, description, defaultValue, List.of(options),
                parser, false, 0, 0, 0, 0);
    }

    public static Setting<String> permission(String name, List<String> categories, String description,
                                             String defaultValue) {
        List<String> allowed = List.of("true", "false", "ops", "0", "1", "2", "3", "4");
        return new Setting<>(name, categories, description, defaultValue, allowed,
                raw -> {
                    String value = raw.strip().toLowerCase(Locale.ROOT);
                    if (!allowed.contains(value)) {
                        throw new IllegalArgumentException("value must be true, false, ops, or 0-4");
                    }
                    return value;
                }, true, 0, 0, 0, 0);
    }

    private static Boolean parseBoolean(String raw) {
        String value = raw.strip().toLowerCase(Locale.ROOT);
        if (value.equals("true") || value.equals("false")) {
            return Boolean.parseBoolean(value);
        }
        throw new IllegalArgumentException("value must be true or false");
    }

    void bind(Supplier<T> getter, Consumer<T> setter) {
        this.getter = getter;
        this.setter = setter;
    }

    /** Registers a side effect that runs after the rule is changed or applied at startup. */
    public Setting<T> onChange(Consumer<T> action) {
        this.onChange = action;
        return this;
    }

    public T value() {
        return getter.get();
    }

    public void apply(T value) {
        setter.accept(value);
        onChange.accept(value);
    }

    /** Applies the current stored value to whatever the rule configures. */
    public void reapply() {
        onChange.accept(value());
    }

    public boolean isDefault() {
        return value().equals(defaultValue);
    }

    public String asString() {
        return format(value());
    }

    public String formattedDefault() {
        return format(defaultValue);
    }

    /** Parses a command argument, applies it, and returns the previous value. */
    public T setFromString(String raw) {
        T value = parser.apply(raw);
        T previous = value();
        apply(value);
        return previous;
    }

    public T parse(String raw) {
        return parser.apply(raw);
    }

    /** Restores the code default. */
    @SuppressWarnings("unchecked")
    public void resetToDefault() {
        apply((T) defaultValue);
    }

    public boolean accepts(String raw) {
        try {
            parser.apply(raw);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    public List<String> suggestions() {
        List<String> suggestions = new ArrayList<>(options);
        if (!suggestions.contains(asString())) {
            suggestions.add(asString());
        }
        return suggestions;
    }

    public boolean strictOptions() {
        return strict;
    }

    public int intMin() {
        return intMin;
    }

    public int intMax() {
        return intMax;
    }

    public double doubleMin() {
        return doubleMin;
    }

    public double doubleMax() {
        return doubleMax;
    }

    public boolean acceptsForConfig(String raw) {
        return accepts(raw);
    }

    public static List<Setting<?>> all() {
        return List.copyOf(REGISTRY);
    }

    public static String format(Object value) {
        if (value instanceof Double number) {
            return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
        }
        return String.valueOf(value);
    }

    @Override
    public String toString() {
        return name + " = " + asString();
    }
}
