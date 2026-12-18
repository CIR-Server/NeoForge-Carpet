package neoforge_carpet.command;

import com.mojang.brigadier.Command;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.network.ClientRulesPayload;
import neoforge_carpet.network.InfernalBossPayload;
import neoforge_carpet.network.ClientVersionPayload;
import neoforge_carpet.network.ClientVersionTracker;
import neoforge_carpet.network.ClientVersionTracker.Status;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.player.BotInventoryUi;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import org.apache.maven.artifact.versioning.ComparableVersion;

final class ClientCheckCommand {
    private static final List<ClientFeature> FEATURES = List.of(
            // The flight command uses the handshake minimum, including supported 1.1.0 betas.
            new ClientFeature("check.features.limited_flight", ScarpetShapesPayload.TYPE, null, true),
            new ClientFeature("check.features.infernal_boss_bar", InfernalBossPayload.TYPE, null, false),
            new ClientFeature("check.features.extended_health", ClientRulesPayload.TYPE, "1.0.7beta", false),
            new ClientFeature("check.features.creative_no_clip", ClientRulesPayload.TYPE, "0.3.4alpha", false),
            new ClientFeature("check.features.stacks", ClientRulesPayload.TYPE, "0.2.2alpha", false),
            new ClientFeature("check.features.bot_pages", BotInventoryUi.TYPE, "0.1.10alpha", false),
            new ClientFeature("check.features.scarpet_shapes", ScarpetShapesPayload.TYPE, "0.4.0beta", false));

    private ClientCheckCommand() {
    }

    static int check(CommandSourceStack source) {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        String serverVersion = ClientVersionPayload.localVersion();
        MutableComponent report = language.text("version.server", serverVersion).withStyle(ChatFormatting.GREEN);
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            report.append(separator()).append(language.text("check.player_only").withStyle(ChatFormatting.GRAY));
            source.sendSuccess(() -> report, false);
            return Command.SINGLE_SUCCESS;
        }

        var connection = player.connection;
        boolean local = connection != null && connection.getConnection().isMemoryConnection();
        String clientVersion = local ? serverVersion : ClientVersionTracker.version(player);
        Status status = ClientVersionTracker.status(player);
        String clientLabel = clientVersion == null ? language.string(unreportedKey(status)) : clientVersion;
        report.append(separator()).append(language.text("version.client", clientLabel).withStyle(ChatFormatting.WHITE));
        if (clientVersion != null) {
            int difference = new ComparableVersion(clientVersion).compareTo(new ComparableVersion(serverVersion));
            report.append(separator()).append(language.text(comparisonKey(difference))
                    .withStyle(difference == 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
        }
        source.sendSuccess(() -> report, false);

        List<String> missing = missingFeatures(clientVersion, status,
                channel -> connection != null && connection.hasChannel(channel));
        if (!missing.isEmpty()) {
            String names = missing.stream().map(language::string)
                    .collect(Collectors.joining(language.string("check.features.separator")));
            source.sendSuccess(() -> language.text("check.features.warning", names).withStyle(ChatFormatting.YELLOW), false);
        }
        return Command.SINGLE_SUCCESS;
    }

    static String comparisonKey(int difference) {
        if (difference < 0) {
            return "check.client_older";
        }
        return difference > 0 ? "check.client_newer" : "check.versions_match";
    }

    static String unreportedKey(Status status) {
        return switch (status) {
            case NO_CHANNEL -> "check.no_version_channel";
            case WAITING -> "version.waiting";
            case TIMED_OUT -> "version.timeout";
            case LEGACY_CHANNELS, COMPATIBLE, TOO_OLD -> "version.unreported";
        };
    }

    static List<String> missingFeatures(String clientVersion, Status status,
                                        Predicate<CustomPacketPayload.Type<?>> hasChannel) {
        ComparableVersion installed = clientVersion == null ? null : new ComparableVersion(clientVersion);
        return FEATURES.stream()
                .filter(feature -> feature.channel() != InfernalBossPayload.TYPE
                        || neoforge_carpet.compat.RuleModRequirements.Group.INFERNAL.loaded())
                .filter(feature -> !hasChannel.test(feature.channel()) || feature.requiresHandshake() && !status.compatible()
                        || installed != null && feature.firstVersion() != null
                                && installed.compareTo(new ComparableVersion(feature.firstVersion())) < 0)
                .map(ClientFeature::messageKey)
                .toList();
    }

    private static Component separator() {
        return Component.literal("  ·  ").withStyle(ChatFormatting.GRAY);
    }

    private record ClientFeature(String messageKey, CustomPacketPayload.Type<?> channel,
                                 String firstVersion, boolean requiresHandshake) {
    }
}
