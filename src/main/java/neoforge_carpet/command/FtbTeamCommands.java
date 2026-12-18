package neoforge_carpet.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class FtbTeamCommands {
    private static final ThreadLocal<Object> SILENT_PARTY = new ThreadLocal<>();
    private static final String PACKAGE = "dev.ftb.mods.ftbteams.";

    private FtbTeamCommands() {
    }

    static int join(CommandSourceStack source, CarpetPlayer bot, String query) throws CommandSyntaxException {
        CarpetLanguage language = CarpetLanguage.forSource(source);
        NativeApi api = NativeApi.INSTANCE;
        if (api == null) {
            return fail(source, language, "player.ftb_team_unavailable");
        }
        try {
            Object manager = api.activeManager();
            if (manager == null) {
                return fail(source, language, "player.ftb_team_unavailable");
            }
            Party target = resolveParty(source, api, manager, query);
            if (target == null) {
                return 0;
            }
            Optional<?> current = (Optional<?>) api.currentTeam().invoke(manager, bot.getUUID());
            if (current.isPresent() && current.get() == target.team()) {
                return CarpetCommands.reply(source,
                        language.text("player.ftb_team_already_joined", bot.getScoreboardName(), target.displayName()));
            }
            // The online form uses the same PartyTeam.join path as force-add and posts the online join event.
            int result = (int) api.joinParty().invoke(target.team(), bot);
            if (result > 0) {
                CarpetCommands.reply(source,
                        language.text("player.ftb_team_joined", bot.getScoreboardName(), target.displayName()));
            }
            return result;
        } catch (InvocationTargetException error) {
            if (error.getCause() instanceof CommandSyntaxException syntax) {
                throw syntax;
            }
            NeoForgeCarpet.LOGGER.warn("FTB Teams rejected a fake-player join", error.getCause());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            NeoForgeCarpet.LOGGER.warn("Could not add a fake player to an FTB party", error);
        }
        return fail(source, language, "player.ftb_team_unavailable");
    }

    private static Party resolveParty(CommandSourceStack source, NativeApi api, Object manager, String query)
            throws ReflectiveOperationException {
        String name = teamName(query);
        var parties = api.parties(manager);
        var matches = matches(parties, name);
        if (matches.isEmpty() && name.lastIndexOf('@') > 0) {
            // Prefer a literal @ in a party name. Also accept name@id for FTB's name#id.
            int at = name.lastIndexOf('@');
            String id = name.substring(0, at) + "#" + name.substring(at + 1);
            matches = parties.stream().filter(party -> party.id().equalsIgnoreCase(id)).toList();
        }
        if (matches.size() == 1) {
            return matches.getFirst();
        }
        var language = CarpetLanguage.forSource(source);
        if (matches.isEmpty()) {
            fail(source, language, "player.ftb_team_not_found", name);
        } else {
            String ids = String.join(", ", matches.stream().map(Party::id).sorted().toList());
            fail(source, language, "player.ftb_team_ambiguous", name, ids);
        }
        return null;
    }

    static boolean setDefault(CommandSourceStack source, String query, boolean saveDefault) {
        if (CarpetSettings.NO_DEFAULT_TEAM.equals(query.strip())) {
            CarpetSettings.ftbDefaultTeam.setFromString(CarpetSettings.NO_DEFAULT_TEAM, saveDefault);
            return true;
        }
        try {
            NativeApi api = NativeApi.INSTANCE;
            Object manager = api == null ? null : api.activeManager();
            if (manager != null) {
                Party party = resolveParty(source, api, manager, query);
                if (party == null) {
                    return false;
                }
                CarpetSettings.ftbDefaultTeam.setFromString(party.id(), saveDefault);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            NeoForgeCarpet.LOGGER.warn("Cannot validate the default FTB party", error);
        }
        fail(source, CarpetLanguage.forSource(source), "player.ftb_team_unavailable");
        return false;
    }

    public static boolean isSilentPartyJoin(Object party) {
        return SILENT_PARTY.get() == party;
    }

    static int joinDefault(CommandSourceStack source) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        var language = CarpetLanguage.forSource(source);
        String query = CarpetSettings.ftbDefaultTeam.value();
        if (query.isBlank() || CarpetSettings.NO_DEFAULT_TEAM.equals(query)) {
            return fail(source, language, "player.ftb_no_default_team");
        }
        try {
            NativeApi api = NativeApi.INSTANCE;
            Object manager = api == null ? null : api.activeManager();
            if (manager != null) {
                Party target = resolveParty(source, api, manager, query);
                if (target == null) {
                    return 0;
                }
                if (((Collection<?>) api.members().invoke(target.team())).contains(player.getUUID())) {
                    source.sendFailure(language.text("player.ftb_default_team_member")
                            .withStyle(net.minecraft.ChatFormatting.RED));
                    return 0;
                }
                // Same call as FTBTeamsCommands.forceAddPlayers. Never elevate a command
                // source or interpolate names, selectors or other members into a command.
                SILENT_PARTY.set(target.team());
                try {
                    return (int) api.forceJoin().invoke(target.team(), null, player.getGameProfile());
                } finally {
                    SILENT_PARTY.remove();
                }
            }
        } catch (InvocationTargetException error) {
            if (error.getCause() instanceof CommandSyntaxException syntax) {
                throw syntax;
            }
            NeoForgeCarpet.LOGGER.warn("FTB Teams rejected a default party join", error.getCause());
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            NeoForgeCarpet.LOGGER.warn("Could not join the default FTB party", error);
        }
        return fail(source, language, "player.ftb_team_unavailable");
    }

    static CompletableFuture<Suggestions> suggestDefault(SuggestionsBuilder builder) {
        if (CarpetSettings.NO_DEFAULT_TEAM.startsWith(builder.getRemaining())) {
            builder.suggest(CarpetSettings.NO_DEFAULT_TEAM);
        }
        return suggest(builder);
    }

    static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
        NativeApi api = NativeApi.INSTANCE;
        if (api != null) {
            try {
                Object manager = api.activeManager();
                if (manager != null) {
                    String search = teamName(builder.getRemaining()).toLowerCase(Locale.ROOT);
                    api.parties(manager).stream().filter(party -> party.id().toLowerCase(Locale.ROOT).contains(search)
                            || party.displayName().getString().toLowerCase(Locale.ROOT).contains(search))
                            .map(Party::id).sorted().forEach(builder::suggest);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                NeoForgeCarpet.LOGGER.debug("Could not suggest FTB parties", error);
            }
        }
        return builder.buildFuture();
    }

    private static String teamName(String query) {
        String name = query.strip();
        if (name.length() >= 2 && name.startsWith("\"") && name.endsWith("\"")) {
            return name.substring(1, name.length() - 1);
        }
        return name;
    }

    private static List<Party> matches(List<Party> parties, String query) {
        List<Party> ids = parties.stream().filter(party -> party.id().equalsIgnoreCase(query)).toList();
        if (!ids.isEmpty()) {
            return ids;
        }
        return parties.stream().filter(party -> party.displayName().getString().equalsIgnoreCase(query)
                || party.id().split("#", 2)[0].equalsIgnoreCase(query.replace(' ', '_'))).toList();
    }

    private static int fail(CommandSourceStack source, CarpetLanguage language, String message, Object... args) {
        source.sendFailure(language.text(message, args));
        return 0;
    }

    private record Party(Object team, String id, Component displayName) {
    }

    private record NativeApi(Method api, Method isManagerLoaded, Method manager, Method teams, Method currentTeam,
                             Class<?> partyClass, Method shortName, Method name, Method joinParty, Method forceJoin, Method members) {
        private static final NativeApi INSTANCE = resolve();

        private static NativeApi resolve() {
            try {
                Class<?> entry = Class.forName(PACKAGE + "api.FTBTeamsAPI");
                Class<?> apiClass = Class.forName(PACKAGE + "api.FTBTeamsAPI$API");
                Class<?> managerClass = Class.forName(PACKAGE + "api.TeamManager");
                Class<?> teamClass = Class.forName(PACKAGE + "api.Team");
                Class<?> party = Class.forName(PACKAGE + "data.PartyTeam");
                return new NativeApi(entry.getMethod("api"), apiClass.getMethod("isManagerLoaded"),
                        apiClass.getMethod("getManager"), managerClass.getMethod("getTeams"),
                        managerClass.getMethod("getTeamForPlayerID", UUID.class), party, teamClass.getMethod("getShortName"),
                        teamClass.getMethod("getName"), party.getMethod("join", ServerPlayer.class),
                        party.getMethod("join", ServerPlayer.class, GameProfile.class), teamClass.getMethod("getMembers"));
            } catch (ReflectiveOperationException | LinkageError error) {
                NeoForgeCarpet.LOGGER.warn("FTB Teams party API is unavailable", error);
                return null;
            }
        }

        private Object activeManager() throws ReflectiveOperationException {
            Object instance = api.invoke(null);
            return (boolean) isManagerLoaded.invoke(instance) ? manager.invoke(instance) : null;
        }

        private List<Party> parties(Object manager) throws ReflectiveOperationException {
            List<Party> parties = new ArrayList<>();
            for (Object team : (Collection<?>) teams.invoke(manager)) {
                if (partyClass.isInstance(team)) {
                    parties.add(new Party(team, (String) shortName.invoke(team), (Component) name.invoke(team)));
                }
            }
            return parties;
        }
    }
}
