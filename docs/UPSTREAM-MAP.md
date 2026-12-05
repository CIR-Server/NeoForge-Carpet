# Upstream source map

Behaviour reference: **Fabric Carpet 1.4.147** (MIT, `gnembon/fabric-carpet`).
Port source: **Carpet: NeoForged 1.0.8** (MIT, `chililisoup/neoforge-carpet`, MC 1.21.1).
Source snapshots: [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8).

Paths below are relative to upstream `src/main/java/carpet/`.

## Easy rules

| Rule | Upstream implementation |
| --- | --- |
| commandSpawn | `commands/SpawnCommand.java`, `utils/WoolTool.java` |
| commandLog | `commands/LogCommand.java` |
| commandProfile | `commands/ProfileCommand.java` |
| commandInfo | `commands/InfoCommand.java`, `utils/WoolTool.java` |
| commandPerimeterInfo | `commands/PerimeterInfoCommand.java` |
| commandDraw | `commands/DrawCommand.java` |
| commandTrackAI | `commands/MobAICommand.java` |
| perfPermissionLevel | `mixins/PerfCommand_permissionMixin.java` |
| commandTick | Registers a permission predicate on the native Minecraft 1.21.1 `TickCommand` root |
| scriptsDebugging / scriptsOptimization | `script/external/Vanilla.java`, `script/Expression.java` |
| scriptsAppStore | `script/utils/AppStoreManager.java`, `CarpetSettings.ScarpetAppStore` validator |
| carpets | `utils/WoolTool.java` |
| customMOTD | `mixins/ServerStatus_motdMixin.java` |
| pingPlayerListLimit | `mixins/MinecraftServer_pingPlayerSampleLimit.java` |
| persistentParrots | `mixins/Player_parrotMixin.java` |
| tntPrimerMomentumRemoved / hardcodeTNTangle | `mixins/PrimedTntMixin.java` |
| tntDoNotUpdate | `mixins/TntBlock_noUpdateMixin.java` |
| movableAmethyst | `mixins/BlockBehaviourBlockStateBase_mixin.java`, `mixins/BuddingAmethystBlock_movableAmethystMixin.java`. The port uses the common NeoForge budding block tag. |
| silverFishDropGravel | `mixins/InfestedBlock_gravelMixin.java` |
| missingTools | `mixins/PickaxeItem_missingToolsMixin.java` |
| moreBlueSkulls | `mixins/WitherBoss_moreBlueMixin.java` |
| cleanLogs | `mixins/LivingEntity_cleanLogsMixin.java` |
| structureBlockOutlineDistance | `mixins/StructureBlockRenderer_mixin.java` |

## Medium rules

| Rule | Upstream implementation |
| --- | --- |
| language | `CarpetSettings.java` (`language` rule), `utils/Translations.java` |
| carpetCommandPermissionLevel | `api/settings/SettingsManager.java` |
| defaultLoggers | `logging/Logger.java` |
| ctrlQCraftingFix | `mixins/AbstractContainerMenu_ctrlQCraftingMixin.java` |
| xpNoCooldown | `mixins/ExperienceOrb_xpNoCooldownMixin.java`, `mixins/Player_xpNoCooldownMixin.java` |
| huskSpawningInTemples | `mixins/Husk_templesMixin.java`, `utils/SpawnOverrides.java` |
| shulkerSpawningInEndCities | `utils/SpawnOverrides.java` |
| piglinsSpawningInBastions | `mixins/PiglinBrute_getPlacementTypeMixin.java`, `utils/SpawnOverrides.java` |
| renewableSponges | `mixins/Guardian_renewableSpongesMixin.java` |
| desertShrubs | `mixins/SaplingBlock_desertShrubsMixin.java` |
| summonNaturalLightning | `mixins/SummonCommand_lightningMixin.java` |
| liquidDamageDisabled | `mixins/FlowingFluid_liquidDamageDisabledMixin.java` |
| smoothClientAnimations | `mixins/Minecraft_tickMixin.java` |
| pushLimit | `mixins/PistonStructureResolver_pushLimitMixin.java` |
| railPowerLimit | `mixins/PoweredRailBlock_powerLimitMixin.java` |
| forceloadLimit | `mixins/ForceLoadCommand_forceLoadLimitMixin.java` |
| maxEntityCollisions | `mixins/LivingEntity_maxCollisionsMixin.java`, `mixins/Level_getOtherEntitiesLimited.java` |
| viewDistance / simulationDistance | `CarpetSettings.ViewDistanceValidator`, `CarpetSettings.SimulationDistanceValidator` |
| renewableCoral | `mixins/CoralFanBlock_renewableCoralMixin.java`, `CoralPlantBlock_renewableCoralMixin.java`, `CoralFeature_renewableCoralMixin.java` |
| renewableBlackstone | `mixins/LiquidBlock_renewableBlackstoneMixin.java` |
| renewableDeepslate | `mixins/LavaFluid_renewableDeepslateMixin.java`, `mixins/LiquidBlock_renewableDeepslateMixin.java` |
| placementRotationFix | `mixins/DirectionMixin.java` |
| fogOff | `mixins/LevelRenderer_fogOffMixin.java` |
| creativeFlySpeed / creativeFlyDrag | `mixins/LivingEntity_creativeFlyMixin.java` |
| creativeNoClip | `mixins/*_creativeNoClipMixin.java`, `LivingEntity_creativeFlyMixin.java`, `PistonMovingBlockEntity_playerHandlingMixin.java` |
| structureBlockIgnored | `mixins/StructureBlockEntity_limitsMixin.java` |
| lightningKillsDropsFix | `mixins/ItemEntityMixin.java` |
| sculkSensorRange | `mixins/SculkSensorBlockEntityVibrationConfig_sculkSensorRangeMixin.java` |

## Piston and redstone rules

| Rule | Upstream implementation |
| --- | --- |
| movableBlockEntities | `mixins/PistonBaseBlock_movableBEMixin.java` and `mixins/PistonMovingBlockEntity_movableBEMixin.java`. The NeoForge port restores saved data through native chunk registration. |
| Create and Supplementaries piston movement | Uses Create's `ConnectivityHandler.splitMulti` on detached vault parts. Skips Supplementaries' second capture of the block entity when this port already saved it. |
| movableShulkerBox | Independent piston push-reaction rule using the same saved block entity transfer. |
| moreLightning | Raises the natural lightning roll frequency in the native `ServerLevel.tickChunk` path, near real players only. |
| fastRedstoneDust | `helpers/RedstoneWireTurbo.java` and `mixins/RedstoneWireBlock_fastMixin.java`. The walk has a world-scoped lifetime and dispatches NeoForge neighbor notifications. |

## Commands, logging, Scarpet

| Area | Upstream implementation |
| --- | --- |
| Rule settings/commands | `api/settings/SettingsManager.java`, `utils/CommandHelper.java` |
| `/spawn` read-only parts | `commands/SpawnCommand.java` (`generalMobcaps`, `listSpawns`), `utils/SpawnReporter.report` |
| `/info` | `commands/InfoCommand.java` |
| `/testcarpet dump` | `commands/TestCommand.java` |
| `/perf` permission | `mixins/PerfCommand_permissionMixin.java` |
| Carpet shortcuts | `utils/WoolTool.java` |
| `/log` | `commands/LogCommand.java` |
| Logger registry | `logging/LoggerRegistry.java`, `logging/Logger.java`, `logging/HUDLogger.java`, `logging/HUDController.java` |
| packets logger | `logging/logHelpers/PacketCounter.java`, `mixins/Connection_packetCounterMixin.java` |
| tnt logger | `logging/logHelpers/TNTLogHelper.java`, primer mixins |
| fallingBlocks / projectiles | `logging/logHelpers/TrajectoryLogHelper.java`, `mixins/FallingBlockEntityMixin.java`, `AbstractArrowMixin.java`, `ThrowableProjectileMixin.java` |
| Scarpet explosion and lightning events | `mixins/Explosion_scarpetEventMixin.java` and `mixins/ServerLevel_scarpetMixin.java`. Explosion start uses NeoForge's `ExplosionEvent.Start`. |
| Scarpet player events | `script/CarpetEventServer.java`, `mixins/ServerGamePacketListenerImpl_scarpetEventsMixin.java`, `ServerPlayer_scarpetEventMixin.java`, `ServerPlayerGameMode_scarpetEventsMixin.java`, `BlockItem_scarpetEventMixin.java`, `MerchantResultSlot_scarpetEventMixin.java`, `Inventory_scarpetEventMixin.java`, `PlayerList_scarpetEventsMixin.java` |

## Follow-up additions

| Feature | Upstream implementation |
| --- | --- |
| flippinCactus (rule name `flippinCactus`) | `helpers/BlockRotator.java`, `mixins/ServerPlayerGameMode_cactusMixin.java`, `UseOnContext_cactusMixin.java`, `HopperBlock_cactusMixin.java`, `DirectionMixin.java` |
| AE2LT Overload TNT + `explosionNoBlockDamage` | no upstream equivalent; AE2LT-specific compat mixins on `OverloadTntEntity.explode` and `LightningBlastTask.destroyBlockFast` |
| Client rule sync (`fogOff`, outline distance, creative flight, smooth animations) | Carpet's `ServerNetworkHandler` rule sync; reimplemented as a NeoForge payload |

## R1 additions (2026-12-03)

| Rule | Upstream implementation |
| --- | --- |
| chainStone | `ChainBlock_customStickyMixin`, `PistonStructureResolver_customStickyMixin`, `IBlockExtension_customStickyMixin`, `api.BlockPistonBehaviourInterface` |
| creativePlayersLoadChunks | `ChunkMap_creativePlayersLoadChunksMixin` |
| interactionUpdates | `ServerGamePacketListenerImpl_interactionUpdatesMixin` |
| tickSyncedWorldBorders | `WorldBorder_tickSyncedWorldBorderMixin` + `R1WorldRules` border reapply |
| updateSuppressionBlock | `BarrierBlock_updateSuppressionBlockMixin` + two accessors |
| thickFungusGrowth | `HugeFungusFeatureMixin` |
| structureBlockLimit | existing `StructureBlockEntity_limitsMixin` (extended) + `ServerboundSetStructureBlockPacket_limitsMixin` |
| rotatorBlock | `BlockRotator.CactusDispenserBehaviour` + `DispenserBlock_rotatorBlockMixin` |
| mergeTNT | `PrimedTntMergeMixin` (independent from the easy PrimedTnt mixin) |
| xpFromExplosions | `BlockBehaviour_xpFromExplosionsMixin` |
| antiCheatDisabled | `Player_antiCheatDisabledMixin`, `ServerGamePacketListenerImpl_antiCheatDisabledMixin`, `ServerPlayerGameMode_antiCheatMixin` |
| fillUpdates | `FillCommand_`, `CloneCommands_`, `SetBlockCommand_`, `BlockInput_`, `Level_`, `LevelChunk_`, `StructureBlockEntity_`, `StructureTemplate_fillUpdatesMixin` (no `/draw`) |
| quasiConnectivity | `helpers.QuasiConnectivity` + `DispenserBlock_qcMixin` + `PistonBaseBlock_qcMixin` |

## Final port backlog

| Area | Upstream implementation |
| --- | --- |
| `lagFreeSpawning` | `mixins/NaturalSpawnerMixin.java`. This port uses a conservative fast path for the spawn block collision scan and keeps native spawning and entity creation. |
| Scarpet chunk lifecycle | `mixins/ChunkMap_scarpetChunkCreationMixin.java` and `mixins/ServerLevel_scarpetMixin.java`. The port uses NeoForge chunk events and defers load callbacks until the chunk is ready. |
| Scarpet damage, death, riding and contact | `mixins/LivingEntity_scarpetEventsMixin.java`, `mixins/Player_scarpetEventsMixin.java`, and `mixins/ServerGamePacketListenerImpl_scarpetEventsMixin.java`. |
| Scarpet shapes | `script/utils/ShapesRenderer.java` and `script/utils/ShapeDispatcher.java`. This port sends the shape NBT over an optional NeoForge play payload and renders during the NeoForge world render stage. |

See [the port status](REMAINING.md) for the remaining scope decisions.
