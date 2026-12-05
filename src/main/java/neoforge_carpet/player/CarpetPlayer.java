package neoforge_carpet.player;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.mixin.compat.CreateContraptionMotionAccess;
import neoforge_carpet.settings.CarpetSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BaseCommandBlock;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.block.entity.JigsawBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;

// Player lifecycle adapted from Fabric Carpet and Carpet: NeoForged (see NOTICE.md).
public final class CarpetPlayer extends ServerPlayer {
    private Runnable startPosition = () -> {};
    private final boolean whitelistedAtCreation;
    private boolean loadedPlayerData = true;
    private boolean disconnectScheduled;
    private Boolean refillOverride;
    private FishingCycle autoFishing;
    private boolean shadow;
    private WeakReference<Entity> createDeck;

    public void rememberCreateDeck(Entity carriage) {
        if (createDeck == null || createDeck.get() != carriage) {
            createDeck = new WeakReference<>(carriage);
        }
    }

    public Entity createDeck() {
        if (createDeck == null) {
            return null;
        }
        Entity carriage = createDeck.get();
        if (carriage instanceof CreateContraptionMotionAccess motion && carriage.isAlive()
                && carriage.level() == level() && !isPassenger()
                && carriage.getBoundingBox().inflate(1).intersects(getBoundingBox())) {
            var contact = motion.neoforgeCarpet$deckContacts().get(this);
            if (contact != null && contact.intValue() <= 1 && motion.neoforgeCarpet$canCollideWith(this)) {
                return carriage;
            }
        }
        forgetCreateDeck();
        return null;
    }

    public void forgetCreateDeck() {
        if (createDeck != null) {
            createDeck = null;
            CreatePlayerMotion.stopDeck(this);
        }
    }

    private CarpetPlayer(ServerLevel level, GameProfile profile, ClientInformation client) {
        super(level.getServer(), level, profile, client);
        whitelistedAtCreation = isWhitelistedProfile(server.getPlayerList(), profile);
    }

    public static CarpetPlayer spawn(ServerLevel level, GameProfile profile, Vec3 position, float yaw, float pitch,
                                     GameType gameMode, boolean flying) {
        return place(level, profile, position, yaw, pitch, gameMode, flying, NeoForgeCarpet.fakePlayerClearInventory());
    }

    public static CarpetPlayer restore(ServerLevel level, GameProfile profile, Vec3 position, float yaw, float pitch,
                                       GameType gameMode, boolean flying) {
        String clearMode = NeoForgeCarpet.fakePlayerClearInventory().equals("false")
                ? "false" : NeoForgeCarpet.DEFAULT_FAKE_PLAYER_CLEAR_INVENTORY;
        return place(level, profile, position, yaw, pitch, gameMode, flying, clearMode);
    }

    private static CarpetPlayer place(ServerLevel level, GameProfile profile, Vec3 position, float yaw, float pitch,
                                      GameType gameMode, boolean flying, String clearMode) {
        CarpetPlayer fake = new CarpetPlayer(level, profile, ClientInformation.createDefault());
        boolean missingPlayerData = !fake.whitelistedAtCreation
                && clearMode.equals(NeoForgeCarpet.DEFAULT_FAKE_PLAYER_CLEAR_INVENTORY) && fake.hasNoPlayerDataFiles();
        fake.startPosition = () -> fake.moveTo(position.x, position.y, position.z, yaw, pitch);
        fake.join(false);
        fake.teleportTo(level, position.x, position.y, position.z, yaw, pitch);
        fake.setHealth(fake.getMaxHealth());
        fake.gameMode.changeGameModeForPlayer(gameMode);
        fake.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7f);
        fake.getAbilities().flying = flying;
        // The login and initial gamemode handlers have finished granting any synchronous starter items.
        if ((clearMode.equals("true") || missingPlayerData && !fake.loadedPlayerData) && !fake.hasProtectedInventory()) {
            fake.clearSpawnInventory();
        }
        fake.resetSpawnMotion();
        fake.broadcastPosition();
        return fake;
    }

    private void clearSpawnInventory() {
        List<Pair<EquipmentSlot, ItemStack>> removedEquipment = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!getItemBySlot(slot).isEmpty()) {
                removedEquipment.add(Pair.of(slot, ItemStack.EMPTY));
            }
        }
        getInventory().clearContent();
        getInventory().setChanged();
        if (!removedEquipment.isEmpty()) {
            // A viewer can receive equipment in the spawn packet before the first entity tick.
            // The normal equipment diff can then see empty to empty and never clear the model.
            serverLevel().getChunkSource().broadcast(this, new ClientboundSetEquipmentPacket(getId(), removedEquipment));
        }
    }

    private void resetSpawnMotion() {
        if (CarpetSettings.fakePlayerSpawnNoKnockback.value()) {
            setDeltaMovement(Vec3.ZERO);
            clearFire();
            resetFallDistance();
        }
    }

    private boolean hasNoPlayerDataFiles() {
        Path playerData = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        String uuid = getStringUUID();
        return Files.notExists(playerData.resolve(uuid + ".dat")) && Files.notExists(playerData.resolve(uuid + ".dat_old"));
    }

    public static boolean isWhitelistedProfile(PlayerList players, GameProfile profile) {
        var whitelist = players.getWhiteList();
        if (whitelist.isWhiteListed(profile)) {
            return true;
        }
        for (String name : whitelist.getUserList()) {
            if (profile.getName() != null && profile.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasProtectedInventory() {
        return whitelistedAtCreation || isWhitelistedProfile(server.getPlayerList(), getGameProfile());
    }

    public static CarpetPlayer createShadow(ServerPlayer player) {
        MinecraftServer server = player.server;
        Vec3 position = player.position();
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        boolean sneaking = player.isShiftKeyDown();
        boolean sprinting = player.isSprinting();
        server.getPlayerList().remove(player);
        player.connection.disconnect(Component.translatable("multiplayer.disconnect.duplicate_login"));
        CarpetPlayer shadow = new CarpetPlayer(player.serverLevel(), player.getGameProfile(), player.clientInformation());
        shadow.shadow = true;
        shadow.startPosition = () -> shadow.moveTo(position.x, position.y, position.z, yaw, pitch);
        shadow.setChatSession(player.getChatSession());
        shadow.join(true);
        shadow.setHealth(player.getHealth());
        shadow.connection.teleport(position.x, position.y, position.z, yaw, pitch);
        shadow.gameMode.changeGameModeForPlayer(player.gameMode.getGameModeForPlayer());
        shadow.actions().copyFrom(((ServerPlayerInterface) player).getActionPack());
        shadow.setShiftKeyDown(sneaking);
        shadow.setSprinting(sprinting);
        shadow.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, player.getEntityData().get(DATA_PLAYER_MODE_CUSTOMISATION));
        shadow.getAbilities().flying = player.getAbilities().flying;
        shadow.resetSpawnMotion();
        shadow.broadcastPosition();
        server.getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(
                ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER, shadow));
        return shadow;
    }

    public static CarpetPlayer respawnFake(ServerLevel level, GameProfile profile, ClientInformation client, CarpetPlayer previous) {
        CarpetPlayer player = new CarpetPlayer(level, profile, client);
        player.shadow = previous.shadow;
        return player;
    }

    public boolean isShadow() {
        return shadow;
    }

    boolean canBeSaved() {
        return !disconnectScheduled && isAlive() && !isRemoved() && !shadow && !hasProtectedInventory();
    }

    private void join(boolean transferred) {
        FakePlayerConnection link = new FakePlayerConnection();
        try {
            server.getPlayerList().placeNewPlayer(link, this,
                    new CommonListenerCookie(getGameProfile(), 0, clientInformation(), transferred, ConnectionType.OTHER));
        } catch (RuntimeException error) {
            try {
                disconnect(Component.literal("Fake player could not join"), true);
            } finally {
                link.release();
            }
            throw error;
        }
    }

    private void broadcastPosition() {
        server.getPlayerList().broadcastAll(new ClientboundRotateHeadPacket(this, (byte) (getYHeadRot() * 256 / 360)),
                level().dimension());
        server.getPlayerList().broadcastAll(new ClientboundTeleportEntityPacket(this), level().dimension());
    }

    public void restoreStartingPosition(boolean loadedPlayerData) {
        this.loadedPlayerData = loadedPlayerData;
        startPosition.run();
        startPosition = () -> {};
    }

    public EntityPlayerActionPack actions() {
        return ((ServerPlayerInterface) (ServerPlayer) this).getActionPack();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer viewer
                && BotInventoryMenu.openOnInteract(viewer, this)) {
            return InteractionResult.CONSUME;
        }
        return super.interact(player, hand);
    }

    public boolean refillEnabled() {
        return refillOverride == null ? CarpetSettings.fakePlayerAutoReplenishment.value() : refillOverride;
    }

    public void setRefillEnabled(boolean enabled) {
        refillOverride = enabled;
    }

    Boolean refillOverride() {
        return refillOverride;
    }

    ItemStack refillTemplate(InteractionHand hand) {
        ItemStack held = getItemInHand(hand);
        if (!refillEnabled() || held.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (CarpetSettings.fakePlayerAutoReplenishment.value() && held.getCount() <= held.getMaxStackSize() / 8) {
            BotRestock.replenish(this, hand, held, held.getMaxStackSize() / 2);
        }
        return held.copyWithCount(1);
    }

    void refillHand(InteractionHand hand, ItemStack used) {
        if (!used.isEmpty() && getItemInHand(hand).isEmpty()) {
            BotRestock.replenish(this, hand, used, Integer.MAX_VALUE);
        }
    }

    public void onFishingBite(FishingHook hook) {
        if (!CarpetSettings.fakePlayerAutoFish.value() || fishing != hook || autoFishing != null) {
            return;
        }
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack rod = getItemInHand(hand);
            if (rod.canPerformAction(ItemAbilities.FISHING_ROD_CAST)) {
                autoFishing = new FishingCycle(hook, hand, rod, level().getGameTime() + 5);
                return;
            }
        }
    }

    void cancelAutoFishing() {
        autoFishing = null;
    }

    private void advanceFishing() {
        FishingCycle cycle = autoFishing;
        if (cycle == null) {
            return;
        }
        if (!CarpetSettings.fakePlayerAutoFish.value() || !isAlive() || isSpectator()
                || fishing != cycle.hook || getItemInHand(cycle.hand) != cycle.rod || cycle.rod.isEmpty()) {
            cancelAutoFishing();
            return;
        }
        if (level().getGameTime() < cycle.useAt) {
            return;
        }
        cancelAutoFishing();
        BotRestock.replaceWornTools(this);
        ItemStack rod = getItemInHand(cycle.hand);
        gameMode.useItem(this, serverLevel(), rod, cycle.hand);
        if (cycle.hook != null && fishing == null && getItemInHand(cycle.hand) == rod && !rod.isEmpty()) {
            autoFishing = new FishingCycle(null, cycle.hand, rod, level().getGameTime() + 10);
        }
    }

    private record FishingCycle(FishingHook hook, InteractionHand hand, ItemStack rod, long useAt) {
    }

    @Override
    protected void completeUsingItem() {
        InteractionHand hand = getUsedItemHand();
        ItemStack used = refillTemplate(hand);
        super.completeUsingItem();
        refillHand(hand, used);
    }

    @Override
    public void tick() {
        if (server.getTickCount() % 10 == 0) {
            connection.resetPosition();
            serverLevel().getChunkSource().move(this);
        }
        // Sable's ServerPlayer tick follows client-authoritative movement. The bot's travel solves it on the server.
        Object tracking = SablePlayerTracking.suspend(this);
        try {
            super.tick();
        } finally {
            SablePlayerTracking.resume(this, tracking);
        }
        doTick();
        if (createDeck != null) {
            if (isPassenger() || getDeltaMovement().y > 0.05) {
                forgetCreateDeck();
            } else {
                createDeck();
            }
        }
        advanceFishing();
        SablePlayerTracking.update(this);
    }

    @Override
    public void onEquipItem(EquipmentSlot slot, ItemStack previous, ItemStack stack) {
        if (!isUsingItem()) {
            super.onEquipItem(slot, previous, stack);
        }
    }

    @Override
    public void kill() {
        disconnect(Component.literal("Player stopped"), false);
    }

    void disconnect(Component reason, boolean immediately) {
        if (server.getPlayerList().getPlayer(getUUID()) != this || disconnectScheduled && !immediately) {
            return;
        }
        disconnectScheduled = true;
        Runnable remove = () -> {
            if (server.getPlayerList().getPlayer(getUUID()) == this) {
                shakeOffPlayers();
                connection.onDisconnect(new DisconnectionDetails(reason));
            }
        };
        if (immediately) {
            remove.run();
        } else {
            server.tell(new TickTask(server.getTickCount(), remove));
        }
    }

    private void shakeOffPlayers() {
        if (getVehicle() instanceof Player) {
            stopRiding();
        }
        for (Entity passenger : getIndirectPassengers()) {
            if (passenger instanceof Player) {
                passenger.stopRiding();
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        shakeOffPlayers();
        super.die(cause);
        setHealth(getMaxHealth());
        foodData = new FoodData();
        disconnect(getCombatTracker().getDeathMessage(), false);
    }

    @Override
    public String getIpAddress() {
        return "127.0.0.1";
    }

    @Override
    public boolean allowsListing() {
        return NeoForgeCarpet.allowListingFakePlayers();
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        doCheckFallDamage(0, y, 0, onGround);
    }

    @Override
    public Entity changeDimension(DimensionTransition transition) {
        super.changeDimension(transition);
        if (wonGame) {
            connection.handleClientCommand(
                    new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
        }
        if (connection.player.isChangingDimension()) {
            connection.player.hasChangedDimension();
        }
        return connection.player;
    }

    @Override
    public OptionalInt openMenu(MenuProvider provider, Consumer<RegistryFriendlyByteBuf> extraData) {
        return OptionalInt.empty();
    }

    @Override
    public void openHorseInventory(AbstractHorse horse, Container inventory) {
    }

    @Override
    public void openItemGui(ItemStack stack, InteractionHand hand) {
    }

    @Override
    public void openTextEdit(SignBlockEntity sign, boolean front) {
    }

    @Override
    public void openCommandBlock(CommandBlockEntity block) {
    }

    @Override
    public void openMinecartCommandBlock(BaseCommandBlock commandBlock) {
    }

    @Override
    public void openStructureBlock(StructureBlockEntity block) {
    }

    @Override
    public void openJigsawBlock(JigsawBlockEntity block) {
    }
}
