# Upstream attribution

The hopper counter, wool color table, counter and log commands, hopper injection, Tab footer, TPS calculation, and mob cap calculation were adapted from [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8), a port of [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147). The MIT license and copyright notice ship with this project and its JAR.

The matching counter and diagnostics sources in [BedSheet 0.2.1 for 1.21.1](https://github.com/ThinkingStudios/bedsheet/tree/0.2.1%2Bmc1.21.1) were consulted during the port.

The client-side Tab visibility hook and header/footer check were adapted from Fabric Carpet 1.4.147's [Gui_tablistMixin](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/mixins/Gui_tablistMixin.java) and [PlayerTabOverlayMixin](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/mixins/PlayerTabOverlayMixin.java) under the same MIT license.

The TPS and MSPT colors are based on Fabric Carpet 1.4.147's [HUDController](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/logging/HUDController.java) and [Messenger](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/utils/Messenger.java), with an additional gold tier.

The rule menu and category search follow Fabric Carpet 1.4.147's [SettingsManager](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/api/settings/SettingsManager.java).

The subscription menu and counter footer follow Fabric Carpet 1.4.147's [LogCommand](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/commands/LogCommand.java) and [HUDController](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/logging/HUDController.java).

The legacy and localized mob cap colors follow Fabric Carpet 1.4.147's [SpawnReporter](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/utils/SpawnReporter.java) and [Messenger](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/utils/Messenger.java).

The per-player language selection and server-owned JSON catalogs follow the approach documented by [Server I18n API](https://github.com/CodeOfArdonia/ServerI18nAPI).

The `/player` commands, action scheduling, ordinary ray tracing, and player lifecycle use MIT-licensed code from [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8).

The Scarpet interpreter, game API, module loader, bundled apps, and vanilla access hooks are adapted from [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8/src/main/java/carpet/script), based on Fabric Carpet 1.4.147. The `/distance` command follows the same upstream `DistanceCommand` and `DistanceCalculator`. The included MIT license retains their copyright notice.

The server-side contraption ray trace adapts [Create 6.0.10's contraption shape search](https://github.com/Creators-of-Create/Create/blob/ac0c444d9828da3453ae8cc65338e8de063286fb/src/main/java/com/simibubi/create/content/contraptions/ContraptionHandlerClient.java) under Create's [MIT code license](https://github.com/Creators-of-Create/Create/blob/ac0c444d9828da3453ae8cc65338e8de063286fb/LICENSE.md).

The easy and medium rules (TNT priming, shoulder parrots, budding/amethyst piston movement, silverfish drops, pickaxe glass speed, wither skulls, log noise, structure outline, server list text and sample limit, spawning overrides, renewable coral/blackstone/deepslate, fluids, piston/rail/forceload limits, entity collisions, view and simulation distance, placement rotation, creative flight, fog and smooth animations), the rule default/persistence commands, the read-only `/spawn` and `/info` queries, the colored carpet shortcuts, the logger registry with the `packets`, `tnt`, `fallingBlocks` and `projectiles` loggers, and the player/statistics Scarpet event hooks are ported from [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8) under the same MIT license. Per-rule upstream references are listed in `docs/UPSTREAM-MAP.md`.

The configuration values for empty shulker boxes follow [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/CarpetSettings.java). This port applies the limit at physical inventory slots.

The [Carpet TIS Addition command documentation](https://github.com/TISUnion/Carpet-TIS-Addition/blob/master/website/docs/commands.md#lifetime) is a behavioral reference for the Lifetime command. The tracker uses NeoForge lifecycle events and separate Create compatibility hooks implemented here.

The explosions logger follows the `brief` and `full` formats and impact grouping from [Carpet: NeoForged 1.0.8's ExplosionLogHelper](https://github.com/chililisoup/neoforge-carpet/blob/1.0.8/src/main/java/carpet/logging/logHelpers/ExplosionLogHelper.java) under MIT. It uses NeoForge detonation events to report explosions handled by other mods.

The Scarpet client renderer and the damage, riding and contact hooks are adapted from [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8/src/main/java/carpet) and [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) under MIT. The shape transport and chunk lifecycle integration use NeoForge payloads and events.

The shape formulas and syntax of `/draw` are adapted from [Fabric Carpet 1.4.147's DrawCommand](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/commands/DrawCommand.java) under MIT.

The syntax and report conventions for `/profile`, the spawn-candidate scan for `/perimeterinfo`, and the villager tracking modes of `/track` are adapted from [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8) under MIT.

The spawn command syntax, natural spawning controls and pathfinding visualization are adapted from [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8) under MIT. They use the natural spawning and pathfinder calls on NeoForge.

The TNT ray sampling cache and fixed range follow [Fabric Carpet 1.4.147's OptimizedExplosion](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/helpers/OptimizedExplosion.java) under MIT. The cache is scoped to one blast and feeds the native NeoForge explosion routine.

The `creativeNoClip` rule adapts the flight, placement, piston, shulker lid, portal, and terrain visibility hooks from [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8) under MIT.

The [Carpet TIS Addition rule documentation](https://carpet.tis.world/docs/rules#creativeopencontainerforcibly) is the behavioral reference for `creativeOpenContainerForcibly`. This mod implements the rule using the container interaction and menu APIs in Minecraft 1.21.1 on NeoForge.

The `movableBlockEntities` piston exclusions and carried-block data follow [Fabric Carpet 1.4.147](https://github.com/gnembon/fabric-carpet/tree/1.4.147) and [Carpet: NeoForged 1.0.8](https://github.com/chililisoup/neoforge-carpet/tree/1.0.8) under MIT. The `fastRedstoneDust` breadth-first walk adapts theosib's [RedstoneWireTurbo](https://github.com/chililisoup/neoforge-carpet/blob/1.0.8/src/main/java/carpet/helpers/RedstoneWireTurbo.java), including the shape update changes credited to Space Walker, under the same license.

The circular project logo uses visual references from [Fabric Carpet](https://github.com/gnembon/fabric-carpet) and [NeoForge branding](https://github.com/neoforged/.github).

The Boss Guard combat rules, state, configuration, event handler, and Apotheosis execution hook were adapted from [Create CIR Addition 3.5.4](https://github.com/CIR-Server/Create-CIR-Addition) by the CIR Server project. The adapted files are marked in their headers and retain [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The port moves combat handling into Carpet, changes the half-health notifications, preserves old phase data and config values, and removes equipment affix modification. A copy of the original license is included in [the resources](src/main/resources/META-INF/licenses/Create-CIR-Addition-CC-BY-SA-4.0.txt).
