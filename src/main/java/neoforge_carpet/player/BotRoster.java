package neoforge_carpet.player;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.command.PlayerCommands;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

public final class BotRoster extends SavedData {
    private static final String FILE_ID = "neoforge_carpet_bots";
    private static final Factory<BotRoster> FACTORY = new Factory<>(BotRoster::new,
            (tag, registries) -> new BotRoster(tag), null);
    private final CompoundTag presets;
    private final CompoundTag groups;
    private CompoundTag residents;

    private BotRoster() {
        this(new CompoundTag());
    }

    private BotRoster(CompoundTag data) {
        presets = data.getCompound("presets");
        groups = data.getCompound("groups");
        residents = data.getCompound("residents");
    }

    public static BotRoster get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE_ID);
    }

    @Override
    public CompoundTag save(CompoundTag data, HolderLookup.Provider registries) {
        data.put("presets", presets);
        data.put("groups", groups);
        data.put("residents", residents);
        return data;
    }

    public boolean saveBot(CarpetPlayer bot, String description) {
        String key = key(bot.getScoreboardName());
        if (!bot.canBeSaved() || presets.contains(key)) {
            return false;
        }
        CompoundTag preset = snapshot(bot, true);
        preset.putString("description", description);
        presets.put(key, preset);
        setDirty();
        return true;
    }

    public boolean removeBot(String name) {
        String key = key(name);
        if (!presets.contains(key)) {
            return false;
        }
        presets.remove(key);
        for (String group : groups.getAllKeys()) {
            groups.getCompound(group).remove(key);
        }
        setDirty();
        return true;
    }

    public List<String> botNames() {
        return presets.getAllKeys().stream().map(this::presetName).sorted().toList();
    }

    public String description(String name) {
        return presets.getCompound(key(name)).getString("description");
    }

    public CarpetPlayer loadBot(CommandSourceStack source, String name) {
        return restore(source, presets.getCompound(key(name)), true);
    }

    public boolean createGroup(String name) {
        if (name.isBlank() || groups.contains(name)) {
            return false;
        }
        groups.put(name, new CompoundTag());
        setDirty();
        return true;
    }

    public boolean removeGroup(String name) {
        if (!groups.contains(name)) {
            return false;
        }
        groups.remove(name);
        setDirty();
        return true;
    }

    public List<String> groupNames() {
        return groups.getAllKeys().stream().sorted().toList();
    }

    public boolean changeGroup(String bot, String group, boolean add) {
        String key = key(bot);
        if (!groups.contains(group) || !presets.contains(key)) {
            return false;
        }
        CompoundTag members = groups.getCompound(group);
        if (members.contains(key) == add) {
            return false;
        }
        if (add) {
            members.putBoolean(key, true);
        } else {
            members.remove(key);
        }
        setDirty();
        return true;
    }

    public List<String> members(String group) {
        if (!groups.contains(group)) {
            return null;
        }
        return groups.getCompound(group).getAllKeys().stream().filter(presets::contains).map(this::presetName)
                .sorted().toList();
    }

    public boolean unloadBot(MinecraftServer server, String name) {
        CompoundTag preset = presets.getCompound(key(name));
        if (preset.hasUUID("uuid") && server.getPlayerList().getPlayer(preset.getUUID("uuid")) instanceof CarpetPlayer bot
                && bot.canBeSaved()) {
            bot.kill();
            return true;
        }
        return false;
    }

    private String presetName(String key) {
        return presets.getCompound(key).getString("name");
    }

    public static void rememberResidents(MinecraftServer server) {
        boolean enabled = CarpetSettings.fakePlayerResident.value();
        BotRoster roster = enabled ? get(server) : server.overworld().getDataStorage().get(FACTORY, FILE_ID);
        if (roster == null) {
            return;
        }
        CompoundTag online = new CompoundTag();
        if (enabled) {
            boolean actions = CarpetSettings.fakePlayerReloadAction.value();
            for (var player : server.getPlayerList().getPlayers()) {
                if (player instanceof CarpetPlayer bot && bot.canBeSaved()) {
                    online.put(key(bot.getScoreboardName()), snapshot(bot, actions));
                }
            }
        }
        if (!online.equals(roster.residents)) {
            roster.residents = online;
            roster.setDirty();
        }
    }

    public static void restoreResidents(MinecraftServer server) {
        if (!CarpetSettings.fakePlayerResident.value()) {
            return;
        }
        BotRoster roster = get(server);
        CommandSourceStack source = server.createCommandSourceStack().withSuppressedOutput();
        boolean actions = CarpetSettings.fakePlayerReloadAction.value();
        for (String key : roster.residents.getAllKeys()) {
            CompoundTag state = roster.residents.getCompound(key);
            try {
                if (restore(source, state, actions) == null) {
                    NeoForgeCarpet.LOGGER.warn("Could not restore resident fake player {}", state.getString("name"));
                }
            } catch (RuntimeException error) {
                NeoForgeCarpet.LOGGER.warn("Could not restore resident fake player {}", state.getString("name"), error);
            }
        }
    }

    private static CompoundTag snapshot(CarpetPlayer bot, boolean actions) {
        CompoundTag state = new CompoundTag();
        state.putString("name", bot.getScoreboardName());
        state.putUUID("uuid", bot.getUUID());
        state.putString("dimension", bot.level().dimension().location().toString());
        state.putDouble("x", bot.getX());
        state.putDouble("y", bot.getY());
        state.putDouble("z", bot.getZ());
        state.putFloat("yaw", bot.getYRot());
        state.putFloat("pitch", bot.getXRot());
        state.putString("mode", bot.gameMode.getGameModeForPlayer().getName());
        state.putBoolean("flying", bot.getAbilities().flying);
        if (bot.refillOverride() != null) {
            state.putBoolean("refill", bot.refillOverride());
        }
        if (actions) {
            state.put("actionPack", bot.actions().saveActions());
        }
        return state;
    }

    private static CarpetPlayer restore(CommandSourceStack source, CompoundTag state, boolean actions) {
        ResourceLocation dimension = ResourceLocation.tryParse(state.getString("dimension"));
        if (dimension == null || !state.hasUUID("uuid")) {
            return null;
        }
        ServerLevel level = source.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        if (level == null) {
            return null;
        }
        Vec3 position = new Vec3(state.getDouble("x"), state.getDouble("y"), state.getDouble("z"));
        float yaw = state.getFloat("yaw");
        float pitch = state.getFloat("pitch");
        if (!Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            return null;
        }
        GameType mode = GameType.byName(state.getString("mode"), GameType.SURVIVAL);
        CarpetPlayer bot = PlayerCommands.restoreBot(source, state.getString("name"), state.getUUID("uuid"),
                level, position, yaw, pitch, mode, state.getBoolean("flying"));
        if (bot != null) {
            if (state.contains("refill", Tag.TAG_BYTE)) {
                bot.setRefillEnabled(state.getBoolean("refill"));
            }
            if (actions && state.contains("actionPack", Tag.TAG_COMPOUND)) {
                bot.actions().restoreActions(state.getCompound("actionPack"));
            }
        }
        return bot;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
