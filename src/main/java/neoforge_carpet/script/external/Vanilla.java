package neoforge_carpet.script.external;

import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.network.ScarpetShapesPayload;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.script.ScarpetRuntime;
import neoforge_carpet.script.access.ScarpetServerAccess;

import neoforge_carpet.script.access.BiomeInterface;
import neoforge_carpet.script.access.BlockPredicateInterface;
import neoforge_carpet.script.access.BlockStateArgumentInterface;
import neoforge_carpet.script.access.ChunkTicketManagerInterface;
import neoforge_carpet.script.access.CommandDispatcherInterface;
import neoforge_carpet.script.access.EntityInterface;
import neoforge_carpet.script.access.IngredientInterface;
import neoforge_carpet.script.access.InventoryBearerInterface;
import neoforge_carpet.script.access.ItemEntityInterface;
import neoforge_carpet.script.access.LivingEntityInterface;
import neoforge_carpet.script.access.MobEntityInterface;
import neoforge_carpet.script.access.RandomStateVisitorAccessor;
import neoforge_carpet.script.access.RecipeManagerInterface;
import neoforge_carpet.script.access.AbstractContainerMenuInterface;
import neoforge_carpet.script.access.ServerPlayerInteractionManagerInterface;
import neoforge_carpet.script.access.SpawnHelperInnerInterface;
import neoforge_carpet.mixin.scarpet.Objective_scarpetMixin;
import neoforge_carpet.mixin.scarpet.PoiRecord_scarpetMixin;
import neoforge_carpet.mixin.scarpet.Scoreboard_scarpetMixin;
import neoforge_carpet.script.CarpetScriptServer;
import neoforge_carpet.script.EntityEventsGroup;
import neoforge_carpet.script.value.MapValue;
import neoforge_carpet.script.value.StringValue;
import neoforge_carpet.script.value.Value;
import com.mojang.brigadier.CommandDispatcher;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.blocks.BlockInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.level.Ticket;
import net.minecraft.tags.TagKey;
import net.minecraft.util.SortedArraySet;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.PotentialCalculator;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforgespi.language.IModInfo;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public class Vanilla
{
    private static final ThreadLocal<Boolean> SKIP_GENERATION_CHECKS = ThreadLocal.withInitial(() -> false);
    public static void MinecraftServer_forceTick(MinecraftServer server, BooleanSupplier sup)
    {
        ((ScarpetServerAccess) server).neoforgeCarpet$forceTick(sup);
    }

    public static void ChunkMap_relightChunk(ChunkMap chunkMap, ChunkPos pos)
    {
        //((ThreadedAnvilChunkStorageInterface) chunkMap).relightChunk(pos);
    }

    public static Map<String, Integer> ChunkMap_regenerateChunkRegion(ChunkMap chunkMap, List<ChunkPos> requestedChunks)
    {
        return Map.of(); //return ((ThreadedAnvilChunkStorageInterface) chunkMap).regenerateChunkRegion(requestedChunks);
    }

    public static List<Collection<ItemStack>> Ingredient_getRecipeStacks(Ingredient ingredient)
    {
        return ((IngredientInterface) (Object) ingredient).getRecipeStacks();
    }

    public static List<Recipe<?>> RecipeManager_getAllMatching(RecipeManager recipeManager, RecipeType<?> type, ResourceLocation output, RegistryAccess registryAccess)
    {
        return ((RecipeManagerInterface) recipeManager).getAllMatching(type, output, registryAccess);
    }

    public static int NaturalSpawner_MAGIC_NUMBER()
    {
        return 17 * 17;
    }

    public static PotentialCalculator SpawnState_getPotentialCalculator(NaturalSpawner.SpawnState spawnState)
    {
        return ((SpawnHelperInnerInterface) spawnState).getPotentialCalculator();
    }

    public static void Objective_setCriterion(Objective objective, ObjectiveCriteria criterion)
    {
        ((Objective_scarpetMixin) objective).setCriterion(criterion);
    }

    public static Map<ObjectiveCriteria, List<Objective>> Scoreboard_getObjectivesByCriterion(Scoreboard scoreboard)
    {
        return ((Scoreboard_scarpetMixin) scoreboard).getObjectivesByCriterion();
    }

    public static ServerLevelData ServerLevel_getWorldProperties(ServerLevel world)
    {
        return (ServerLevelData) world.getLevelData();
    }

    public static Long2ObjectOpenHashMap<SortedArraySet<Ticket<?>>> ChunkTicketManager_getTicketsByPosition(DistanceManager ticketManager)
    {
        return ((ChunkTicketManagerInterface) ticketManager).getTicketsByPosition();
    }

    public static DensityFunction.Visitor RandomState_getVisitor(RandomState randomState)
    {
        return ((RandomStateVisitorAccessor) (Object) randomState).getVisitor();
    }

    public static CompoundTag BlockInput_getTag(BlockInput blockInput)
    {
        return ((BlockStateArgumentInterface) blockInput).getCMTag();
    }

    public static CarpetScriptServer MinecraftServer_getScriptServer(MinecraftServer server)
    {
        return ScarpetRuntime.get(server);
    }

    public static Biome.ClimateSettings Biome_getClimateSettings(Biome biome)
    {
        return ((BiomeInterface) (Object) biome).getClimateSettings();
    }

    public static ThreadLocal<Boolean> skipGenerationChecks(ServerLevel level)
    { // not sure does vanilla care at all - needs checking
        return SKIP_GENERATION_CHECKS;
    }

    public static void sendScarpetShapesDataToPlayer(ServerPlayer player, ListTag data) {
        if (Carpet.isValidCarpetPlayer(player)) {
            PacketDistributor.sendToPlayer(player, new ScarpetShapesPayload(data));
        }
    }

    public static int MinecraftServer_getRunPermissionLevel(MinecraftServer server)
    {
        return switch (NeoForgeCarpet.scriptExecutionPermission()) {
            case "true", "false" -> 0;
            case "ops" -> 2;
            default -> Integer.parseInt(NeoForgeCarpet.scriptExecutionPermission());
        };
    }

    public static int [] MinecraftServer_getReleaseTarget(MinecraftServer server)
    {
        return new int[]{1, 21, 1};
    }

    public static boolean isDevelopmentEnvironment()
    {
        return !FMLLoader.isProduction();
    }

    public static MapValue getServerMods(MinecraftServer server)
    {
        Map<Value, Value> ret = new HashMap<>();
        for (IModInfo mod : ModList.get().getMods())
        {
            ret.put(new StringValue(mod.getModId()), new StringValue(mod.getVersion().toString()));
        }
        return MapValue.wrap(ret);
    }

    public static LevelStorageSource.LevelStorageAccess MinecraftServer_storageSource(MinecraftServer server)
    {
        return ((ScarpetServerAccess) server).neoforgeCarpet$getWorldStorage();
    }

    public static BlockPos ServerPlayerGameMode_getCurrentBlockPosition(ServerPlayerGameMode gameMode)
    {
        return ((ServerPlayerInteractionManagerInterface) gameMode).getCurrentBreakingBlock();
    }

    public static int ServerPlayerGameMode_getCurrentBlockBreakingProgress(ServerPlayerGameMode gameMode)
    {
        return ((ServerPlayerInteractionManagerInterface) gameMode).getCurrentBlockBreakingProgress();
    }

    public static void ServerPlayerGameMode_setBlockBreakingProgress(ServerPlayerGameMode gameMode, int progress)
    {
        ((ServerPlayerInteractionManagerInterface) gameMode).setBlockBreakingProgress(progress);
    }

    public static boolean ServerPlayer_isInvalidEntityObject(ServerPlayer player)
    {
        return player.isRemoved() || player.server.getPlayerList().getPlayer(player.getUUID()) != player;
    }

    public static String ServerPlayer_getLanguage(ServerPlayer player)
    {
        return player.clientInformation().language();
    }

    public static GoalSelector Mob_getAI(Mob mob, boolean target)
    {
        return ((MobEntityInterface) mob).getAI(target);
    }

    public static Map<String, Goal> Mob_getTemporaryTasks(Mob mob)
    {
        return ((MobEntityInterface) mob).getTemporaryTasks();
    }

    public static void Mob_setPersistence(Mob mob, boolean what)
    {
        ((MobEntityInterface) mob).setPersistence(what);
    }

    public static EntityEventsGroup Entity_getEventContainer(Entity entity)
    {
        return ((EntityInterface) entity).getEventContainer();
    }

    public static boolean Entity_isPermanentVehicle(Entity entity)
    {
        return ((EntityInterface) entity).isPermanentVehicle();
    }

    public static void Entity_setPermanentVehicle(Entity entity, boolean permanent)
    {
        ((EntityInterface) entity).setPermanentVehicle(permanent);
    }

    public static int Entity_getPortalTimer(Entity entity)
    {
        return ((EntityInterface) entity).getPortalTimer();
    }

    public static void Entity_setPortalTimer(Entity entity, int amount)
    {
        ((EntityInterface) entity).setPortalTimer(amount);
    }

    public static int Entity_getPublicNetherPortalCooldown(Entity entity)
    {
        return ((EntityInterface) entity).getPublicNetherPortalCooldown();
    }

    public static void Entity_setPublicNetherPortalCooldown(Entity entity, int what)
    {
        ((EntityInterface) entity).setPublicNetherPortalCooldown(what);
    }

    public static int ItemEntity_getPickupDelay(ItemEntity entity)
    {
        return ((ItemEntityInterface) entity).getPickupDelayCM();
    }

    public static boolean LivingEntity_isJumping(LivingEntity entity)
    {
        return ((LivingEntityInterface) entity).isJumpingCM();
    }

    public static void LivingEntity_setJumping(LivingEntity entity)
    {
        ((LivingEntityInterface) entity).doJumpCM();
    }

    public static Container AbstractHorse_getInventory(AbstractHorse horse)
    {
        return ((InventoryBearerInterface) horse).getCMInventory();
    }

    public static DataSlot AbstractContainerMenu_getDataSlot(AbstractContainerMenu handler, int index)
    {
        return ((AbstractContainerMenuInterface) handler).getDataSlot(index);
    }

    public static void CommandDispatcher_unregisterCommand(CommandDispatcher<CommandSourceStack> dispatcher, String name)
    {
        ((CommandDispatcherInterface) dispatcher).carpet$unregister(name);
    }

    public static boolean MinecraftServer_doScriptsAutoload(MinecraftServer server)
    {
        return NeoForgeCarpet.scriptsAutoload();
    }

    public static void MinecraftServer_notifyPlayersCommandsChanged(MinecraftServer server)
    {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!(player instanceof CarpetPlayer)) {
                server.getCommands().sendCommands(player);
            }
        }
    }

    public static boolean ScriptServer_scriptOptimizations(MinecraftServer scriptServer)
    {
        return neoforge_carpet.settings.CarpetSettings.scriptsOptimization.value();
    }

    public static boolean ScriptServer_scriptDebugging(MinecraftServer server)
    {
        return neoforge_carpet.settings.CarpetSettings.scriptsDebugging.value();
    }

    public static boolean ServerPlayer_canScriptACE(CommandSourceStack player)
    {
        return NeoForgeCarpet.permits(player, NeoForgeCarpet.scriptExecutionPermission());
    }

    public static boolean ServerPlayer_canScriptGeneral(CommandSourceStack player)
    {
        return NeoForgeCarpet.permits(player, NeoForgeCarpet.scriptCommandPermission());
    }

    public static int MinecraftServer_getFillLimit(MinecraftServer server)
    {
        return server.getGameRules().getInt(GameRules.RULE_COMMAND_MODIFICATION_BLOCK_LIMIT);
    }

    public static int PoiRecord_getFreeTickets(PoiRecord record)
    {
        return ((PoiRecord_scarpetMixin) record).getFreeTickets();
    }

    public static void PoiRecord_callAcquireTicket(PoiRecord record)
    {
        ((PoiRecord_scarpetMixin) record).callAcquireTicket();
    }

    public record BlockPredicatePayload(BlockState state, TagKey<Block> tagKey, Map<Value, Value> properties, CompoundTag tag) {
        public static BlockPredicatePayload of(Predicate<BlockInWorld> blockPredicate)
        {
            BlockPredicateInterface predicateData = (BlockPredicateInterface) blockPredicate;
            return new BlockPredicatePayload(predicateData.getCMBlockState(), predicateData.getCMBlockTagKey(), predicateData.getCMProperties(), predicateData.getCMDataTag());
        }
    }
}
