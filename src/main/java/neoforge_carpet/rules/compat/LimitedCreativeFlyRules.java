package neoforge_carpet.rules.compat;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import neoforge_carpet.i18n.CarpetLanguage;
import neoforge_carpet.network.ClientVersionTracker;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Per-player, chunk-bounded creative flight. The zone is stored in the player's
 * persistent data so it survives restarts and can only be cleared by an operator.
 */
public final class LimitedCreativeFlyRules {
    private static final String CENTER_KEY = "neoforge_carpet:limited_fly_center";
    private static final String DIMENSION_KEY = "neoforge_carpet:limited_fly_dimension";
    private static final String ACTIVE_KEY = "neoforge_carpet:limited_fly_active";
    private static final Map<UUID, Zone> PENDING = new ConcurrentHashMap<>();
    private static final int BOUNDARY_REFRESH_TICKS = 100;
    private static final int BOUNDARY_DURATION = 200;

    private LimitedCreativeFlyRules() {
    }

    // Only unconfirmed requests are session-bound. Confirmed zones live in player data.
    public static void clearPending(UUID player) {
        PENDING.remove(player);
    }

    public static void clearAllPending() {
        PENDING.clear();
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LimitedCreativeFlyRules::onPlayerTick);
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("creativefly")
                .then(literal("start").executes(context -> request(context.getSource())))
                .then(literal("confirm").executes(context -> confirm(context.getSource())))
                .then(literal("abort").executes(context -> cancel(context.getSource())))
                .then(literal("clear")
                        .requires(source -> source.hasPermission(2))
                        .then(argument("player", EntityArgument.player())
                                .executes(LimitedCreativeFlyRules::clear))));
    }

    private static int request(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!CarpetSettings.allowLimitedCreativeFly.value()) {
            source.sendFailure(language.text("rules.limited_creative_fly.disabled"));
            return 0;
        }
        if (!ClientVersionTracker.compatible(player)) {
            source.sendFailure(language.text(ClientVersionTracker.failureKey(player)).withStyle(ChatFormatting.RED));
            return 0;
        }
        if (player.isCreative()) {
            source.sendFailure(language.text("rules.limited_creative_fly.creative"));
            return 0;
        }
        Zone existing = zone(player);
        if (existing != null) {
            if (!inside(player, existing)) {
                source.sendFailure(outside(language));
                return 0;
            }
            activate(player, existing, language);
            return 1;
        }

        Zone pending = new Zone(player.level().dimension(), player.blockPosition());
        PENDING.put(player.getUUID(), pending);
        MutableComponent message = language.text("rules.limited_creative_fly.prompt",
                        pending.center().getX(), pending.center().getY(), pending.center().getZ())
                .append(" ")
                .append(button(language, "rules.limited_creative_fly.confirm_button", ChatFormatting.GREEN, "/creativefly confirm"))
                .append(" ")
                .append(button(language, "rules.limited_creative_fly.cancel_button", ChatFormatting.GRAY, "/creativefly abort"));
        source.sendSuccess(() -> message, false);
        return 1;
    }

    private static int confirm(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        CarpetLanguage language = CarpetLanguage.forSource(source);
        if (!CarpetSettings.allowLimitedCreativeFly.value()) {
            source.sendFailure(language.text("rules.limited_creative_fly.disabled"));
            return 0;
        }
        Zone pending = PENDING.remove(player.getUUID());
        if (pending == null) {
            source.sendFailure(language.text("rules.limited_creative_fly.no_pending"));
            return 0;
        }
        writeZone(player, pending);
        if (!inside(player, pending)) {
            source.sendFailure(outside(language));
            return 0;
        }
        activate(player, pending, language);
        return 1;
    }

    private static int cancel(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PENDING.remove(player.getUUID());
        source.sendSuccess(() -> CarpetLanguage.forSource(source).text("rules.limited_creative_fly.cancelled"), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        Zone zone = zone(target);
        if (zone != null) {
            clearBoundary(target, zone);
        }
        clearZone(target);
        disableFlight(target, false);
        source(context).sendSuccess(() -> CarpetLanguage.forSource(source(context))
                .text("rules.limited_creative_fly.cleared", target.getGameProfile().getName()), false);
        return 1;
    }

    private static CommandSourceStack source(CommandContext<CommandSourceStack> context) {
        return context.getSource();
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || player.isSpectator()) {
            return;
        }
        Zone zone = zone(player);
        if (zone == null) {
            return;
        }
        if (!CarpetSettings.allowLimitedCreativeFly.value()) {
            if (isActive(player)) {
                disableFlight(player, false);
            }
            return;
        }
        if (!isActive(player)) {
            return;
        }
        if (!inside(player, zone)) {
            disableFlight(player, true);
            player.sendSystemMessage(CarpetLanguage.forPlayer(player).text("rules.limited_creative_fly.outside")
                    .withStyle(ChatFormatting.RED));
        } else {
            Abilities abilities = player.getAbilities();
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                abilities.flying = true;
                player.onUpdateAbilities();
            }
            if (player.level().getGameTime() % BOUNDARY_REFRESH_TICKS == 0) {
                sendBoundary(player, zone, BOUNDARY_DURATION);
            }
        }
    }

    private static void activate(ServerPlayer player, Zone zone, CarpetLanguage language) {
        Abilities abilities = player.getAbilities();
        abilities.mayfly = true;
        abilities.flying = true;
        player.onUpdateAbilities();
        player.getPersistentData().putBoolean(ACTIVE_KEY, true);
        sendBoundary(player, zone, BOUNDARY_DURATION);
        player.sendSystemMessage(language.text("rules.limited_creative_fly.activated")
                .withStyle(ChatFormatting.GREEN));
    }

    private static void disableFlight(ServerPlayer player, boolean fall) {
        Zone zone = zone(player);
        if (zone != null) {
            clearBoundary(player, zone);
        }
        if (!player.isCreative()) {
            Abilities abilities = player.getAbilities();
            abilities.mayfly = false;
            abilities.flying = false;
            player.onUpdateAbilities();
        }
        if (fall) {
            Vec3 motion = player.getDeltaMovement();
            player.setDeltaMovement(motion.x, -0.08, motion.z);
            player.hurtMarked = true;
        }
        player.getPersistentData().putBoolean(ACTIVE_KEY, false);
    }

    private static void sendBoundary(ServerPlayer player, Zone zone, int duration) {
        if (!player.level().dimension().equals(zone.dimension())) {
            return;
        }
        int centerChunkX = zone.center().getX() >> 4;
        int centerChunkZ = zone.center().getZ() >> 4;
        int minX = (centerChunkX - 1) << 4;
        int maxX = (centerChunkX + 2) << 4;
        int minZ = (centerChunkZ - 1) << 4;
        int maxZ = (centerChunkZ + 2) << 4;
        int minY = player.level().getMinBuildHeight();
        int maxY = player.level().getMaxBuildHeight();

        CompoundTag box = new CompoundTag();
        box.putString("shape", "box");
        box.putString("dim", zone.dimension().location().toString());
        box.putInt("duration", duration);
        box.putInt("color", 0x55FF77AA);
        box.putInt("fill", 0);
        box.putFloat("line", 2.0F);
        box.put("from", vecTag(minX, minY, minZ));
        box.put("to", vecTag(maxX, maxY, maxZ));
        ListTag shapes = new ListTag();
        shapes.add(box);
        PacketDistributor.sendToPlayer(player, new ScarpetShapesPayload(shapes));
    }

    private static void clearBoundary(ServerPlayer player, Zone zone) {
        sendBoundary(player, zone, 1);
    }

    private static ListTag vecTag(double x, double y, double z) {
        ListTag tag = new ListTag();
        tag.add(DoubleTag.valueOf(x));
        tag.add(DoubleTag.valueOf(y));
        tag.add(DoubleTag.valueOf(z));
        return tag;
    }

    private static MutableComponent button(CarpetLanguage language, String key, ChatFormatting color, String command) {
        return Component.literal(language.string(key))
                .withStyle(color)
                .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    private static MutableComponent outside(CarpetLanguage language) {
        return language.text("rules.limited_creative_fly.outside").withStyle(ChatFormatting.RED);
    }

    private static boolean inside(ServerPlayer player, Zone zone) {
        if (!player.level().dimension().equals(zone.dimension())) {
            return false;
        }
        int centerChunkX = zone.center().getX() >> 4;
        int centerChunkZ = zone.center().getZ() >> 4;
        int chunkX = player.blockPosition().getX() >> 4;
        int chunkZ = player.blockPosition().getZ() >> 4;
        return Math.abs(chunkX - centerChunkX) <= 1 && Math.abs(chunkZ - centerChunkZ) <= 1;
    }

    private static boolean isActive(ServerPlayer player) {
        return player.getPersistentData().getBoolean(ACTIVE_KEY);
    }

    private static Zone zone(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        if (!data.contains(CENTER_KEY) || !data.contains(DIMENSION_KEY)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(data.getString(DIMENSION_KEY));
        if (id == null) {
            return null;
        }
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, id);
        return new Zone(dimension, BlockPos.of(data.getLong(CENTER_KEY)));
    }

    private static void writeZone(ServerPlayer player, Zone zone) {
        CompoundTag data = player.getPersistentData();
        data.putLong(CENTER_KEY, zone.center().asLong());
        data.putString(DIMENSION_KEY, zone.dimension().location().toString());
    }

    private static void clearZone(ServerPlayer player) {
        CompoundTag data = player.getPersistentData();
        data.remove(CENTER_KEY);
        data.remove(DIMENSION_KEY);
        data.remove(ACTIVE_KEY);
        PENDING.remove(player.getUUID());
    }

    private record Zone(ResourceKey<Level> dimension, BlockPos center) {
    }
}
