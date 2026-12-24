# Changelog / 更新日志

## 1.3.0

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- Added `/profile blockEntities` and optional rules for mob AI, spawning and Create machines. The Create optimizations that can affect farms default to off. `contraptionOverflow voidSameId` can discard excess items regardless of their enchantments or other components.
- Renamed the AE2 rule to `/carpet ae2 spatialAnchorLazyMobs`. Existing settings migrate automatically. The rule affects chunks kept loaded solely by spatial anchors.
- Cataclysm lasers now have a 1,000-block range by default. The separate projectile lifetime and entity height limits are opt-in. `/lifetime` distinguishes direct lightning strikes from subsequent fire damage.
- Boss Guard now allows lethal environmental damage before a boss acquires a target. Player-fired arrows bypass the guard against a full-health Ender Dragon.
- With `printerNoExperienceCost` enabled, a CEI printer can copy any enchanted book without experience fluid, even if the cost exceeds tank capacity. The Sable bed restriction now defaults to off.
- Scarpet caches parsed block data without retaining worlds. Each lookup gets its own block entity NBT. Parser caches have size limits and clear on data pack reload and server shutdown.
- Each dimension remembers up to 8,192 unloaded perimeter chunks. Evicted chunks resume normal spawning until they qualify again. Logging out clears pending flight confirmations and overstack warning state.

### 中文

- 新增 `/profile blockEntities`，可按需开启生物 AI、刷怪及机械动力优化。可能影响农场的机械动力优化默认关闭。`contraptionOverflow voidSameId` 会销毁溢出的同 ID 物品，忽略附魔等组件。
- AE2 规则改名为 `/carpet ae2 spatialAnchorLazyMobs`，旧配置自动迁移。仅由空间锚加载的区块受此规则影响。
- 灾变激光弹默认限制累计射程为 1000 格。弹体存活时间和实体高度限制需单独开启。`/lifetime` 可区分闪电直接击杀与后续火焰伤害。
- 首领未索敌时，Boss Guard 允许环境伤害直接致死。玩家射出的箭命中满血末影龙时不受锁血限制。
- 开启 `printerNoExperienceCost` 后，附魔工业打印机无需经验流体即可复印任意附魔书，所需经验超过容量也能复印。物理结构上的床默认允许交互。
- Scarpet 的方块解析缓存不再保留世界引用，每次读取都复制方块实体 NBT。解析缓存设有容量上限，重载数据包或关服时清空。
- 每个维度最多保留 8192 个已卸载区块的空置域记录。超限时淘汰最早的记录，对应区块重新通过检查前按正常频率刷怪。玩家离线时清理待确认的飞行区域和超堆叠拾取警告状态。

## 1.3.0-rc3 (2026-12-24)

- `/lifetime` now reports items destroyed and mobs killed directly by lightning as “Struck by lightning”. Items that survive the strike and burn up later still count as fire damage.
- `/lifetime` 将闪电直接摧毁的掉落物和直接击杀的生物记为“闪电击中”。雷击后才被火烧毁的掉落物仍记为火焰伤害。

- **Cataclysm** — `/carpet cataclysm laserRangeLimit` defaults to `true`. The server limits laser beams to 1000 blocks, clips the final collision query and removes the beam on the crossing tick. The distance survives chunk reloads.
- **灾变** — 默认开启激光弹 1000 格累计射程限制。服务端只检测射程内的碰撞，并在越界当刻移除激光弹。区块重载后继续累计。

- `/carpet projectileLifetimeLimit` caps the cumulative flight time of gravity-free projectiles, including fireballs, wither skulls, Cataclysm lasers, missiles and lightning spears. The default is `infinite`. Choose `30s`, `60s` or `120s`. Timers pause in bubble columns and survive chunk reloads. The laser range rule remains independent.
- 新增高速实体存活时间限制，可限制火球、凋灵之首、灾变激光弹、凋灵飞弹与鸣雷槊等无重力弹体。默认不限时，可选 30、60 或 120 秒。气泡柱内暂停，区块重载后继续计时。灾变激光弹的射程限制独立生效。

- The flight timer exempts chunk-loading rounds and shots from chunk-loading entities, Create contraptions and Sable structures. For custom ticket systems, add the round or launcher entity type to `#neoforge_carpet:projectile_lifetime_exempt`.
- 飞行计时豁免自行加载区块的弹体，以及由区块加载实体、机械动力动态结构或物理结构发射的弹药。自定义加载机制可用实体类型标签补充豁免。
- Added `/carpet entityHeightGuard` (off by default). Above Y=10,000,000, entities return to Y=9,990,000. Below Y=-2,000, nonliving entities are removed and living entities, including players, take lethal void damage (`minecraft:out_of_world`) every 20 ticks until dead or back in bounds.
- 新增强制传送与强制抹除，默认关闭。实体高于一千万格时传送到九百九十九万格，保留 X、Z 坐标。低于负两千格时直接移除非生物实体，对生物（含玩家）立即施加致命虚空伤害，每 20 游戏刻重试，直至死亡或脱离范围。`/lifetime` 将这类死亡记为虚空伤害（`outOfWorld`）。

- `/carpet apotheosis bossGuard` now lets environmental hits kill a boss outright when it has no target. This includes unowned TNT, beds and respawn anchors. Player-primed TNT remains a player attack. Arrows fired by players bypass Boss Guard when the Ender Dragon is at full health.
- 首领未索敌时，环境伤害、无主 TNT、床和重生锚爆炸不触发 Boss Guard，可直接致死。玩家点燃的 TNT 仍算玩家攻击。满血末影龙被玩家射出的箭命中时，该箭不受 Boss Guard 限制。

## 1.3.0-rc2 (2026-12-23)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### AE2 spatial anchors

- Renamed `/carpet ae2 spatialAnchorNoSpawning` to `/carpet ae2 spatialAnchorLazyMobs`. The rule still defaults to `false`.
- Carpet migrates the old TOML key automatically. If both keys exist, `ae2SpatialAnchorLazyMobs` takes precedence.

#### Dedicated server logs

- After loading the world configuration, Carpet writes the CARPET banner, version and startup status to the game log. The summary lists only available rules that differ from their defaults and hides custom text values.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### AE2 空间锚

- `/carpet ae2 spatialAnchorNoSpawning` 更名为 `/carpet ae2 spatialAnchorLazyMobs`，仍默认关闭。
- 升级时自动迁移 TOML 旧键。若新旧键同时存在，以 `ae2SpatialAnchorLazyMobs` 为准。

#### 专用服务端日志

- 存档配置加载完成后，游戏日志会逐行显示 CARPET 横幅、版本和加载状态。摘要只列出当前可用且与默认值不同的规则，隐藏自定义文本内容。

## 1.3.0-rc1 (2026-12-23)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### Client version reminder

- Five seconds after login, players with a confirmed older client receive one yellow message showing the server version. Late replies trigger the reminder when they arrive.
- Clients without Carpet, clients running 1.1.0 or earlier, and connections without a confirmed version receive no reminder. The client mod remains optional.

#### AE2 spatial anchors and Create

- Added `/carpet ae2 spatialAnchorNoSpawning`, off by default. In chunks loaded exclusively by AE2 spatial anchors, it stops natural spawning, pauses most hostile and neutral mobs until damaged, and limits passive mob pathfinding.
- Villagers can still breed and trade, including through Trading Depots. Piglins can still barter. Normal behavior resumes when a player, a Carpet fake player or another chunk loader keeps the chunk loaded.
- Create optimizations that can affect gameplay default to off. Belt tests now cover direction changes and first-tick item input with and without Create CIR Addition.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### 客户端升级提醒

- 玩家进入游戏 5 秒后，若确认客户端版本较旧，将收到一次黄色升级提示，包含当前服务端版本号。握手回包迟到时，在确认版本后补发。
- 未安装 Carpet、版本为 1.1.0 及更早版本，或无法确认版本时均不提示。客户端仍可选装。

#### AE2 空间锚与机械动力

- 新增 `/carpet ae2 spatialAnchorNoSpawning`，默认关闭。开启后，仅由空间锚加载的区块停止自然刷怪。大多数敌对与中立生物暂停 AI，受伤后恢复。被动生物的常规寻路频率降低。
- 保留村民繁殖、村民交易、交易置物台和猪灵交易。真人、Carpet 假人或其他区块加载器同时加载该区块时，恢复正常行为。
- 可能影响玩法的机械动力优化默认关闭。传送带测试覆盖安装和未安装 Create CIR Addition 时的反转及首刻进料。

## 1.3.0beta (2026-12-21)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

All nine new rules run on the server, default to `false` and work with clients that do not have Carpet. Test on a backup first, especially if farms depend on mob behavior or spawn rates.

#### Profiling and server fixes

- Added `/profile blockEntities [ticks]`. Both the block entity and entity reports show updates per tick and mean time per update. `/profile health` skips individual timers.
- Reused vanilla structure references for custom spawns and skipped unnecessary checks when the overrides are off. `lagFreeSpawning` shares one biome lookup per candidate while preserving both NeoForge spawn events.
- Reduced allocations in world border queries. Frogs keep the original long-jump draw order and skip unnecessary prey and magma cake searches when possible.

#### Mob AI and spawning

- `passiveMobOptimization` runs idle AI once every five ticks away from players. Villagers follow their schedule and can attempt three restocks a day. `hostileMobOptimization` pauses distant idle monsters after 100 ticks. Targets or combat wake them.
- `perimeterSpawnOptimization` checks low terrain after 100 unsuccessful natural spawning ticks in any dimension. If every surface column is below Y=30 and no surface or underground spawning floor has zero block light, the chunk retries every 1,200 ticks. This includes slime chunks. Automatic modded hostile spawns stop there. Structure spawns, spawners, spawn eggs and commands remain available.
- `adjacentChunkOptimization` allows one in five natural attempts around connected optimized chunks in the Overworld. Farm indicators and structure references keep normal rates. Full inspections take priority over neighboring chunks.
- `noSpawningWhileMovingFast` pauses natural spawns triggered by players moving at least 1.5 blocks per tick. The mountain exception only applies to slower flight or Sable travel at Y≥180. Other eligible players still trigger spawns.

#### Create

- Added `/carpet create betterChute`. Stationary chutes and funnels can share slot changes from item vaults and Create Diesel Generators bulk fermenters. Fixed exact extraction of stacked items with `betterFunnel`.
- Removed extra retry delays from `betterMechanicalArm` and `betterFunnel`. Arms check depot contents before simulating output. Empty belts skip movement calculations. `betterFluidNetwork` checks busy pipes for inactivity less often while idle pipes still check for changes every tick.
- `seatMobOptimization` pauses idle passengers. `coveredBeltOptimization` skips loose item pickup on fully covered empty horizontal belts. Direct inputs still work.
- `bearingCollisionOptimization` retains working block collisions on unattended rotors. If mobs were present in the first minute, 30 clear samples 40 ticks apart are required. Power interruptions and stalled drills preserve progress. Players approaching even the far end of a long arm and nearby explosions reset the check.
- **Item loss warning.** `/carpet create contraptionOverflow voidSameId` discards excess items if mounted storage is full and the item ID is already present. It ignores names, enchantments and other components. The default remains `drop`.

### 简体中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

新增九项服务端规则，默认均为 `false`，客户端无需安装 Carpet。建议先在存档副本上测试，尤其要留意依赖生物行为或刷怪频率的农场。

#### 性能分析与服务端修复

- 新增 `/profile blockEntities [刻数]`。方块实体和实体耗时榜都显示每刻更新次数与单次平均耗时。`/profile health` 跳过单个实体和方块实体的计时。
- 自定义结构刷怪复用原版已读取的结构信息，相关规则均关闭时跳过额外检查。`lagFreeSpawning` 对同一候选位置只查询一次群系，保留两次 NeoForge 刷怪事件。
- 减少世界边界查询产生的临时对象。青蛙保留长跳落点的原有抽取顺序，在条件允许时跳过无效的猎物和岩浆蛋糕搜索。

#### 生物 AI 与自然刷怪

- `passiveMobOptimization` 让远离玩家的空闲被动生物每五刻更新一次 AI。村民按作息活动，每天可尝试补货三次。`hostileMobOptimization` 让远处的空闲怪物在生成 100 刻后暂停 AI，发现目标或遭到攻击时唤醒。
- `perimeterSpawnOptimization` 在任意维度连续 100 个自然刷怪刻失败后检查低地。若区块各列地表均低于 Y=30，且地表与地下均无方块光为零的可刷怪落脚点，改为每 1200 刻重试一次。史莱姆区块同样适用。区块内暂停模组敌对生物自动生成，保留结构生成、刷怪笼、刷怪蛋和指令。
- `adjacentChunkOptimization` 仅作用于主世界。相连的优化区块外围每五次自然刷怪尝试放行一次。有农场特征或结构记录的区块保持正常频率。优先检查空置域，再检查相邻区块。
- `noSpawningWhileMovingFast` 暂停每刻移动至少 1.5 格的玩家触发的自然刷怪。山地豁免只适用于 Y≥180 的低速飞行或搭乘 Sable 物理结构。其他符合条件的玩家仍可触发刷怪。

#### 机械动力

- 新增 `/carpet create betterChute`。固定溜槽和漏斗可共享物品保险库与柴油动力大型发酵储罐的槽位变更记录。修复 `betterFunnel` 定量提取压缩物品时丢失堆叠上限的问题。
- 移除 `betterMechanicalArm` 和 `betterFunnel` 的额外重试等待。动力臂先检查置物台物品和加工产物，取空时跳过输出模拟。空传送带跳过空载运输计算。`betterFluidNetwork` 降低工作管道的空闲检查频率，休眠管段仍逐刻检查唤醒条件。
- `seatMobOptimization` 暂停坐垫上空闲生物的 AI。`coveredBeltOptimization` 让全段遮挡的水平空带跳过掉落物吸收，保留漏斗、溜槽等直接输入。
- `bearingCollisionOptimization` 在无人值守时保留旋转结构的工作方块碰撞。首分钟有生物时，改为每 40 刻检查一次，连续 30 次无生物才启用。应力中断或钻头暂时卡停时保留进度。玩家靠近轴承或长臂末端、附近发生爆炸时重新检测。
- **物品销毁提醒。** `/carpet create contraptionOverflow voidSameId` 只在随车容器满仓时销毁库存中已有同 ID 的新增溢出物。名称、附魔等组件不参与判断。默认仍为 `drop`。

## 1.2.1 (2026-12-19)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### Boss bar fixes

- Fixed duplicate Infernal Mobs modifiers and text overlapping custom boss bars. Each elite boss now shows its modifiers once, below the full stack of bars.
- Restored the original spacing between Cataclysm health and rage bars. Rarity prefixes use green, yellow or red while the boss name keeps its original color.
- Update both the client and server to use the corrected `/carpet infernalmobs bossBar` layout.

#### New rule

- `/carpet enderDragonMobDamage true` lets other mobs damage the Ender Dragon. A direct kill by a charged creeper can drop one dragon head, subject to vanilla loot and skull limits. Disabled by default.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### 血条显示修复

- 修复精英怪词条重复显示、遮挡模组血条的问题。每个精英 BOSS 的词条只显示一次，统一排在所有血条下方。
- 恢复灾变 BOSS 主血条与怒气槽的原有间距。稀有度前缀分别用绿色、黄色和红色显示，保留 BOSS 名称原有颜色。
- 使用 `/carpet infernalmobs bossBar` 时，请同步更新客户端和服务端，以获得修复后的显示效果。

#### 新增规则

- `/carpet enderDragonMobDamage true` 允许其他生物伤害末影龙。闪电苦力怕直接炸死末影龙时可掉落一个龙首，遵循原版生物战利品和头颅掉落限制。默认关闭。

## 1.2.0 (2026-12-19)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### Commands and server tools

- Find mod rules under `/carpet <mod_id> <rule>`. Use `/carpet check` to check client compatibility. Existing rule keys still work in configuration files.
- `/player` prevents other players and the console from controlling a real player. Self-control and fake player commands remain available. FTB Teams supports a default party and `/ftbteams joinDefaultTeam`.
- Added permission rules for profiling, Spark and location queries. Dedicated servers now show the CARPET banner and version on load. The only automatic integration message on login is for Create.

#### Gameplay and integrations

- Added `fastSpawner`, `playerHeadDrop` and `bossMoreExperience`. Infernal Mobs supports per-spawn health caps and elite modifiers on boss bars.
- Added Apotheosis Boss Guard, CEI gem cutting limits, Create train and ejector safeguards, and Sable teleport and assembly safeguards.
- Optional rules reduce idle work for Create boilers, mechanical arms, funnels, pipes, moving deployers and Applied Generators flux cells. All six are off by default. Idle arms and funnels can take up to two extra ticks to resume after repeated misses.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- 联动规则统一使用 `/carpet <模组 ID> <规则>`，保留旧配置键。`/carpet check` 可检查客户端兼容性。
- `/player` 禁止他人和控制台控制真实玩家，仍可控制自己和假人。FTB Teams 新增默认队伍及 `/ftbteams joinDefaultTeam`。
- 新增性能分析、Spark 和定位指令权限。专用服加载完成后显示 CARPET 大字与版本。进服联动提示仅保留机械动力。
- 新增快速刷怪笼、闪电苦力怕击杀玩家掉头颅、首领经验倍率。精英怪支持按生成时的规则设置生命上限，并在首领血条展示词条。
- 新增神化首领防护、CEI 宝石切割限制、机械动力列车与弹射器保护，以及 Sable 传送和组装保护。
- 锅炉、动力臂、漏斗、流体管网、动态机械手和 Applied Generators 能量单元可分别开启优化，默认全部关闭。动力臂和漏斗连续搜索失败后最多延迟 2 刻恢复。

## 1.2.0-rc1 (2026-12-14)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### Commands and compatibility

- Mod-specific rules now use `/carpet <mod_id> <rule>`. Rule replies show the current value, startup default, description and quick actions. Existing configuration keys stay valid.
- This release candidate does not meet Create CIR Addition 3.5.5’s minimum requirement of Carpet 1.2.0. Use a separate test instance and back up your world.

#### Create

- `/carpet create ejectorRangeCheck` checks projected horizontal distance and height. If a receiver moves out of range during flight, the remaining items return to the sender. Enabled by default.
- `/carpet create trainIntersectionProtection` holds scheduled trains half a block before a blocked cross signal. Ordinary signals and manual driving keep their usual behavior. Disabled by default.
- `/carpet create contraptionSpeedLimit` accepts `false` (default) or a positive RPM limit for linear actuators, gantries and bearings. Trains and free physics are unaffected.

#### Sable and Create Aeronautics

- `preventPlotyardTeleport` and `safeRespawn` guard against entering Sable’s internal storage coordinates. Both are enabled by default.
- `preventAssemblyDuplication` uses silent removal for Create mechanical arms and item drains. `preserveDisplayLinks` updates loaded display links when either endpoint moves within the dimension. Both default to `true`.
- `assemblyBlockLimit` caps blocks per assembly. `maxActiveStructures` checks loaded structures per dimension before new assembly. Both accept `false` (default) or a positive integer. The checks cover Sable commands and Simulated’s assembly tool.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- 模组规则改用 `/carpet <模组ID> <规则名>`，执行时显示当前值、启动默认值、简介和快捷按钮。原有存档配置键继续兼容。
- CIR Addition 3.5.5 要求 Carpet 1.2.0 正式版及以上。请在独立实例测试此候选版，并提前备份存档。
- `/carpet create ejectorRangeCheck` 默认开启，按投影后的水平距离和高度限制弹射投送。飞行中目标超出范围时，剩余物品返回发射端。
- `/carpet create trainIntersectionProtection` 默认关闭，让自动列车在受阻的连锁信号前半格停车，保留重新选路计时。
- `/carpet create contraptionSpeedLimit` 可限制活塞、滑轮、起重机与轴承的等效转速，默认 `false`，可设为正整数 RPM。
- `/carpet sable` 下的 `preventPlotyardTeleport` 与 `safeRespawn` 默认开启，防止玩家传送或重生到内部存储区。
- `preventAssemblyDuplication` 对机械臂和分液池执行静默移除。`preserveDisplayLinks` 在同维度组装或拆解时更新已加载链接器的端点。两者默认开启。
- `assemblyBlockLimit` 限制单次组装方块数，`maxActiveStructures` 按维度限制新组装时的已加载结构数。两者默认 `false`，可设为正整数，覆盖 Sable 指令与 Simulated 组装工具。

## 1.2.0beta (2026-12-12)

### English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

#### Commands and compatibility

- Added `/carpet check` for all players. It compares client and server versions and warns about client features that may be unavailable.
- Added `commandLocate` for vanilla `/locate`, `coeLocate` for `/coe locate`, and `cdgOilLocate` for `/cdg oil get` and `/cdg oil locate`.
- If you use Create CIR Addition, upgrade it to 3.5.5 or later.

#### Fake players

- With FTB Teams installed, use `/player <bot> joinFTBTeam <party>` to add an online fake player to a party by its unique name or short ID. The `fakePlayerJoinTeams` rule sets who can use this command.
- `/player <name> spawn` now looks up remote player profiles in the background so slow requests do not block server ticks.

#### Apotheosis and Cataclysm

- `apothBossGuard` restores boss damage limits and berserk phases. The server sends particles and half-health titles, including to clients without Carpet. Titles go to players within 64 blocks, or to everyone in the End for the Ender Dragon.
- With Cataclysm installed, Boss Guard applies 3× the default single-hit and DPS caps and 2× the default attack range limit, within Cataclysm's config bounds. The changes take effect without a restart. Disabling the rule restores the previous limits.

#### Create Enchantment Industry

- `ceiGemCutAllowance` sets the maximum purity the Gem Cutter can produce for Apotheosis gems. It defaults to `perfect`.

#### Documentation

- Updated the bilingual README with the new rules and optional mod integrations.

> Back up your world before upgrading.

### 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- 新增公开指令 `/carpet check`，可以对比客户端与服务端版本，并提示可能无法使用的客户端功能。
- 新增 `commandLocate`、`coeLocate` 和 `cdgOilLocate`，分别设置原版 `/locate`、`/coe locate` 和 `/cdg oil get`、`/cdg oil locate` 的使用权限。
- 若安装了 Create CIR Addition，请升级到 3.5.5 或更高版本。
- 安装 FTB Teams 后，可用 `/player <假人> joinFTBTeam <队伍>` 按唯一队名或短 ID 将在线假人加入队伍。`fakePlayerJoinTeams` 控制该指令的使用权限。
- `/player <名字> spawn` 改为在后台查询远程玩家档案，避免请求缓慢时阻塞服务端刻。
- `apothBossGuard` 恢复 BOSS 伤害限制与狂暴阶段。粒子和半血标题由服务端发送，客户端未安装 Carpet 也可看到。普通 BOSS 的半血标题发给 64 格内的玩家，末影龙则通知末地全体玩家。
- 安装灾变时，Boss Guard 将单次伤害和每秒伤害上限提高到默认值的 3 倍，攻击距离上限提高到默认值的 2 倍，均遵守灾变配置范围。配置支持热重载，关闭规则后恢复原值。
- `ceiGemCutAllowance` 限制附魔工业宝石切割机能产出的神化宝石纯度，默认为 `perfect`。
- 双语 README 已补充本次新增规则和可选联动说明。

> 更新前请备份存档。

## 1.1.2 (2026-12-11)

- Added `/carpet version`. On multiplayer servers it shows the server version and your client version or handshake status. <br> 新增 `/carpet version`。联机时显示服务端版本及自己的客户端版本或握手状态。
- The server now requests a client reply, retries twice and accepts late reports. Clients from 1.1.0fix and 1.1.1 can use their existing channels. Unreported versions are shown separately from outdated clients. <br> 服务端主动发起握手，最多重试两次，超时后仍接收迟到的回包。兼容 1.1.0fix 与 1.1.1 客户端的既有通道，区分版本未上报和已确认的旧客户端。
- `thunderstormCreeperSpawn` gives each naturally spawned creeper a 25% chance to be charged during thunderstorms. `thunderstormCreeperLightning` redirects only natural weather strikes and respects cover and lightning rods. <br> `thunderstormCreeperSpawn` 改为雷雨天自然生成时有 25% 概率带电。`thunderstormCreeperLightning` 仅调整自然落雷，保留头顶遮挡检查、避雷针优先级和召唤闪电的指定坐标。
- `oreDropLimit` now caps the original ore block at one when players mine with Silk Touch. It preserves Fortune yields and unrelated drops. <br> `oreDropLimit` 仅在玩家用精准采集挖矿时限制额外矿石方块，最多保留一个原矿。时运产量和无关掉落不受影响。
- Fixed CDG distillation batch scaling, including input and output capacity checks. `createDieselDistillationEfficiency` accepts `1x`, `2x`, `4x` and `8x`. Old `0.5x` settings revert to `1x`. <br> 修复 CDG 分馏倍率及进料和输出空间检查。`createDieselDistillationEfficiency` 保留 `1x`、`2x`、`4x`、`8x`，旧 `0.5x` 配置回到默认 `1x`。

## 1.1.1 (2026-12-10)

- Added thunderstorm charged-creeper natural spawns, 30% natural-lightning creeper strikes, non-consuming schematicannon printing, and a default-on ore drop cap. <br> 新增雷雨闪电苦力怕自然生成、30% 自然闪电雷击苦力怕、蓝图加农炮不消耗物品，以及默认开启的矿石掉落限制。
- Stopped sending the client version mismatch warning to players and introduced network channel version 1.1.0; clients without the channel may still join and receive a console notice. <br> 不再向玩家发送客户端版本不一致提示；启用网络通道 1.1.0，没有该通道的玩家仍可加入并在控制台提示。

## 1.1.0fix (2026-12-10)

- Fixed the client version handshake so 1.1.0 clients reliably send their version on current servers and remain connected to servers without the payload; client-dependent features no longer report a false mismatch. <br> 修复客户端版本握手：1.1.0 客户端会正常向当前服务端上报版本，连接没有该 payload 的旧服时也不会断连；依赖客户端的功能不再误报版本不同。

## 1.1.0 (2026-12-10)

- Fixed the client version handshake so 1.1.0 clients no longer send client_version to servers that do not register that payload; old servers remain joinable. <br> 修复客户端版本握手：1.1.0 客户端不会再向未注册该 payload 的旧服发送 client_version，旧服仍可进入。
- First stable release, containing all changes from `1.1.0beta-1` (client handshake and checks, creative flight boundary, cleanup command rework, P-point lifetime tracking, invader gear/drop fixes, Deeper and Darker armor migration, AE2 generator control, missing-mod notice). <br> 1.1.0 正式版，包含 `1.1.0beta-1` 的全部改动（客户端握手与检查、创造飞行边界、清理命令重构、P点寿命追踪、入侵者装备/掉落修复、幽邃黑暗护甲迁移、AE2 发电机控制、缺失模组提示）。

## 1.1.0beta-1 (2026-12-10)

- Rules whose optional mod is missing are now hidden from `/carpet`; after joining, a green notice lists the missing mods after two seconds with a GitHub Issues link. <br> 缺少可选模组时对应规则会从 `/carpet` 隐藏；玩家进服 2 秒后会收到绿色缺失模组提示，并附带 GitHub Issues 链接。
- Added `apothInvaderSpawnNearHavenDisabled` (`false`, `overworld`, `true`): blocks Apotheosis invader attempts when a Haven-tier player is within 64 blocks. <br> 新增 `apothInvaderSpawnNearHavenDisabled`（`false`、`overworld`、`true`）：半径 64 格内存在居所（Haven）层级玩家时阻止神化入侵者生成。
- Added `apothInvaderSpawnInModdedDimensions` (`false`, `default`, `true`) with an editable `neoforge_carpet-dimensions.toml` allow-list for modded adventure dimensions. <br> 新增 `apothInvaderSpawnInModdedDimensions`（`false`、`default`、`true`），模组冒险维度白名单可在 `neoforge_carpet-dimensions.toml` 中编辑。
- Invader equipment replacement now preserves each slot's original drop chance, and a death fallback guarantees one same-rarity affix item if the equipment chain lost it. <br> 入侵者装备替换会保留各槽位原掉落率；如果死亡时装备链没有产出同品质词条物品，会补掉一件保底词条装备。
- pothInvaderCataclysmDisabled now filters Cataclysm entries out of the Apotheosis invader candidate registry instead of cancelling the entity after it joins. Boss spawners therefore pick another valid invader instead of failing, and disabling the rule restores the entries. <br> pothInvaderCataclysmDisabled 改为从神化入侵者候选表中临时移除灾变条目，不再在实体加入后取消；Boss 召唤器会改选其他有效入侵者而不是召唤失败，关闭规则时恢复条目。
- Replaced the old cleanup subcommands with top-level /cleanup and /xpcleanup. Both permission settings default to ops and accept 	rue, 1, 2, 3, 4. /xpcleanup also removes landed Touhou Little Maid power points and reports the XP-orb and P-point counts separately. <br> 旧的清理子命令改为顶层 /cleanup 与 /xpcleanup；两个权限设置默认 ops，可选 	rue, 1, 2, 3, 4。/xpcleanup 同时清理落地的车万女仆 P点，并分别回报经验球和 P点数量。
- Added /lifetime tracking for landed Touhou Little Maid power points, including player-thrown, maid-fairy and other sources, plus pickup, maid/shrine absorption, timeout, destruction and command-cleanup removals. <br> /lifetime 新增落地车万女仆 P点追踪，记录玩家投掷、女仆妖精及其他来源，以及玩家吸收、女仆/神社吸收、超时、破坏和命令清除等消失原因。
- Added /carpet ae2Generators with crystal resonance and vibration chamber control, migrated from Create CIR Addition. It is disabled with a prompt when Create CIR Addition is older than 3.5.5. <br> 新增 /carpet ae2Generators，迁移 CIR Addition 的水晶谐振与谐振仓控制；CIR Addition 低于 3.5.5 时自动禁用并提示。
- Added a client-to-server version handshake. Features that need a matching client now require NeoForge Carpet 1.1.0+ (beta builds count) and show a red warning when the client is missing or too old. <br> 新增客户端版本握手。必须客户端配套的功能现在要求 NeoForge Carpet 1.1.0+（Beta 也算），客户端未安装或版本过低时显示红字提示。
- `/creativefly start` and client-dependent rules (`creativeNoClip`, `fogOff`, `smoothClientAnimations`, structure outline, creative fly speed/drag, extended health, stackable shulkers/compressed items) now run the client version check. <br> `/creativefly start` 与需要客户端配套的规则（`creativeNoClip`、`fogOff`、`smoothClientAnimations`、结构方块轮廓、创造飞行速度/阻力、扩展生命、超堆叠/压缩物品）现在都走客户端版本检查。
- Limited creative flight now draws a client-only green 3x3-chunk boundary box. The box refreshes every 5 seconds and is cleared on leaving the zone, disabling the rule, or `/creativefly clear`. <br> 受限创造飞行现在显示仅客户端可见的 3×3 区块绿色边界盒，每 5 秒刷新；离开区域、关闭规则或 `/creativefly clear` 时清除。
- Added overstacked inventory warnings for players without a matching client: shulker boxes above 1, eggs above 16 with `compressedEggs`, and any stack above the vanilla limit. Warnings are sent once per state with a 30-second cooldown. <br> 新增超堆叠背包提醒：无兼容客户端时，潜影盒超过 1、开启 `compressedEggs` 后鸡蛋超过 16、以及其他超过原版上限的堆叠会提示；同一状态只提示一次，30 秒防刷。
- Modded invader gear replacement now preserves rolled affixes and enchantments, while stripping source-item inherent lore/custom data/name/attributes and default enchantment levels. <br> 神化入侵者模组装备替换原版时，保留随机词条和附魔，剔除来源物品自带的 Lore、自定义数据、名称、属性和默认附魔等级。
- When Deeper and Darker is installed on the server, top-rarity invader armor can use Warden armor and diamond-tier can use Resonarium armor; otherwise it falls back to vanilla gear. <br> 服务端安装幽邃黑暗时，最高稀有度入侵者护甲可使用监守者套装，钻石档可使用谐振套装；否则回退原版装备。
- Rule warnings are now rendered inline after the rule line instead of being sent before the rule details. <br> 规则警告改为在规则行之后内联显示，不再提前单独播报。

## 1.0.8beta-2 (2026-12-10)

- `createDieselUndergroundOilInfinite` now marks a chunk as infinite only when a new pumpjack hole is placed after the rule is enabled, and only if the chunk is already high-yield oil (scanner high tier). It runs CDG's own `/cdg oil set infinity` through `/execute in <dimension> positioned <x> <y> <z>`, records the chunk and original amount in SavedData, and restores the recorded finite amount when the last pumpjack hole in that chunk is broken. Low/no-oil chunks and old holes are unchanged. Disabling the rule clears tracked infinities and resets all infinite chunks to 8,192,000 mB. <br> `createDieselUndergroundOilInfinite` 改为仅在新放置抽油井且区块为“大量原油”时，通过 `/execute in ... positioned ... run cdg oil set infinity` 标记无限，并登记区块与原值；拆掉该区块最后一个抽油井时恢复原值；低油/无油和旧井不变；关闭时清除登记并重置为 8,192,000 mB。
- Diesel distillation efficiency now scales the amount processed per batch (crude oil consumed and diesel/gasoline produced) while keeping the 60-tick processing time unchanged. Toggling the rule takes effect immediately and no longer writes a scaled duration into block NBT. <br> 柴油分馏效率改为放大每批处理量（原油消耗与柴油/汽油产出同比放大），单次 60 tick 时长不变；规则切换即时生效，不再把缩放后的时长写进方块 NBT。

## 1.0.8beta (2026-12-10)

- `createDieselUndergroundOilInfinite` now runs `/cdg oil set infinity` only when a new pumpjack hole is placed after the rule is enabled in an already high-yield oil chunk, records the chunk + original amount, and restores it when the last hole is broken. Low/no-oil chunks and old holes are unchanged; disabling clears tracked infinities. <br> `createDieselUndergroundOilInfinite` 改为：规则开启后，在“大量原油”区块新放置抽油井时执行 `/cdg oil set infinity`，登记区块与原值；拆掉最后一个井时恢复；低油/无油和旧井不变；关闭时清除登记的无限。
- `createDieselUndergroundOilInfinite` now applies only to chunks the CDG scanner classifies as high-yield (at least the average of the normal and infinite thresholds); low/no-oil chunks remain finite. Turning it off resets infinite chunks to 8,192,000 mB. <br> `createDieselUndergroundOilInfinite` 只对探测器判定为“大量原油”的区块生效（至少为普通阈值与无限阈值的平均值），低油/无油区块保持有限；关闭时无限区块重置为 8,192,000 mB。
- Turning off `createDieselUndergroundOilInfinite` now resets every infinite oil chunk to 8,192,000 mB (8,192 buckets); existing pumpjack holes keep their stored amount. <br> 关闭 `createDieselUndergroundOilInfinite` 时，把所有无限原油区块重置为 8,192,000 mB（8,192 桶）；旧井口保留自身数值。
- Clarified `createDieselUndergroundOilInfinite`: the infinite reserve is applied when a new pumpjack hole reads its chunk; existing pumpjack holes keep their stored finite amount. <br> 明确 `createDieselUndergroundOilInfinite`：只有新抽油井读取区块储量时生效，已存在的井口保留原有限储量。
- Diesel distillation efficiency now scales the amount processed per batch (input crude oil and output diesel/gasoline), while keeping the 60-tick processing time unchanged. Rules apply immediately and no longer write a scaled duration into block NBT. <br> 柴油分馏效率改为放大每批处理量（原油消耗与柴油/汽油产出同比放大），单次 60 tick 时长不变；规则即时生效，不再把缩放后的时长写进方块 NBT。
- Removed `createHosePulleyInfiniteFluids`; the rule did not work reliably and creative fluid tanks cover the use case. <br> 移除 `createHosePulleyInfiniteFluids`；该规则无法稳定生效，创造模式流体储罐已能覆盖需求。
- Unified the Apotheosis rule IDs under the `apoth` prefix: `apothBossDungeonDisabled`, `apothBossSpawnerBreakable`, `apothInvaderCataclysmDisabled`, `apothInvaderExtraMaterial`, `apothInvaderSpawnDisabled`, `apothInvaderNoModWeapon`, and `apothInvaderNoModArmor`. Existing config keys using `apotheosis...` are replaced by the new names. <br> 神化规则 ID 统一为 `apoth` 前缀；旧 `apotheosis...` 配置键改为新名称。
- Moved the Cataclysm invader filter to entity-join time, so enabling the rule while a world is loaded takes effect for the next spawn without restarting. <br> 灾变入侵者过滤改为实体加入世界时判断；在世界内开启规则后，下一次生成即生效，无需重启。
- `mobSpawnNetheriteGear` now changes only the material: the diamond replacement copies all data components from the original item, including Apotheosis affixes, enchantments, custom data, attribute modifiers, and current damage. Equipment drop chances remain on the mob slot. <br> `mobSpawnNetheriteGear` 现在只替换材质：钻石替换品复制原物品的全部数据组件，包括神化词缀、附魔、自定义数据、属性修饰符和当前耐久；装备掉落率仍由生物装备槽决定。
- Audited all Apotheosis rules; each can be toggled at runtime with `/carpet` and does not require a game restart or external config edit. <br> 已检查全部神化规则；均可在游戏内通过 `/carpet` 即时切换，不需要重启或改游戏外配置。

## 1.0.7 (2026-12-10)

- Added `displayURL` and `issueTrackerURL` to the mod metadata, activating the Website/Issues buttons in mod-list UIs. <br> 为模组元数据补上 `displayURL` 和 `issueTrackerURL`，激活模组列表中的“网站 / 问题”按钮。

## 1.0.7beta (2026-12-10)

- Added `mobSpawnNetheriteGear`: newly spawned mobs have netherite equipment replaced with diamond equivalents; `false`, `exceptNether`, or `true`. Default false. <br> 新增 `mobSpawnNetheriteGear`：新生成生物的下界合金装备替换为钻石装备；可选 false/exceptNether/true。默认关闭。
- Added Apotheosis invader controls: disable invader spawns; prevent Cataclysm mobs from becoming invaders; apothInvaderNoModWeapon/Armor replace modded equipment with vanilla gear scaled by invader rarity, using a JSON namespace array (false/true/array); true exempts Apotheosis items and Curios trinkets. All default false. <br> 新增神化入侵者控制：禁止入侵者生成、禁止选择灾变生物；aapothInvaderNoModWeapon/Armor 按入侵者稀有度把模组武器/护甲替换为原版装备，值为 false/true/JSON 命名空间数组；true 时豁免神化本体物品和 Curios 饰品。
- Added Create Diesel Generators rules: underground crude oil is infinite; crude oil distillation speed can be scaled to 0.5x/1x/2x/4x/8x (default 1x). The infinite oil rule defaults false. <br> 新增机械动力：柴油动力规则：地下原油视为无限；原油分馏速率可调为 0.5x/1x/2x/4x/8x（默认 1x）；地下原油无限默认关闭。
- Added CEI lightning rule: a 5x5x5 area around the charge target is also converted into CEI super experience blocks. Default false. <br> 新增附魔工业闪电规则：落雷目标周围 5×5×5 区域也转化为超经验方块。默认关闭。
- `createDeployerKeepsGantryScaffolding` now uses the normal `/carpet` permission instead of a fixed level-4 requirement. <br> `createDeployerKeepsGantryScaffolding` 改为普通 `/carpet` 权限，不再固定要求 4 级。
- Fixed CarryOn BLOCK carry handling when switching to spectator, and added a second no-drop guard for gantry shafts/scaffolding broken through Create's `BlockHelper` path. <br> 修复 CarryOn 搬运方块时切旁观不自动放回，并为 Create `BlockHelper` 破坏路径补上起重机杆/脚手架无掉落兜底。

## 1.0.6 (2026-12-10)

**简要更新 / Summary**

- Added Create/Apotheosis/CEI/CC&A/Sable/CarryOn compatibility rules: gantry scaffolding, CEI printer XP, hose pulley infinite fluids, liquid blaze burner shutdown/clearing, physical-structure beds, limited creative flight, spectator mode, CarryOn spectator handling, invader rarity materials, extended max health, random iron-golem armor and rage damage scaling, Apotheosis boss-dungeon/spawner controls, and chest loot overflow prevention with guaranteed-loot priority. <br> 新增机械动力/神化/附魔工业/CC&A/Sable/CarryOn 兼容规则：起重机脚手架、CEI 打印机经验、、带吸管烈焰人燃烧室熄灭/清空、物理结构床、受限创造飞行、旁观模式、CarryOn 旁观处理、入侵者稀有材料、扩展最大生命值、铁傀儡随机护甲与受伤加攻、神化 Boss 地牢/生成器控制，以及带必给优先级的宝箱战利品爆箱限制。
- Chest loot limits cover music discs, enchanted books, Apotheosis gems, vanilla equipment and modded namespace slots; stackable duplicates count as one logical slot, Create/Farmer's Delight get four slots, and guaranteed single-entry loot is exempt. <br> 宝箱限制覆盖唱片、附魔书、神化宝石、原版装备和模组命名空间槽位；同种可堆叠物品算一个逻辑槽，机械动力/农夫乐事 4 槽，单入口必给战利品豁免。
- Added GameTests for end city, buried treasure, woodland mansion and bastion treasure loot tables. <br> 新增末地城、埋藏的宝藏、林地府邸和堡垒遗迹宝箱表的 GameTest。

## 1.0.5 (2026-12-08)

**简要更新 / Summary**

- Added material/AE2/AE2LT/Apotheosis-rarity colors to hopper counter item names; Apotheosis items with different rarities are split into separate rows. Added gem dust, rose quartz and leaf colors. <br> 为漏斗计数器物品名加入材料、AE2、AE2LT 和神化稀有度颜色；神化物品按稀有度自动拆行。补充宝石粉、玫瑰石英和树叶颜色。
- Added /counter yield create|manual totals calculator with fraction multipliers, plus /counter and /counter yield tutorials. <br> 新增 /counter yield create|manual 总数量产率计算器，支持分数乘数，并加入 /counter 与 /counter yield 教程。
- Expanded `/lifetime` with more spawn and removal causes: death types, lightning, breeding, eggs, frogspawn/tadpoles, slime-family splits, potion spawns, Create contraption capture/restore, and Apotheosis/CEI additions. <br> 扩展 `/lifetime` 的生成与移除原因：死亡类型、闪电、繁殖、鸡蛋、青蛙卵/蝌蚪、史莱姆系分裂、药水生成、机械动力结构捕获/还原，以及神化/附魔工业补充。
- Corrected several Chinese names (石磨、动力合成器、动力砂轮、批量回收、轧机、回收台、迷你TNT) and keeps all three language files complete. <br> 修正石磨、动力合成器、动力砂轮、批量回收、轧机、回收台、迷你TNT 等中文名，三套语言文件保持完整。
- Stable release. <br> 正式版。

- Expanded `/lifetime` coverage: experience orb pickup/merge, mob despawn/conversion, hopper minecart collection, Create press/deployer/millstone/crafter/basin input consumption, Create Crafts & Additions rolling mill intake, CEI bulk salvaging/mechanical grindstone/crushing XP, AE2 Matter Cannon destruction and Tiny TNT drops, Create Super Glue/contraption entity spawn and removal, and Apotheosis boss/elite/invader/salvaging spawn sources. <br> 扩展 `/lifetime` 统计：经验球拾取/合并、生物自然消失/转化、漏斗矿车收集、机械动力冲压机/机械手/石磨/动力合成器/工作盆输入消耗、创想附加轧机收取、附魔工业批量回收/动力砂轮/粉碎经验颗粒、AE2 物质炮销毁与迷你TNT 掉落、强力胶实体和动态结构实体的生成/移除，以及神化 Boss/精英/入侵者/回收台生成来源。
- Split mob deaths into player kill, command kill (`genericKill` only), and other death; added the creeper explosion event with a two-color label, villager/pig lightning transformation removal/spawn sources, a zombie villager spawn source for villager infection (villagers themselves count as a death), and lightning spawn sources for natural, command, CEI super-enchant, overload crystal, AE2LT, channeling trident, and other lightning. Lightning removal is reported as one reason: strike ended. Super glue/paintings/item frames captured by a Create contraption are marked as captured, and restored entities as contraption blockification. <br> 将生物死亡细分为玩家击杀、指令击杀（仅 `genericKill`）和其他死亡；新增苦力怕爆炸事件（双色文字）、村民/猪被雷击转化的移除与生成来源、村民被感染的僵尸村民生成来源（村民本身统一记为死亡），以及自然、召唤、超越附魔、过载水晶、AE2LT、引雷三叉戟和其他闪电的生成来源。闪电结束统一记为“雷击事件结束”；强力胶/画/物品展示框被 Create 结构捕获时记为“被转化为机械动力结构”，还原时记为“机械动力实体方块化”。
- Added breeding, egg-hatching, frogspawn/tadpole growth, slime/magma cube/sludge split, oozing and infested potion spawn sources. <br> 新增生物繁殖、鸡蛋砸出鸡、青蛙卵孵化、蝌蚪成长、史莱姆/岩浆怪/污泥分裂，以及渗浆/寄生药水的生成来源。

## 1.0.4 (2026-12-07) — 紧急修复 / Emergency Fix

> 紧急修复：1.0.3 客户端启动时会因 `FillCommand_fillLimitMixin` 注入失败而无法加载任何存档。所有 1.0.3 客户端都应立即升级。 / Emergency fix: 1.0.3 clients could fail to load any world because of a failed `FillCommand_fillLimitMixin` injection. All 1.0.3 clients should update immediately.

- Fixed the client-side startup crash caused by `FillCommand_fillLimitMixin`. The mixin is shared by both sides, but the client's `FillCommand` has no matching injection point; the optional injection now skips on the client instead of failing the whole world load. <br> 修复 `FillCommand_fillLimitMixin` 导致的客户端启动崩溃。该 mixin 由双端共用，但客户端没有对应注入点；现在客户端会跳过该注入，不再让整个世界加载失败。

## 1.0.3 (2026-12-07)

- Fixed `createContraptionDrillStoneHardness` treating air, zero-hardness, or unbreakable blocks as stone. Air and bedrock are excluded, and detecting bedrock disables the stone-hardness substitution for 10 seconds so contraption drills can return. <br> 修复 `createContraptionDrillStoneHardness` 将空气、零硬度或不可破坏方块视为石头的问题。空气与基岩不再参与替换；检测到基岩时，石头硬度替代会失效 10 秒，让动态结构钻头能够返回。
- Added `fillLimit` for raising the maximum blocks a single `/fill` command may change; the vanilla gamerule still acts as a lower bound. Default `32768`, maximum `1000000`. <br> 新增 `fillLimit`，用于提高单次 `/fill` 指令可修改的方块上限；原版 gamerule 仍作为下限。默认 `32768`，最高 `1000000`。
- Added `createContraptionDrillRemovesLava`: contraption drills replace source lava they pass through with air. Flowing lava is left alone. Default `false`. <br> 新增 `createContraptionDrillRemovesLava`：动态结构动力钻头经过岩浆源时将其替换为空气，流动岩浆不受影响。默认关闭。

## 1.0.2 (2026-12-06)

- Added `allowWorldEditInSurvival` and `allowCompassTp` to control WorldEdit commands and navigation compass teleportation for non-creative players. Both default to `false`. Attempting to enable either without WorldEdit resets it to `false` and shows a chat message. <br> 新增 `allowWorldEditInSurvival` 和 `allowCompassTp`，分别控制非创造模式玩家的 WorldEdit 指令与导航指南针传送。两项默认关闭。缺少 WorldEdit 时，启用规则会恢复默认值并在聊天栏提示。
- Added `allowSpawningCreativePlayers` to control whether non-creative players can summon creative-mode fake players. This permission defaults to `false`. <br> 新增 `allowSpawningCreativePlayers`，用于控制非创造模式玩家召唤创造模式假人的权限，默认关闭。
- Added configurable execution checks for direct `/tp`, `/tellraw`, `/title`, `/say`, `/playsound`, and `/stopsound` commands. Vanilla still requires permission level 2 during parsing, including when `commandStopsound` is set to `self`. <br> 为直接执行的 `/tp`、`/tellraw`、`/title`、`/say`、`/playsound` 和 `/stopsound` 加入可配置的执行权限检查。原版解析仍要求 2 级权限，`commandStopsound=self` 也受此门槛限制。
- Added `/carpet itemCleanup` and `/carpet experienceCleanup` to clear dropped items and experience orbs. Both report the number of cleared entities in a yellow, localized message. Item cleanup warns that the items cannot be recovered. `commandItemCleanup` and `commandExperienceCleanup` default to permission level 2. With Create CIR Addition installed, `itemCleanup` points players to `/cir forceCleanup`. <br> 新增 `/carpet itemCleanup` 和 `/carpet experienceCleanup`，清理掉落物或经验球后，以玩家语言在黄色消息中回报数量。掉落物提示注明清理后无法找回。对应的 `commandItemCleanup` 和 `commandExperienceCleanup` 默认需要 2 级权限。安装 Create CIR Addition 时，`itemCleanup` 会提示使用 `/cir forceCleanup`。

- Added the console-only `/carpet serverOwner <player>` command and the public `/owner` query. The world saves a single owner by UUID, and assigning a new owner replaces the previous one. The owner can use kick, ban, pardon, ban list, and whitelist commands through the native permission checks. The assignment is broadcast to players. <br> 新增仅专用服控制台可执行的 `/carpet serverOwner <玩家>` 与公开查询指令 `/owner`。存档按 UUID 保存唯一服主，重新设置会替换上一任。服主可使用踢出、封禁、解封、封禁列表和白名单指令，设置完成后会向玩家广播。

- TNT, explosion, falling block, and projectile subscriptions now explain when their reports appear in chat. <br> TNT、爆炸、下落方块和投射物的订阅提示会说明事件触发后在聊天栏查看。

## 1.0.0 (2026-12-06)

- First stable release for Minecraft 1.21.1 and NeoForge 21.1.267+. <br> 面向 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的首个正式版。
- Players receive localized Create and Create CIR Addition integration notices two seconds after joining when the corresponding mods are installed. The Create notice links to the project repository. <br> 玩家进服两秒后会收到已安装的机械动力及 Create CIR Addition 联动提示。机械动力提示附带项目仓库链接。

## 0.4.3beta (2026-12-05)

- The attack/use selector on the fake-player Actions page displays its label once. <br> 假人动作页的攻击／使用切换按钮只显示一次当前动作名称。
- Create CIR Addition's recovery bin retains successive batches with their original expiry. Open menus preserve slot positions, and a partial claim leaves the rest available. <br> Create CIR Addition 回收箱保留连续清理的各批次与原到期时间。已打开窗口保持槽位顺序，背包空间不足时可继续领取剩余物品。
- Lifetime distinguishes CIR manual recovery, high-MSPT automatic recovery and forced deletion. <br> Lifetime 区分 CIR 手动回收、高 MSPT 自动回收和强制清除。
- Added the level-four `cirRedstoneLinkOptimization` and `cirQuantumScan` permission rules and `/log cirStorageSync` for CIR mounted storage compression metrics. <br> 新增默认 4 级的 `cirRedstoneLinkOptimization`、`cirQuantumScan` 和用于显示 CIR 随车库存压缩统计的 `/log cirStorageSync`。

## 0.4.2beta (2026-12-05)

- Added `createContraptionDrillStoneHardness`. When enabled, mechanical drills on Create contraptions use stone hardness for breakable blocks. The rule defaults to `false`. <br> 新增 `createContraptionDrillStoneHardness`，动态结构上的动力钻头可按石头硬度开采方块，默认关闭。
- Added command permission controls for Create CIR Addition's cleanup, force cleanup, home setup and AE2 generators. Cleanup defaults to permission level `1`. The other three default to `4`. <br> 新增 Create CIR Addition 清理、强制清理、设置主城及 AE2 发电控制权限。普通清理默认 `1` 级，其余三项默认 `4` 级。
- Added `commandDynamicQuery`, Create transfer counters for brass funnels and smart chutes, a full-storage pause mode for moving breakers, and train control permissions. <br> 新增结构查询权限、黄铜漏斗与智能溜槽吞吐计数、动态结构满仓暂停及列车操作权限。

## 0.4.1beta (2026-12-05)

- `/lifetime create` reports trains and other contraptions separately, and `/lifetime createTrains` counts whole trains in the current dimension. <br> `/lifetime create` 分开统计列车和其他动态结构，`/lifetime createTrains` 单独查看当前维度的列车，每列计一次。
- `/dynamic create [dimension]` and `/dynamic sable [dimension]` list world coordinates for loaded and saved structures. <br> `/dynamic create [维度]` 和 `/dynamic sable [维度]` 列出已加载结构和存档中结构的世界坐标。
- `/dynamic remove` removes one structure occupying the specified block. Train removal requires manual disassembly. The `commandDynamicRemove` rule defaults to `ops`. <br> `/dynamic remove` 清除占用指定坐标的一个结构。列车须手动拆解。权限规则 `commandDynamicRemove` 默认设为 `ops`。

## 0.4.0beta (2026-12-05)

**Beta test build for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world before upgrading. The network protocol remains compatible with `0.2.1`.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的 Beta 测试版。** 升级前请备份存档。网络协议继续兼容 `0.2.1`。

- Fake player action page: attack/use, movement and jump buttons now toggle between run and stop for continuous or interval actions; one-shot actions grey out for 4 ticks; changing a preceding control force-stops the old action on the server. Added jump with once/continuous/interval modes and a red **Stop all actions** row that runs `/player <name> stop`. <br> 假人动作页：攻击/使用、移动和跳跃在持续/间隔模式下，执行按钮会在“执行/停止”间切换；单次动作按下后置灰 4 tick；修改前置控件时服务端强制停止旧动作。新增跳跃（单次/持续/间隔）以及红色“终止一切动作”，对应 `/player <name> stop`。
- Added the `announceSettingChanges` rule (`true` / `ops` / `false`, default `false`) to broadcast `/carpet` rule changes to all players, permission level 1+ players, or nobody. <br> 新增 `announceSettingChanges` 规则（`true` / `ops` / `false`，默认 `false`），按全服、权限等级 1+ 或不通报来广播 `/carpet` 规则修改。
- Added Create carriage collisions to standing fake players' movement. Clients with NeoForge Carpet interpolate the bot in carriage coordinates during acceleration and braking. <br> 站在 Create 车厢上的假人移动时会检查车厢碰撞体。装有 NeoForge Carpet 的客户端按车厢坐标插值，改善加减速时的显示位移。

- Ported `lagFreeSpawning` using a native-compatible collision fast path. The rule defaults to off. <br> 补齐 `lagFreeSpawning`，通过碰撞快速路径减少自然刷怪扫描，默认关闭。
- Completed Scarpet chunk, damage, death, riding and contact callbacks. Added client rendering for `draw_shape` and fixed vanilla particle fallback on Minecraft 1.21.1. <br> 补齐 Scarpet 区块、伤害、死亡、乘骑和接触回调，接入 `draw_shape` 客户端渲染并修复 1.21.1 的原版粒子回退。
- Budding block piston movement and TNT-specific rules use data pack tags. Scarpet can observe native explosions and thunderstorm lightning. <br> 母岩活塞移动及 TNT 专用规则支持数据包标签，Scarpet 可监听原版爆炸与雷暴落雷。

## 0.3.4alpha (2026-12-05)

**Alpha test build for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world before upgrading.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的 Alpha 测试版。** 升级前请备份存档。网络协议沿用 `0.2.1`。

- `movableBlockEntities` carries inventories in eligible block entities, including Create item vaults, Twilight Forest wooden chests, AE2 Sky Stone Chests and supported Supplementaries containers. Fixed duplicate inventory capture when Supplementaries also handles piston movement. <br> `movableBlockEntities` 支持保留原版和已适配模组容器的库存，包括 Create 物品保险库、暮色森林木箱、AE2 陨石箱及部分 Supplementaries 容器。修复了与 Supplementaries 活塞功能同时开启时重复捕获库存的问题。
- Added the independent `movableShulkerBox` rule and `moreLightning` for more frequent natural lightning near real players during thunderstorms. Both default to off. <br> 新增独立的潜影盒移动规则 `movableShulkerBox`，以及雷暴期间提高真人附近自然闪电尝试频率的 `moreLightning`。两项默认关闭。
- Ported `fastRedstoneDust` and restored `commandTick` for setting the vanilla `/tick` permission level. <br> 移植 `fastRedstoneDust`，并恢复用于设置原版 `/tick` 权限等级的 `commandTick`。
- Added `creativeNoClip` and `creativeOpenContainerForcibly`. Expanded Lifetime's mob spawn reasons and Create contraption transfer tracking. <br> 新增 `creativeNoClip` 和 `creativeOpenContainerForcibly`，扩充了 Lifetime 的生物生成原因及 Create 动态结构物品转移追踪。

## 0.3.2alpha (2026-12-04)

**Alpha test build for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world and test on a copy before upgrading. Network protocol `0.2.1` is still supported.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的 Alpha 测试版。** 升级前请备份存档，并在副本上测试。网络协议沿用 `0.2.1`。

### New features / 新功能

- Show an installation hint for the fake player's equipment, Curios and action pages when the client opens its main inventory without NeoForge Carpet. <br> 客户端未安装 NeoForge Carpet 时，打开假人背包会提示安装后可查看装备、饰品和动作。
- Lifetime identifies block-breaking drops and Infernal Mobs loot, and records Create fan processing as the end of the input and the start of the output. <br> Lifetime 新增方块破坏掉落和稀有精英怪战利品来源，并分别记录 Create 鼓风机原料结束和产物生成。

### Bug fixes / 问题修复

- Fixed splitting and merging compressed empty shulker boxes, eggs, ender pearls and empty buckets in supported inventories when the client does not have the mod. Fixed bulk extraction from Create item vaults when the corresponding rules are enabled. <br> 修复未安装模组的客户端拆分和合并空潜影盒、鸡蛋、末影珍珠与空桶压缩堆叠的问题。开启对应规则后，Create 物品保险库可批量输出。
- Fixed standing fake players drifting on slow Create train curves and gentle slopes. <br> 修复站立假人在 Create 列车低速过弯和缓坡上漂移的问题。
- Apply `limitedPVPDamage` independently to AE2LT railgun impact and execution damage. A limit of 40 allows up to 40 health points per stage. <br> `limitedPVPDamage` 对 AE2LT 电磁炮的普通命中和处决伤害分别封顶。设为 40 时，每段最多扣 40 点生命。

## 0.3.0alpha (2026-12-04)

**Early alpha for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world save before upgrading. This release uses network protocol `0.2.1`.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的早期测试版。** 升级前请备份存档。网络协议为 `0.2.1`。

### English

- Added optional Scarpet integration for KubeJS 7+ and Rhino. Server scripts can register JavaScript functions for `kubejs_call`. The single-player owner and server operators receive a login notice when the integration is active. The release keeps practical Scarpet apps and libraries.
- Added `/carpet` rule search and completion. `/log serverLoad` shows server process CPU and JVM heap use in Tab, with CPU thresholds at 30%, 50%, 70%, 80% and 90%.
- Ported `/profile health`, `/profile entities`, `/perimeterinfo` and `/track`.
- Added spawn tracking, sprint tests, rate controls, mocking and cap overrides. `/log pathfinding` shows qualifying path searches.
- Ported `optimizedTNT` and `tntRandomRange`. Both rules skip AE2LT Overload TNT.
- Revalidated string farms in both orientations, including stopping, restarting and disabling an active farm.

### 中文

- 新增可选的 KubeJS 7+ 与 Rhino 联动。可在服务端用 JavaScript 注册供 `kubejs_call` 调用的函数。联动生效时，单人存档主人和服务端 OP 登录后会收到提示。发行包保留常用 Scarpet 应用和脚本库。
- `/carpet` 支持规则搜索与补全。`/log serverLoad` 在 Tab 显示服务端 CPU 和 JVM 堆内存占用，CPU 阈值为 30%、50%、70%、80% 和 90%。
- 移植 `/profile health`、`/profile entities`、`/perimeterinfo` 和 `/track`。
- 加入刷怪追踪、加速测试、轮数调整、模拟刷怪、上限设置和 `/log pathfinding` 寻路日志。
- 移植 `optimizedTNT` 和 `tntRandomRange`，两项规则均跳过 AE2LT 过载 TNT。
- 复测东西向与南北向刷线机，覆盖停水、重新供水和运行中关闭规则。

## 0.2.2alpha (2026-12-04)

**Early alpha for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world save before upgrading. Network protocol `0.2.1` remains compatible with 0.2.1alpha.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的早期测试版。** 升级前请备份存档。网络协议为 `0.2.1`，可与 0.2.1alpha 联机。

### English

- Fixed creative inventory sync and whole-stack drops for compressed eggs, ender pearls and empty buckets. An empty Create depot accepts all 64 with the matching rule enabled.
- Added colored Lifetime causes and distinct explosion, cactus, lava, fire, void, cleanup and Create chute removal reports.
- Added Lifetime selector filters, mob-cap filtering, CSV event recording and the `/log lifetime` Tab footer.
- Added SiliconeDolls-style fake player naming, inventory controls, automation, residency and `/bot` groups. Existing fake player and Create behavior is covered by regression tests.
- Ported `/draw` including spheres, balls, diamonds, pyramids, cones, cylinders, cuboids and replacement filters.

### 中文

- 修复鸡蛋、末影珍珠和空桶压缩堆叠在创造栏的同步和整堆抛出。开启对应规则后，Create 空置物台可收取全部 64 个。
- Lifetime 为生成和移除原因着色，并单列爆炸、仙人掌、岩浆、火焰、虚空、指令清除和 Create 溜槽收取。
- 增加 Lifetime 的实体选择器、刷怪上限筛选、CSV 事件记录和 `/log lifetime` Tab 显示。
- 增加 SiliconeDolls 风格的假人命名、背包权限、自动化、驻留和 `/bot` 分组，回归验证现有假人和 Create 联动功能。
- 移植 `/draw`，支持空心球、实心球、菱形、棱锥、圆锥、圆柱、长方体及替换筛选。

## 0.2.1alpha (2026-12-03)

**Early alpha for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your world save before upgrading.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的早期测试版。** 升级前请备份存档。

### English

- Updated the network protocol to `0.2.1`. When both sides have NeoForge Carpet installed, older versions cannot connect to this release. Clients without the mod retain access to server commands and the fake player's main inventory.
- Fixed empty shulker box count loss during creative inventory changes, whole-stack drops, item pickup and hopper transfers. Create's brass funnel can extract the configured number of boxes with `stackableShulkerBoxes` enabled.
- Added Lifetime reports by item ID, source reporting for vanilla drops and Create machines, and CEI open-pipe experience orbs. `/lifetime sable` reports existing and loaded structures and counts additions and removals.
- Fixed fake player equipment sync on spawn and standing movement on Create trains. Added Shift + left-click for armor and Curios in the compact equipment screen.
- Added `/log explosions` with brief and full reports. TNT classification checks the registry path, the fuse and the detonation event.
- Fixed startup rule persistence through `/carpet setDefault`, including `fogOff`. Expanded `/spawn entities` with category and persistent-entity options.

### 中文

- 网络协议升级至 `0.2.1`。双方都安装本模组时，旧版无法与本版互连。未安装本模组的客户端仍可使用服务端指令并打开假人主背包。
- 修复空潜影盒在创造背包操作、整堆投掷、拾取和漏斗转移时的数量异常。启用 `stackableShulkerBoxes` 后，Create 黄铜漏斗可按设定数量批量取出。
- Lifetime 支持按物品 ID 查询，并细分原版掉落、Create 机器输出和 CEI 敞口管道经验球的来源。`/lifetime sable` 可查看现存、已加载、新增和移除的物理结构。
- 修复假人生成时的装备同步及站在 Create 列车上的位移。精简装备页布局，盔甲与 Curios 饰品支持 Shift＋左键快捷穿戴和取回。
- 新增 `/log explosions` 的简要与完整模式。TNT 日志按注册名、延时引信和实际爆炸事件判定。
- 修复 `/carpet setDefault` 对 `fogOff` 等规则的默认值保存。`/spawn entities` 支持按生物类别查询并纳入持久生物。

## 0.2.0alpha (2026-12-03)

**Early alpha for Minecraft 1.21.1 and NeoForge 21.1.267+.** Back up your saves before upgrading and test on a copy.

**适用于 Minecraft 1.21.1 和 NeoForge 21.1.267+ 的早期测试版。** 升级前请备份存档，并在副本上测试。

### English

- Added `limitedPVPDamage`, `PVPcontrol` and `disablePVP` for final damage caps, localized warnings and kicks, and a dedicated server PvP toggle that persists to `server.properties`.
- Added `/lifetime` entity tracking. Create 6.0.10 reports belt and funnel intake, fan destruction, and crushing wheel intake or destruction without a recipe.
- Added `stackableShulkerBoxes` for empty vanilla shulker boxes in physical inventories, with a configurable limit of up to 64. Filled boxes and AE2 network storage retain their limits.
- Fake player inventory, equipment and action pages follow Minecraft's client language and support `F3+T` resource reloads. Clients without NeoForge Carpet can open the main inventory in a vanilla menu.

### 中文

- 新增 `limitedPVPDamage`、`PVPcontrol` 和 `disablePVP`，支持 PvP 最终伤害封顶、本地化警告与踢出，以及写入 `server.properties` 的专用服 PvP 开关。
- 新增 `/lifetime` 实体寿命追踪。Create 6.0.10 可区分传送带吸收、漏斗收集、风扇加工销毁，以及粉碎轮收取与无配方销毁。
- 新增 `stackableShulkerBoxes`，支持普通物品槽中的原版空潜影盒堆叠，最高 64。装有物品的盒子和 AE2 网络存储按原有规则处理。
- 假人背包、装备和动作三页跟随 Minecraft 客户端语言，支持 `F3+T` 重载资源。未安装本模组的客户端仍可通过原版界面打开假人主背包。
