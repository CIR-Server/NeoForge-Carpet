package neoforge_carpet.settings;

import neoforge_carpet.rules.commands.FastTravelSpawning;
import neoforge_carpet.rules.commands.PerimeterSpawning;
import net.minecraft.commands.CommandSourceStack;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Carpet rule registry.
 *
 * <p>Every rule exists as a static {@link Setting}; {@link #define} attaches the
 * NeoForge server configuration entries. NeoForge loads the config when the world
 * starts, using a world override if present. {@code setDefault} saves a startup
 * value and {@code removeDefault} restores the built-in default.</p>
 */
public final class CarpetSettings {
    private static final List<String> COMMAND = List.of("command");
    private static final List<String> CREATIVE = List.of("creative");
    private static final List<String> SURVIVAL = List.of("survival");
    private static final List<String> FEATURE = List.of("feature");
    private static final List<String> APOTHEOSIS = List.of("feature", "apotheosis");
    private static final List<String> TNT = List.of("tnt");
    private static final List<String> BUGFIX = List.of("bugfix");
    private static final List<String> OPTIMIZATION = List.of("optimization");
    private static final List<String> CLIENT = List.of("client");
    private static final List<String> SCARPET = List.of("scarpet");
    private static final List<String> BOT = List.of("command", "bot");
    private static final String[] MOD_COMMAND_PERMISSION_OPTIONS = {"true", "ops", "1", "2", "3", "4"};
    public static final String NO_PLAYER_NAME_AFFIX = "#none";

    // Existing NeoForge Carpet rules. Key names are unchanged so stored configs survive.
    public static final Setting<Boolean> hopperCounters =
            Setting.bool("hopperCounters", List.of("command", "creative", "feature"), "rules.hopper_description", false);
    // Ported from the Codex side of the merge; the key stays top-level to preserve stored configs.
    public static final Setting<Boolean> explosionNoBlockDamage =
            Setting.bool("explosionNoBlockDamage", List.of("creative", "tnt"),
                    "rules.explosion_no_block_damage", false);
    public static final Setting<String> commandPlayer =
            Setting.permission("commandPlayer", COMMAND, "rules.command_player_description", "ops");
    public static final Setting<String> commandBot =
            Setting.permission("commandBot", BOT, "rules.command_bot_description", "ops");
    public static final Setting<String> commandDistance =
            Setting.permission("commandDistance", COMMAND, "rules.command_distance_description", "true");
    public static final Setting<String> commandScript =
            Setting.permission("commandScript", COMMAND, "rules.command_script_description", "true");
    public static final Setting<String> commandScriptACE =
            Setting.permission("commandScriptACE", COMMAND, "rules.script_ace_description", "ops");
    public static final Setting<Boolean> scriptsAutoload =
            Setting.bool("scriptsAutoload", COMMAND, "rules.scripts_autoload_description", true);
    public static final Setting<Boolean> allowSpawningOfflinePlayers =
            Setting.bool("allowSpawningOfflinePlayers", COMMAND, "rules.offline_players_description", true);
    public static final Setting<String> allowSpawningCreativePlayers =
            Setting.permission("allowSpawningCreativePlayers", COMMAND,
                    "rules.allow_spawning_creative_players", "false",
                    "false", "ops", "4", "3", "2", "1");
    public static final Setting<Boolean> allowSpawningWhitelistedPlayers =
            Setting.bool("allowSpawningWhitelistedPlayers", COMMAND, "rules.whitelisted_players_description", false);
    public static final Setting<Boolean> allowListingFakePlayers =
            Setting.bool("allowListingFakePlayers", COMMAND, "rules.list_fake_players_description", false);
    public static final Setting<String> fakePlayerClearInventory =
            Setting.text("fakePlayerClearInventory", COMMAND, "rules.fake_inventory_clear_description",
                    "firstSpawn", true, "false", "firstSpawn", "true");
    public static final String NO_DEFAULT_TEAM = "#none";
    public static final Setting<String> ftbDefaultTeam =
            Setting.text("ftbDefaultTeam", COMMAND, "rules.ftb_default_team", NO_DEFAULT_TEAM, false, NO_DEFAULT_TEAM);
    public static final Setting<String> fakePlayerJoinTeams =
            Setting.permission("fakePlayerJoinTeams", BOT, "rules.fake_player_join_teams", "ops",
                    MOD_COMMAND_PERMISSION_OPTIONS);
    public static final Setting<String> fakePlayerNamePrefix =
            Setting.text("fakePlayerNamePrefix", BOT, "rules.fake_name_prefix_description",
                    NO_PLAYER_NAME_AFFIX, CarpetSettings::parsePlayerNameAffix, NO_PLAYER_NAME_AFFIX, "bot_");
    public static final Setting<String> fakePlayerNameSuffix =
            Setting.text("fakePlayerNameSuffix", BOT, "rules.fake_name_suffix_description",
                    NO_PLAYER_NAME_AFFIX, CarpetSettings::parsePlayerNameAffix, NO_PLAYER_NAME_AFFIX, "_fake");
    public static final Setting<Boolean> openFakePlayerInventory =
            Setting.bool("openFakePlayerInventory", BOT, "rules.open_fake_inventory_description", true);
    public static final Setting<String> openFakePlayerEnderChest =
            Setting.text("openFakePlayerEnderChest", BOT, "rules.open_fake_ender_chest_description",
                    "false", true, "false", "true", "ender_chest");
    public static final Setting<Boolean> fakePlayerResident =
            Setting.bool("fakePlayerResident", BOT, "rules.fake_resident_description", false);
    public static final Setting<Boolean> fakePlayerReloadAction =
            Setting.bool("fakePlayerReloadAction", BOT, "rules.fake_reload_action_description", false);
    public static final Setting<Boolean> fakePlayerAutoReplenishment =
            Setting.bool("fakePlayerAutoReplenishment", BOT, "rules.fake_auto_replenishment_description", false);
    public static final Setting<Boolean> fakePlayerAutoReplenishmentFromShulkerBox =
            Setting.bool("fakePlayerAutoReplenishmentFromShulkerBox", BOT,
                    "rules.fake_shulker_replenishment_description", false);
    public static final Setting<Boolean> fakePlayerAutoFish =
            Setting.bool("fakePlayerAutoFish", BOT, "rules.fake_auto_fish_description", false);
    public static final Setting<Boolean> fakePlayerAutoReplaceTool =
            Setting.bool("fakePlayerAutoReplaceTool", BOT, "rules.fake_auto_replace_tool_description", false);
    public static final Setting<Boolean> fakePlayerSpawnNoKnockback =
            Setting.bool("fakePlayerSpawnNoKnockback", BOT, "rules.fake_spawn_no_knockback_description", false);

    public static final Setting<String> stackableShulkerBoxes =
            Setting.text("stackableShulkerBoxes", List.of("survival", "feature"), "rules.stackable_shulker_boxes",
                    "false", CarpetSettings::parseShulkerBoxLimit, "false", "true", "16", "64");
    public static final Setting<Boolean> compressedEggs =
            Setting.bool("compressedEggs", FEATURE, "rules.compressed_eggs_description", false);
    public static final Setting<Boolean> compressedPearl =
            Setting.bool("compressedPearl", FEATURE, "rules.compressed_pearl_description", false);
    public static final Setting<Boolean> compressedBucket =
            Setting.bool("compressedBucket", FEATURE, "rules.compressed_bucket_description", false);
    public static final Setting<Boolean> tripwireDupeReintroduced =
            Setting.bool("tripwireDupeReintroduced", FEATURE, "rules.tripwire_dupe_description", true);

    public static final Setting<String> limitedPVPDamage =
            Setting.text("limitedPVPDamage", FEATURE, "rules.limited_pvp_damage",
                    "false", true, "false", "300", "200", "150", "100", "80", "60", "40");
    public static final Setting<String> pvpControl =
            Setting.text("PVPcontrol", FEATURE, "rules.pvp_control", "false", true, "false", "ops", "true");
    public static final Setting<Boolean> disablePVP =
            Setting.bool("disablePVP", FEATURE, "rules.disable_pvp", false);

    // Easy rules.
    public static final Setting<String> commandSpawn =
            Setting.permission("commandSpawn", COMMAND, "rules.command_spawn_description", "ops");
    public static final Setting<String> commandLog =
            Setting.permission("commandLog", COMMAND, "rules.command_log_description", "true");
    public static final Setting<String> commandTp =
            Setting.permission("commandTp", COMMAND, "rules.command_tp_description", "2",
                    "ops", "4", "3", "2", "1", "true");
    public static final Setting<String> commandTellraw =
            Setting.permission("commandTellraw", COMMAND, "rules.command_tellraw_description", "2",
                    "ops", "4", "3", "2", "1", "true");
    public static final Setting<String> commandTitle =
            Setting.permission("commandTitle", COMMAND, "rules.command_title_description", "2",
                    "ops", "4", "3", "2", "1", "true");
    public static final Setting<String> commandSay =
            Setting.permission("commandSay", COMMAND, "rules.command_say_description", "2",
                    "ops", "4", "3", "2", "1", "true");
    public static final Setting<String> commandPlaysound =
            Setting.permission("commandPlaysound", COMMAND, "rules.command_playsound_description", "2",
                    "ops", "4", "3", "2", "1", "true");
    public static final Setting<String> commandStopsound =
            Setting.permission("commandStopsound", COMMAND, "rules.command_stopsound_description", "self",
                    "self", "true", "ops", "4", "3", "2", "1");
    public static final Setting<String> commandItemCleanup =
            Setting.permission("commandItemCleanup", COMMAND, "rules.command_item_cleanup_description", "ops",
                    "ops", "true", "1", "2", "3", "4");
    public static final Setting<String> commandExperienceCleanup =
            Setting.permission("commandExperienceCleanup", COMMAND, "rules.command_experience_cleanup_description", "ops",
                    "ops", "true", "1", "2", "3", "4");
    public static final Setting<String> announceSettingChanges =
            Setting.text("announceSettingChanges", COMMAND, "rules.announce_setting_changes", "false",
                    true, "true", "ops", "false");
    public static final Setting<String> commandLifeTime =
            Setting.permission("commandLifeTime", COMMAND, "rules.command_lifetime", "ops");
    public static final Setting<String> commandDynamicRemove =
            Setting.text("commandDynamicRemove", COMMAND, "rules.command_dynamic_remove", "ops",
                    true, "true", "ops", "1", "2", "3", "4");
    public static final Setting<String> commandDynamicQuery =
            Setting.text("commandDynamicQuery", COMMAND, "rules.command_dynamic_query", "true",
                    true, "true", "ops", "1", "2", "3", "4");
    public static final Setting<Boolean> createBetterMechanicalArm =
            Setting.bool("createBetterMechanicalArm", List.of("optimization", "create"), "rules.better_mechanical_arm", false);
    public static final Setting<Boolean> createBetterFunnel =
            Setting.bool("createBetterFunnel", List.of("optimization", "create"), "rules.better_funnel", false);
    public static final Setting<Boolean> createBetterChute =
            Setting.bool("createBetterChute", List.of("optimization", "create"), "rules.better_chute", false);
    public static final Setting<Boolean> createBetterFluidNetwork =
            Setting.bool("createBetterFluidNetwork", List.of("optimization", "create"), "rules.better_fluid_network", false);
    public static final Setting<Boolean> createBetterMovingDeployer =
            Setting.bool("createBetterMovingDeployer", List.of("optimization", "create"), "rules.better_moving_deployer", false);
    public static final String LEGACY_AE2_ANCHOR_KEY = "ae2SpatialAnchorNoSpawning";
    public static final Setting<Boolean> ae2SpatialAnchorLazyMobs =
            Setting.bool("ae2SpatialAnchorLazyMobs", List.of("feature", "ae2"),
                    "rules.ae2_spatial_anchor_lazy_mobs", false);
    public static final Setting<Boolean> appgenBetterFluxCell =
            Setting.bool("appgenBetterFluxCell", List.of("optimization", "appgen"), "rules.appgen_better_flux_cell", false);
    public static final Setting<Boolean> createSeatMobOptimization =
            Setting.bool("createSeatMobOptimization", List.of("optimization", "create"), "rules.create_seat_mob_optimization", false);
    public static final Setting<Boolean> createCoveredBeltOptimization =
            Setting.bool("createCoveredBeltOptimization", List.of("optimization", "create"), "rules.create_covered_belt_optimization", false);
    public static final Setting<Boolean> createBearingCollisionOptimization =
            Setting.bool("createBearingCollisionOptimization", List.of("optimization", "create"), "rules.create_bearing_collision_optimization", false);
    public static final Setting<Boolean> createBetterBoiler =
            Setting.bool("createBetterBoiler", List.of("optimization", "create"), "rules.create_better_boiler", false);
    public static final Setting<Boolean> createTrainIntersectionProtection =
            Setting.bool("createTrainIntersectionProtection", List.of("feature", "create"),
                    "rules.create_train_intersection_protection", false);
    public static final Setting<Boolean> createEjectorRangeCheck =
            Setting.bool("createEjectorRangeCheck", List.of("feature", "create"),
                    "rules.create_ejector_range_check", true);
    public static final Setting<String> createContraptionSpeedLimit =
            Setting.text("createContraptionSpeedLimit", List.of("feature", "create"),
                    "rules.create_contraption_speed_limit", "false", CarpetSettings::parseOptionalLimit,
                    "false", "16", "32", "64", "128", "256");
    public static final Setting<Boolean> sablePreventPlotyardTeleport =
            Setting.bool("sablePreventPlotyardTeleport", List.of("feature", "sable"),
                    "rules.sable_prevent_plotyard_teleport", true);
    public static final Setting<Boolean> sablePreventAssemblyDuplication =
            Setting.bool("sablePreventAssemblyDuplication", List.of("feature", "sable"),
                    "rules.sable_prevent_assembly_duplication", true);
    public static final Setting<Boolean> sableSafeRespawn =
            Setting.bool("sableSafeRespawn", List.of("feature", "sable"),
                    "rules.sable_safe_respawn", true);
    public static final Setting<Boolean> sablePreserveDisplayLinks =
            Setting.bool("sablePreserveDisplayLinks", List.of("feature", "sable"),
                    "rules.sable_preserve_display_links", true);
    public static final Setting<String> sableAssemblyBlockLimit =
            Setting.text("sableAssemblyBlockLimit", List.of("feature", "sable"),
                    "rules.sable_assembly_block_limit", "false", CarpetSettings::parseOptionalLimit,
                    "false", "1024", "4096", "16384", "65536");
    public static final Setting<String> sableMaxActiveStructures =
            Setting.text("sableMaxActiveStructures", List.of("feature", "sable"),
                    "rules.sable_max_active_structures", "false", CarpetSettings::parseOptionalLimit,
                    "false", "16", "32", "64", "128");
    public static final Setting<Boolean> createTransferCounters =
            Setting.bool("createTransferCounters", List.of("command", "create"), "rules.create_transfer_counters", false);
    public static final Setting<String> createContraptionOverflow =
            Setting.text("createContraptionOverflow", List.of("feature", "create"), "rules.create_contraption_overflow",
                    "drop", true, "drop", "pause", "voidSameId");
    public static final Setting<Boolean> createContraptionDrillStoneHardness =
            Setting.bool("createContraptionDrillStoneHardness", List.of("feature", "create"),
                    "rules.create_contraption_drill_stone_hardness", false);
    public static final Setting<Boolean> createContraptionDrillRemovesLava =
            Setting.bool("createContraptionDrillRemovesLava", List.of("feature", "create"),
                    "rules.create_contraption_drill_removes_lava", false);
    public static final Setting<Boolean> createDeployerKeepsGantryScaffolding =
            Setting.bool("createDeployerKeepsGantryScaffolding", List.of("feature", "create"),
                    "rules.create_deployer_keeps_gantry_scaffolding", false);
    public static final Setting<Boolean> cataclysmLaserRangeLimit =
            Setting.bool("cataclysmLaserRangeLimit", BUGFIX, "rules.cataclysm_laser_range_limit", true);
    public static final Setting<String> ceiGemCutAllowance =
            Setting.text("ceiGemCutAllowance", List.of("feature", "create"),
                    "rules.cei_gem_cut_allowance", "perfect", true,
                    "false", "chipped", "flawed", "normal", "flawless", "perfect");
    public static final Setting<Boolean> ceiPrinterNoExperienceCost =
            Setting.bool("ceiPrinterNoExperienceCost", List.of("feature", "create"),
                    "rules.cei_printer_no_experience_cost", false).requirePermission(4);
    public static final Setting<Boolean> ceiLightningMoreSuperExperienceBlocks =
            Setting.bool("ceiLightningMoreSuperExperienceBlocks", List.of("feature", "create"),
                    "rules.cei_lightning_more_super_experience_blocks", false);
    public static final Setting<Boolean> createDieselUndergroundOilInfinite =
            Setting.bool("createDieselUndergroundOilInfinite", List.of("feature", "create"),
                    "rules.create_diesel_underground_oil_infinite", false);
    public static final Setting<String> createDieselDistillationEfficiency =
            Setting.text("createDieselDistillationEfficiency", List.of("feature", "create"),
                    "rules.create_diesel_distillation_efficiency", "1x", true,
                    "1x", "2x", "4x", "8x");
    public static final Setting<Boolean> ccaBlazeExtinguishAfterSuperheat =
            Setting.bool("ccaBlazeExtinguishAfterSuperheat", List.of("feature", "create"),
                    "rules.cca_blaze_extinguish_after_superheat", false);
    public static final Setting<Boolean> ccaBlazeClearFluidOnExtinguish =
            Setting.bool("ccaBlazeClearFluidOnExtinguish", List.of("feature", "create"),
                    "rules.cca_blaze_clear_fluid_on_extinguish", true);
    public static final Setting<Boolean> physicsStructureBedsDisabled =
            Setting.bool("physicsStructureBedsDisabled", List.of("feature", "create"),
                    "rules.physics_structure_beds_disabled", false);
    public static final Setting<Boolean> allowLimitedCreativeFly =
            Setting.bool("allowLimitedCreativeFly", List.of("feature"),
                    "rules.allow_limited_creative_fly", false);
    public static final Setting<Boolean> carryOnSpectatorNoCarry =
            Setting.bool("carryOnSpectatorNoCarry", List.of("feature", "create"),
                    "rules.carry_on_spectator_no_carry", true);
    public static final Setting<Boolean> apothBossGuard =
            Setting.bool("apothBossGuard", List.of("feature", "survival", "apotheosis"),
                    "rules.apoth_boss_guard", false);
    public static final Setting<Boolean> apothInvaderExtraMaterial =
            Setting.bool("apothInvaderExtraMaterial", APOTHEOSIS,
                    "rules.apoth_invader_extra_material", false);
    public static final Setting<Boolean> apothInvaderSpawnDisabled =
            Setting.bool("apothInvaderSpawnDisabled", APOTHEOSIS,
                    "rules.apoth_invader_spawn_disabled", false);
    public static final Setting<Boolean> apothInvaderCataclysmDisabled =
            Setting.bool("apothInvaderCataclysmDisabled", APOTHEOSIS,
                    "rules.apoth_invader_cataclysm_disabled", false);
    public static final Setting<String> apothInvaderSpawnInModdedDimensions =
            Setting.text("apothInvaderSpawnInModdedDimensions", APOTHEOSIS,
                    "rules.apoth_invader_spawn_in_modded_dimensions", "default", true,
                    "false", "default", "true");
    public static final Setting<String> apothInvaderSpawnNearHavenDisabled =
            Setting.text("apothInvaderSpawnNearHavenDisabled", APOTHEOSIS,
                    "rules.apoth_invader_spawn_near_haven_disabled", "false", true,
                    "false", "overworld", "true");
    public static final Setting<String> apothInvaderNoModWeapon =
            Setting.text("apothInvaderNoModWeapon", APOTHEOSIS,
                    "rules.apoth_invader_no_mod_weapon", "false", false, "false", "true");
    public static final Setting<String> apothInvaderNoModArmor =
            Setting.text("apothInvaderNoModArmor", APOTHEOSIS,
                    "rules.apoth_invader_no_mod_armor", "false", false, "false", "true");
    public static final Setting<Boolean> enderDragonMobDamage =
            Setting.bool("enderDragonMobDamage", FEATURE, "rules.ender_dragon_mob_damage", false);
    public static final Setting<Boolean> playerHeadDrop =
            Setting.bool("playerHeadDrop", FEATURE, "rules.player_head_drop", false);
    public static final Setting<Boolean> thunderstormCreeperSpawn =
            Setting.bool("thunderstormCreeperSpawn", List.of("feature"),
                    "rules.thunderstorm_creeper_spawn", false);
    public static final Setting<Boolean> thunderstormCreeperLightning =
            Setting.bool("thunderstormCreeperLightning", List.of("feature"),
                    "rules.thunderstorm_creeper_lightning", false);
    public static final Setting<Boolean> createCannonNoConsume =
            Setting.bool("createCannonNoConsume", List.of("feature", "create"),
                    "rules.create_cannon_no_consume", false);
    public static final Setting<Boolean> oreDropLimit =
            Setting.bool("oreDropLimit", List.of("feature"),
                    "rules.ore_drop_limit", true);
    public static final Setting<Boolean> infernalMobsBossBar =
            Setting.bool("infernalMobsBossBar", List.of("client", "infernalmobs"), "rules.infernal_boss_bar", true);
    public static final Setting<String> maxHealthBreakLimit =
            Setting.text("maxHealthBreakLimit", FEATURE, "rules.max_health_break_limit", "false", true,
                    "true", "4096", "2048", "false");
    public static final Setting<String> bossMoreExperience =
            Setting.text("bossMoreExperience", FEATURE, "rules.boss_more_experience", "false", true,
                    "false", "2x", "4x", "8x", "16x");
    public static final Setting<String> commandSpark =
            Setting.permission("commandSpark", COMMAND, "rules.command_spark", "ops",
                    "true", "ops", "1", "2", "3", "4");
    public static final Setting<Boolean> ironGolemRandomArmor =
            Setting.bool("ironGolemRandomArmor", List.of("feature"),
                    "rules.iron_golem_random_armor", false);
    public static final Setting<String> mobSpawnNetheriteGear =
            Setting.text("mobSpawnNetheriteGear", List.of("feature"),
                    "rules.mob_spawn_netherite_gear", "false", true,
                    "false", "exceptNether", "true");
    public static final Setting<Boolean> ironGolemRageDamage =
            Setting.bool("ironGolemRageDamage", List.of("feature"),
                    "rules.iron_golem_rage_damage", false);
    public static final Setting<Boolean> apothBossDungeonDisabled =
            Setting.bool("apothBossDungeonDisabled", APOTHEOSIS,
                    "rules.apoth_boss_dungeon_disabled", false);
    public static final Setting<Boolean> apothBossSpawnerBreakable =
            Setting.bool("apothBossSpawnerBreakable", APOTHEOSIS,
                    "rules.apoth_boss_spawner_breakable", false);
    public static final Setting<Boolean> preventLootOverflow =
            Setting.bool("preventLootOverflow", List.of("feature"),
                    "rules.prevent_loot_overflow", false);
    public static final Setting<String> allowSpectator =
            Setting.permission("allowSpectator", List.of("command", "feature"),
                    "rules.allow_spectator", "ops", "true", "ops", "4", "3", "2", "1");
    public static final Setting<String> createTrainControlPermission =
            Setting.text("createTrainControlPermission", List.of("command", "create"), "rules.create_train_control_permission",
                    "true", true, "true", "owner", "ops");
    public static final Setting<String> cirCleanup =
            cirPermission("cirCleanup", "rules.cir_cleanup", "1");
    public static final Setting<String> cirForceCleanup =
            cirPermission("cirForceCleanup", "rules.cir_force_cleanup", "4");
    public static final Setting<String> cirSetHome =
            cirPermission("cirSetHome", "rules.cir_set_home", "4");
    public static final Setting<String> cirRedstoneLinkOptimization =
            cirPermission("cirRedstoneLinkOptimization", "rules.cir_redstone_link_optimization", "4");
    public static final Setting<String> cirQuantumScan =
            cirPermission("cirQuantumScan", "rules.cir_quantum_scan", "4");
    public static final Setting<Boolean> lifeTimeTrackerConsidersMobcap =
            Setting.bool("lifeTimeTrackerConsidersMobcap", COMMAND, "rules.lifetime_considers_mobcap", false);
    public static final Setting<String> commandProfile =
            Setting.permission("commandProfile", COMMAND, "rules.command_profile_description", "1",
                    "true", "ops", "1", "2", "3", "4");
    public static final Setting<String> commandInfo =
            Setting.permission("commandInfo", COMMAND, "rules.command_info_description", "true");
    public static final Setting<String> commandPerimeterInfo =
            Setting.permission("commandPerimeterInfo", COMMAND, "rules.command_perimeter_info_description", "true");
    public static final Setting<String> commandDraw =
            Setting.permission("commandDraw", COMMAND, "rules.command_draw_description", "ops");
    public static final Setting<String> commandTrackAI =
            Setting.permission("commandTrackAI", COMMAND, "rules.command_track_ai_description", "ops");
    public static final Setting<String> commandTick =
            Setting.text("commandTick", COMMAND, "rules.command_tick_description", "2", true,
                    "true", "ops", "1", "2", "3", "4");
    public static final Setting<String> commandLocate =
            Setting.text("commandLocate", COMMAND, "rules.command_locate_description", "ops", true,
                    "true", "ops", "4", "3", "2", "1");
    public static final Setting<String> coeLocate =
            Setting.permission("coeLocate", List.of("command", "create"), "rules.coe_locate", "ops",
                    MOD_COMMAND_PERMISSION_OPTIONS);
    public static final Setting<String> cdgOilLocate =
            Setting.permission("cdgOilLocate", List.of("command", "create"), "rules.cdg_oil_locate", "ops",
                    MOD_COMMAND_PERMISSION_OPTIONS);
    public static final Setting<Integer> perfPermissionLevel =
            Setting.integer("perfPermissionLevel", CREATIVE, "rules.perf_permission_level_description", 4, 0, 4, "2", "4");
    public static final Setting<Boolean> scriptsDebugging =
            Setting.bool("scriptsDebugging", SCARPET, "rules.scripts_debugging_description", false);
    public static final Setting<Boolean> scriptsOptimization =
            Setting.bool("scriptsOptimization", SCARPET, "rules.scripts_optimization_description", true);
    public static final Setting<String> scriptsAppStore =
            Setting.text("scriptsAppStore", SCARPET, "rules.scripts_app_store_description",
                    "gnembon/scarpet/contents/programs", false);
    public static final Setting<Boolean> carpets =
            Setting.bool("carpets", SURVIVAL, "rules.carpets_description", false);
    public static final Setting<Boolean> allowWorldEditInSurvival =
            Setting.bool("allowWorldEditInSurvival", SURVIVAL, "rules.allow_worldedit_in_survival_description", false);
    public static final Setting<Boolean> allowCompassTp =
            Setting.bool("allowCompassTp", SURVIVAL, "rules.allow_compass_tp_description", false);
    public static final Setting<String> customMOTD =
            Setting.text("customMOTD", CREATIVE, "rules.custom_motd_description", "_", false, "_");
    public static final Setting<Integer> pingPlayerListLimit =
            Setting.integer("pingPlayerListLimit", CREATIVE, "rules.ping_player_list_limit_description",
                    12, 0, 1000, "0", "12", "20", "40");
    public static final Setting<Boolean> persistentParrots =
            Setting.bool("persistentParrots", List.of("survival", "feature"), "rules.persistent_parrots_description", false);
    public static final Setting<Boolean> tntPrimerMomentumRemoved =
            Setting.bool("tntPrimerMomentumRemoved", List.of("creative", "tnt"),
                    "rules.tnt_primer_momentum_removed_description", false);
    public static final Setting<Boolean> optimizedTNT =
            Setting.bool("optimizedTNT", TNT, "rules.optimized_tnt_description", false);
    public static final Setting<Double> tntRandomRange =
            Setting.decimal("tntRandomRange", TNT, "rules.tnt_random_range_description",
                    -1.0, -1.0, Float.MAX_VALUE, value -> value == -1.0 || value >= 0.0, "-1", "0", "0.5", "1");
    public static final Setting<Double> hardcodeTNTangle =
            Setting.decimal("hardcodeTNTangle", TNT, "rules.hardcode_tnt_angle_description", -1.0, -1.0, 360.0, "-1");
    public static final Setting<Boolean> tntDoNotUpdate =
            Setting.bool("tntDoNotUpdate", List.of("creative", "tnt"), "rules.tnt_do_not_update_description", false);
    public static final Setting<Boolean> movableAmethyst =
            Setting.bool("movableAmethyst", FEATURE, "rules.movable_amethyst_description", false);
    public static final Setting<Boolean> entityHeightGuard =
            Setting.bool("entityHeightGuard", FEATURE, "rules.entity_height_guard", false);
    public static final Setting<String> projectileLifetimeLimit =
            Setting.text("projectileLifetimeLimit", OPTIMIZATION, "rules.projectile_lifetime_limit",
                    "infinite", true, "infinite", "30s", "60s", "120s");
    public static final Setting<Boolean> passiveMobOptimization =
            Setting.bool("passiveMobOptimization", OPTIMIZATION, "rules.passive_mob_optimization", false);
    public static final Setting<Boolean> hostileMobOptimization =
            Setting.bool("hostileMobOptimization", OPTIMIZATION, "rules.hostile_mob_optimization", false);
    public static final Setting<Boolean> perimeterSpawnOptimization =
            Setting.bool("perimeterSpawnOptimization", OPTIMIZATION, "rules.perimeter_spawn_optimization", false)
                    .onChange(enabled -> PerimeterSpawning.resetAll());
    public static final Setting<Boolean> adjacentChunkOptimization =
            Setting.bool("adjacentChunkOptimization", OPTIMIZATION, "rules.adjacent_chunk_optimization", false)
                    .onChange(enabled -> PerimeterSpawning.resetNeighbors());
    public static final Setting<Boolean> noSpawningWhileMovingFast =
            Setting.bool("noSpawningWhileMovingFast", OPTIMIZATION, "rules.no_spawning_while_moving_fast", false)
                    .onChange(enabled -> FastTravelSpawning.clear());
    public static final Setting<Boolean> lagFreeSpawning =
            Setting.bool("lagFreeSpawning", OPTIMIZATION, "rules.lag_free_spawning_description", false);
    public static final Setting<Boolean> fastRedstoneDust =
            Setting.bool("fastRedstoneDust", OPTIMIZATION, "rules.fast_redstone_dust_description", false);
    public static final Setting<Boolean> movableBlockEntities =
            Setting.bool("movableBlockEntities", List.of("experimental", "feature"),
                    "rules.movable_block_entities_description", false);
    public static final Setting<Boolean> movableShulkerBox =
            Setting.bool("movableShulkerBox", FEATURE, "rules.movable_shulker_box_description", false);
    public static final Setting<Boolean> silverFishDropGravel =
            Setting.bool("silverFishDropGravel", FEATURE, "rules.silverfish_drop_gravel_description", false);
    public static final Setting<Boolean> missingTools =
            Setting.bool("missingTools", SURVIVAL, "rules.missing_tools_description", false);
    public static final Setting<Boolean> moreBlueSkulls =
            Setting.bool("moreBlueSkulls", CREATIVE, "rules.more_blue_skulls_description", false);
    public static final Setting<Boolean> cleanLogs =
            Setting.bool("cleanLogs", List.of("survival", "client"), "rules.clean_logs_description", false);
    public static final Setting<Integer> structureBlockOutlineDistance =
            Setting.integer("structureBlockOutlineDistance", List.of("creative", "client"),
                    "rules.structure_block_outline_distance_description", 96, 0, 4096, "96", "192", "2048");
    public static final Setting<Boolean> flippinCactus =
            Setting.bool("flippinCactus", List.of("creative", "survival", "feature"),
                    "rules.flippin_cactus_description", false);
    public static final Setting<String> chainStone =
            Setting.text("chainStone", List.of("experimental", "feature"), "rules.chain_stone_description",
                    "false", true, "true", "false", "stick_to_all");
    public static final Setting<Boolean> creativePlayersLoadChunks =
            Setting.bool("creativePlayersLoadChunks", List.of("creative", "feature"),
                    "rules.creative_players_load_chunks_description", true);
    public static final Setting<Boolean> interactionUpdates =
            Setting.bool("interactionUpdates", CREATIVE, "rules.interaction_updates_description", true);
    public static final Setting<Boolean> tickSyncedWorldBorders =
            Setting.bool("tickSyncedWorldBorders", FEATURE, "rules.tick_synced_world_borders_description", false);
    public static final Setting<Integer> updateSuppressionBlock =
            Setting.integer("updateSuppressionBlock", CREATIVE, "rules.update_suppression_block_description",
                    -1, -1, 10000, "-1", "0", "10", "50");
    public static final Setting<String> thickFungusGrowth =
            Setting.text("thickFungusGrowth", List.of("survival", "feature"),
                    "rules.thick_fungus_growth_description", "false", true, "false", "random", "all");
    public static final Setting<Integer> structureBlockLimit =
            Setting.integer("structureBlockLimit", CREATIVE, "rules.structure_block_limit_description",
                    48, 48, 4096, "48", "96", "192", "256");
    public static final Setting<Boolean> rotatorBlock =
            Setting.bool("rotatorBlock", List.of("feature", "dispenser"), "rules.rotator_block_description", false);
    public static final Setting<Boolean> mergeTNT =
            Setting.bool("mergeTNT", TNT, "rules.merge_tnt_description", false);
    public static final Setting<Boolean> xpFromExplosions =
            Setting.bool("xpFromExplosions", List.of("survival", "feature"), "rules.xp_from_explosions_description", false);
    public static final Setting<Boolean> antiCheatDisabled =
            Setting.bool("antiCheatDisabled", List.of("creative", "survival"),
                    "rules.anti_cheat_disabled_description", false);
    public static final Setting<Boolean> fillUpdates =
            Setting.bool("fillUpdates", CREATIVE, "rules.fill_updates_description", true);
    public static final Setting<Integer> fillLimit =
            Setting.integer("fillLimit", COMMAND, "rules.fill_limit_description", 32768, 1, 1_000_000,
                    "32768", "100000", "1000000");
    public static final Setting<Integer> quasiConnectivity =
            Setting.integer("quasiConnectivity", CREATIVE, "rules.quasi_connectivity_description",
                    1, 0, 1024, "0", "1", "2");

    // Medium rules.
    public static final Setting<String> language =
            Setting.text("language", FEATURE, "rules.language_description", "auto", true,
                    "auto", "en_us", "zh_cn", "zh_tw");
    public static final Setting<String> carpetCommandPermissionLevel =
            Setting.permission("carpetCommandPermissionLevel", CREATIVE,
                    "rules.carpet_command_permission_level_description", "ops");
    public static final Setting<String> defaultLoggers =
            Setting.text("defaultLoggers", List.of("creative", "survival"), "rules.default_loggers_description",
                    "none", false, "none", "tps", "serverLoad", "mobcaps", "carpetLegacyMobcaps",
                    "tps,serverLoad", "tps,mobcaps", "tps,carpetLegacyMobcaps");
    public static final Setting<Boolean> ctrlQCraftingFix =
            Setting.bool("ctrlQCraftingFix", List.of("bugfix", "survival"), "rules.ctrl_q_crafting_fix_description", false);
    public static final Setting<Boolean> xpNoCooldown =
            Setting.bool("xpNoCooldown", CREATIVE, "rules.xp_no_cooldown_description", false);
    public static final Setting<Boolean> huskSpawningInTemples =
            Setting.bool("huskSpawningInTemples", FEATURE, "rules.husk_spawning_in_temples_description", false);
    public static final Setting<Boolean> shulkerSpawningInEndCities =
            Setting.bool("shulkerSpawningInEndCities", FEATURE, "rules.shulker_spawning_in_end_cities_description", false);
    public static final Setting<Boolean> piglinsSpawningInBastions =
            Setting.bool("piglinsSpawningInBastions", FEATURE, "rules.piglins_spawning_in_bastions_description", false);
    public static final Setting<Boolean> renewableSponges =
            Setting.bool("renewableSponges", FEATURE, "rules.renewable_sponges_description", false);
    public static final Setting<Boolean> desertShrubs =
            Setting.bool("desertShrubs", FEATURE, "rules.desert_shrubs_description", false);
    public static final Setting<String> fastSpawner =
            Setting.text("fastSpawner", SURVIVAL, "rules.fast_spawner", "false", true, "false", "2x", "4x");
    public static final Setting<Boolean> moreLightning =
            Setting.bool("moreLightning", SURVIVAL, "rules.more_lightning_description", false);
    public static final Setting<Boolean> summonNaturalLightning =
            Setting.bool("summonNaturalLightning", CREATIVE, "rules.summon_natural_lightning_description", false);
    public static final Setting<Boolean> liquidDamageDisabled =
            Setting.bool("liquidDamageDisabled", CREATIVE, "rules.liquid_damage_disabled_description", false);
    public static final Setting<Boolean> smoothClientAnimations =
            Setting.bool("smoothClientAnimations", List.of("creative", "survival", "client"),
                    "rules.smooth_client_animations_description", true);
    public static final Setting<Integer> pushLimit =
            Setting.integer("pushLimit", CREATIVE, "rules.push_limit_description", 12, 1, 1000, "10", "12", "14", "100");
    public static final Setting<Integer> railPowerLimit =
            Setting.integer("railPowerLimit", CREATIVE, "rules.rail_power_limit_description", 9, 1, 256, "9", "15", "30");
    public static final Setting<Integer> forceloadLimit =
            Setting.integer("forceloadLimit", CREATIVE, "rules.forceload_limit_description", 256, 1, 65536, "256");
    public static final Setting<Integer> maxEntityCollisions =
            Setting.integer("maxEntityCollisions", OPTIMIZATION, "rules.max_entity_collisions_description",
                    0, 0, 1024, "0", "1", "20");
    public static final Setting<Integer> viewDistance =
            Setting.integer("viewDistance", CREATIVE, "rules.view_distance_description", 0, 0, 32, "0", "12", "16", "32");
    public static final Setting<Integer> simulationDistance =
            Setting.integer("simulationDistance", CREATIVE, "rules.simulation_distance_description",
                    0, 0, 32, "0", "12", "16", "32");
    public static final Setting<String> renewableCoral =
            Setting.text("renewableCoral", FEATURE, "rules.renewable_coral_description", "false", true,
                    "false", "true", "expanded");
    public static final Setting<Boolean> renewableBlackstone =
            Setting.bool("renewableBlackstone", FEATURE, "rules.renewable_blackstone_description", false);
    public static final Setting<Boolean> renewableDeepslate =
            Setting.bool("renewableDeepslate", FEATURE, "rules.renewable_deepslate_description", false);
    public static final Setting<Boolean> placementRotationFix =
            Setting.bool("placementRotationFix", BUGFIX, "rules.placement_rotation_fix_description", false);
    public static final Setting<Boolean> fogOff =
            Setting.bool("fogOff", CLIENT, "rules.fog_off_description", false);
    public static final Setting<Double> creativeFlySpeed =
            Setting.decimal("creativeFlySpeed", List.of("creative", "client"),
                    "rules.creative_fly_speed_description", 1.0, 0.0, 1024.0);
    public static final Setting<Double> creativeFlyDrag =
            Setting.decimal("creativeFlyDrag", List.of("creative", "client"),
                    "rules.creative_fly_drag_description", 0.09, 0.0, 1.0);
    public static final Setting<Boolean> creativeNoClip =
            Setting.bool("creativeNoClip", List.of("creative", "client"), "rules.creative_no_clip_description", false);
    public static final Setting<Boolean> creativeOpenContainerForcibly =
            Setting.bool("creativeOpenContainerForcibly", CREATIVE, "rules.creative_open_container_forcibly_description", false);
    public static final Setting<String> structureBlockIgnored =
            Setting.text("structureBlockIgnored", CREATIVE, "rules.structure_block_ignored_description",
                    "minecraft:structure_void", false, "minecraft:structure_void", "minecraft:air");
    public static final Setting<Boolean> lightningKillsDropsFix =
            Setting.bool("lightningKillsDropsFix", BUGFIX, "rules.lightning_kills_drops_fix_description", false);
    public static final Setting<Integer> sculkSensorRange =
            Setting.integer("sculkSensorRange", CREATIVE, "rules.sculk_sensor_range_description", 8, 1, 32, "8", "16", "32");

    private static final Map<String, Setting<?>> BY_NAME;
    private static final List<String> RULE_CATEGORIES;
    private static boolean locked;
    private static ModConfigSpec.BooleanValue lockedEntry;

    private static String parsePlayerNameAffix(String raw) {
        String value = raw.strip();
        if (value.equals(NO_PLAYER_NAME_AFFIX) || value.matches("[A-Za-z0-9_]{1,16}")) {
            return value;
        }
        throw new IllegalArgumentException("use #none or 1–16 letters, digits or underscores");
    }

    static {
        Map<String, Setting<?>> byName = new LinkedHashMap<>();
        Set<String> categories = new LinkedHashSet<>();
        for (Setting<?> rule : Setting.all()) {
            byName.put(rule.name.toLowerCase(Locale.ROOT), rule);
            categories.addAll(rule.categories);
        }
        byName.put("allowextendedmaxhealth", maxHealthBreakLimit);
        // Old flat commands and scripts remain valid without a second rule or suggestion.
        byName.put(LEGACY_AE2_ANCHOR_KEY.toLowerCase(Locale.ROOT), ae2SpatialAnchorLazyMobs);
        BY_NAME = Map.copyOf(byName);
        RULE_CATEGORIES = List.copyOf(categories);
    }

    private CarpetSettings() {
    }

    private static Setting<String> cirPermission(String name, String description, String defaultLevel) {
        return Setting.text(name, List.of("command", "create", "cir"), description, defaultLevel, true,
                "true", "ops", "1", "2", "3", "4");
    }

    private static String parseOptionalLimit(String input) {
        String value = input.strip();
        if ("false".equalsIgnoreCase(value)) {
            return "false";
        }
        int limit = Integer.parseInt(value);
        if (limit < 1) {
            throw new IllegalArgumentException("Expected false or a positive integer");
        }
        return Integer.toString(limit);
    }

    private static String parseShulkerBoxLimit(String input) {
        String value = input.strip().toLowerCase(Locale.ROOT);
        if (value.equals("true") || value.equals("false")) {
            return value;
        }
        if (value.matches("[0-9]+")) {
            int limit = Integer.parseInt(value);
            if (limit >= 2 && limit <= 64) {
                return Integer.toString(limit);
            }
        }
        throw new IllegalArgumentException("value must be true, false, or an integer from 2 to 64");
    }

    /** Attaches every rule and the lock flag to the server config spec. */
    public static void define(ModConfigSpec.Builder builder) {
        builder.comment("Carpet rules. Values are read when the world loads, so this file acts as the startup overrides.");
        // No push(): existing configs store these keys at the top level.
        for (Setting<?> rule : Setting.all()) {
            bind(builder, rule);
        }
        lockedEntry = builder.comment("Locks rule changes; setDefault and removeDefault are refused while true.")
                .define("locked", false);
    }

    private static <T> java.util.function.Supplier<T> guarded(ModConfigSpec.ConfigValue<T> value, T fallback) {
        return () -> {
            try {
                return value.get();
            } catch (IllegalStateException notLoadedYet) {
                return fallback;
            }
        };
    }

    /** Config comments are written in English so the TOML stays readable. */
    private static String englishDescription(Setting<?> rule) {
        neoforge_carpet.i18n.CarpetLanguage english = neoforge_carpet.i18n.CarpetLanguage.byCode("en_us");
        return english == null ? rule.description : english.string(rule.description, rule.description);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void bind(ModConfigSpec.Builder builder, Setting<?> rule) {
        String comment = englishDescription(rule);
        if (rule == maxHealthBreakLimit) {
            // Keep the old TOML key. RC2 wrote booleans, and admins may enter unquoted limits.
            ModConfigSpec.ConfigValue<Object> value = builder.comment(comment)
                    .define("allowExtendedMaxHealth", (Object) "false",
                            option -> maxHealthBreakLimit.acceptsForConfig(String.valueOf(option)));
            var read = guarded(value, "false");
            maxHealthBreakLimit.bind(() -> maxHealthBreakLimit.parse(String.valueOf(read.get())), applied -> {
                value.set(applied);
                value.save();
            });
        } else if (rule.defaultValue instanceof Boolean) {
            boolean defaultValue = (Boolean) rule.defaultValue;
            ModConfigSpec.BooleanValue value = builder.comment(comment).define(rule.name, defaultValue);
            ((Setting<Boolean>) rule).bind(guarded(value, defaultValue), applied -> {
                value.set(applied);
                value.save();
            });
        } else if (rule.defaultValue instanceof Integer) {
            int defaultValue = (Integer) rule.defaultValue;
            ModConfigSpec.IntValue value = builder.comment(comment)
                    .defineInRange(rule.name, defaultValue, rule.intMin(), rule.intMax());
            ((Setting<Integer>) rule).bind(guarded(value, defaultValue), applied -> {
                value.set(applied);
                value.save();
            });
        } else if (rule == tntRandomRange) {
            Number defaultValue = tntRandomRange.defaultValue;
            ModConfigSpec.ConfigValue<Number> value = builder.comment(comment).define(rule.name, defaultValue,
                    option -> option instanceof Number number && rule.acceptsForConfig(number.toString()));
            var read = guarded(value, defaultValue);
            tntRandomRange.bind(() -> read.get().doubleValue(), applied -> {
                value.set(applied);
                value.save();
            });
        } else if (rule.defaultValue instanceof Double) {
            double defaultValue = (Double) rule.defaultValue;
            ModConfigSpec.DoubleValue value = builder.comment(comment)
                    .defineInRange(rule.name, defaultValue, rule.doubleMin(), rule.doubleMax());
            ((Setting<Double>) rule).bind(guarded(value, defaultValue), applied -> {
                value.set(applied);
                value.save();
            });
        } else {
            String defaultValue = (String) rule.defaultValue;
            ModConfigSpec.ConfigValue<String> value = builder.comment(comment)
                    .define(rule.name, defaultValue,
                            option -> option instanceof String text && rule.acceptsForConfig(storedOption(rule, text)));
            var setting = (Setting<String>) rule;
            var read = guarded(value, defaultValue);
            setting.bind(setting.strictOptions() ? () -> setting.parse(storedOption(rule, read.get())) : read, applied -> {
                value.set(applied);
                value.save();
            });
        }
    }

    // Only accept retired /profile levels when reading an older TOML. Do not
    // let NeoForge reset a previously disabled command to the new level 1 default.
    private static String storedOption(Setting<?> rule, String raw) {
        if (rule != commandProfile) return raw;
        return switch (raw.strip().toLowerCase(Locale.ROOT)) {
            case "0" -> "true";
            case "false" -> "4";
            default -> raw;
        };
    }

    /** Migrate the active server config once, including a world's own override if present. */
    public static void migrateLegacyPermissions(ModConfigSpec config) {
        boolean changed = false;
        for (var rule : List.of(fakePlayerJoinTeams, coeLocate, cdgOilLocate, commandProfile)) {
            ModConfigSpec.ConfigValue<String> stored = config.getValues().get(rule.name);
            String current = stored.get();
            String normalized = rule.parse(storedOption(rule, current));
            if (!normalized.equals(current)) {
                stored.set(normalized);
                changed = true;
            }
        }
        if (changed) {
            config.save();
        }
    }

    public static List<Setting<?>> rules() {
        return Setting.all();
    }

    public static List<String> categories() {
        return RULE_CATEGORIES;
    }

    public static Setting<?> find(String name) {
        return BY_NAME.get(name.toLowerCase(Locale.ROOT));
    }

    public static List<Setting<?>> nonDefault() {
        return Setting.all().stream().filter(rule -> !rule.isDefault()).toList();
    }

    public static List<Setting<?>> savedDefaults() {
        return Setting.all().stream().filter(Setting::hasSavedDefault).toList();
    }

    public static void clearSessionValues() {
        for (Setting<?> rule : Setting.all()) {
            rule.clearSessionValue();
        }
    }

    public static boolean locked() {
        if (locked) {
            return true;
        }
        if (lockedEntry == null) {
            return false;
        }
        try {
            return lockedEntry.get();
        } catch (IllegalStateException notLoadedYet) {
            return false;
        }
    }

    public static void setLocked(boolean value) {
        locked = value;
        if (lockedEntry != null) {
            lockedEntry.set(value);
            lockedEntry.save();
        }
    }

    public static void reapplyAll() {
        for (Setting<?> rule : Setting.all()) {
            rule.reapply();
        }
    }

    public static boolean isOn(String name) {
        Setting<?> rule = find(name);
        return rule != null && Boolean.TRUE.equals(rule.value());
    }

    public static int intOf(String name) {
        Setting<?> rule = find(name);
        return rule == null || !(rule.value() instanceof Integer value) ? 0 : value;
    }

    public static double doubleOf(String name) {
        Setting<?> rule = find(name);
        return rule == null || !(rule.value() instanceof Double value) ? 0 : value;
    }

    public static String textOf(String name) {
        Setting<?> rule = find(name);
        return rule == null ? "" : String.valueOf(rule.value());
    }

    /** Mirrors the permission option semantics used by the existing commands. */
    public static boolean permits(CommandSourceStack source, String permission) {
        return switch (permission) {
            case "true" -> true;
            case "false" -> false;
            case "ops", "op" -> source.hasPermission(2);
            default -> source.hasPermission(Integer.parseInt(permission));
        };
    }

    public static boolean allows(CommandSourceStack source, Setting<String> permissionRule) {
        return permits(source, permissionRule.value());
    }
}
