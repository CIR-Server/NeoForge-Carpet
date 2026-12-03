package neoforge_carpet.i18n;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import neoforge_carpet.NeoForgeCarpet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public final class CarpetLanguage {
    public static final String AUTO = "auto";
    private static final String RESOURCE_DIR = "/neoforge_carpet/lang/";
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NeoForgeCarpet.MOD_ID);
    private static final Supplier<AttachmentType<String>> PREFERENCE = ATTACHMENTS.register("language",
            () -> AttachmentType.builder(() -> AUTO).serialize(Codec.STRING).copyOnDeath().build());
    private static final Map<String, CarpetLanguage> LANGUAGES;
    private static final List<CarpetLanguage> SUPPORTED;
    private static final List<String> OPTIONS;
    private static final CarpetLanguage ENGLISH;

    static {
        Map<String, CarpetLanguage> languages = new HashMap<>();
        List<CarpetLanguage> supported = new ArrayList<>();
        List<String> options = new ArrayList<>();
        options.add(AUTO);
        for (var definition : readJson("languages.json").entrySet()) {
            String code = definition.getKey();
            Map<String, String> messages = new HashMap<>();
            readJson(code + ".json").entrySet().forEach(entry -> messages.put(entry.getKey(), entry.getValue().getAsString()));
            CarpetLanguage language = new CarpetLanguage(code, Map.copyOf(messages));
            languages.put(code, language);
            for (JsonElement alias : definition.getValue().getAsJsonArray()) {
                languages.put(alias.getAsString(), language);
            }
            supported.add(language);
            options.add(code);
        }
        LANGUAGES = Map.copyOf(languages);
        SUPPORTED = List.copyOf(supported);
        OPTIONS = List.copyOf(options);
        ENGLISH = Objects.requireNonNull(LANGUAGES.get("en_us"), "Missing en_us language catalog");
    }

    private final String code;
    private final Map<String, String> messages;

    private CarpetLanguage(String code, Map<String, String> messages) {
        this.code = code;
        this.messages = messages;
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    public static List<CarpetLanguage> supported() {
        return SUPPORTED;
    }

    public static List<String> options() {
        return OPTIONS;
    }

    public String code() {
        return code;
    }

    public String name() {
        return string("language.name");
    }

    public static CarpetLanguage byCode(String code) {
        return code == null ? null : LANGUAGES.get(normalize(code));
    }

    public static CarpetLanguage preference(ServerPlayer player) {
        return byCode(player.getExistingDataOrNull(PREFERENCE));
    }

    public static void setPreference(ServerPlayer player, CarpetLanguage language) {
        if (language == null) {
            player.removeData(PREFERENCE);
        } else {
            player.setData(PREFERENCE, language.code);
        }
    }

    public static CarpetLanguage forSource(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player == null ? serverDefault() : forPlayer(player);
    }

    public static CarpetLanguage forPlayer(ServerPlayer player) {
        CarpetLanguage selected = preference(player);
        if (selected != null) {
            return selected;
        }
        CarpetLanguage forced = ruleLanguage();
        if (forced != null) {
            return forced;
        }
        return forClient(player);
    }

    public static CarpetLanguage forClient(ServerPlayer player) {
        String code = normalize(player.getLanguage());
        while (true) {
            CarpetLanguage language = LANGUAGES.get(code);
            if (language != null) {
                return language;
            }
            int separator = code.lastIndexOf('_');
            if (separator < 0) {
                return ENGLISH;
            }
            code = code.substring(0, separator);
        }
    }

    /**
     * The server-wide {@code language} rule. {@code auto} means "follow each client's language";
     * any other supported code forces that language below explicit per-player choices.
     */
    private static CarpetLanguage ruleLanguage() {
        String code = neoforge_carpet.settings.CarpetSettings.language.value();
        if (code == null || AUTO.equalsIgnoreCase(code)) {
            return null;
        }
        return byCode(code);
    }

    /**
     * Server-wide default below explicit per-player preferences: used while the client
     * language has no catalog and for the console.
     */
    public static CarpetLanguage serverDefault() {
        CarpetLanguage forced = ruleLanguage();
        if (forced != null) {
            return forced;
        }
        CarpetLanguage configured = byCode("en_us");
        return configured == null ? ENGLISH : configured;
    }

    public String string(String key) {
        return string(key, key);
    }

    public String string(String key, String fallback) {
        return messages.getOrDefault(key, ENGLISH.messages.getOrDefault(key, fallback));
    }

    public MutableComponent text(String key, Object... arguments) {
        String template = string(key);
        if (arguments.length == 0) {
            return Component.literal(template);
        }
        // The selected template travels in the vanilla component, including its styled arguments.
        return Component.translatableWithFallback(NeoForgeCarpet.MOD_ID + ".server." + key, template, arguments);
    }

    private static String normalize(String code) {
        return code.strip().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    private static JsonObject readJson(String file) {
        try (var input = CarpetLanguage.class.getResourceAsStream(RESOURCE_DIR + file)) {
            if (input == null) {
                throw new IllegalStateException("Missing NeoForge Carpet language resource " + file);
            }
            return GsonHelper.parse(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not read NeoForge Carpet language resource " + file, ex);
        }
    }
}
