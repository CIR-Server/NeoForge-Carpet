# NeoForge Carpet for 1.21.1

[![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-green)](https://www.minecraft.net/)
[![NeoForge 21.1.267+](https://img.shields.io/badge/NeoForge-21.1.267%2B-orange)](https://neoforged.net/)
[![MIT License](https://img.shields.io/badge/License-MIT-lightgrey)](LICENSE)

> [!WARNING]
> **NeoForge Carpet is in beta testing. Back up your world before installing or upgrading, and test on a copy of the save.**
>
> **NeoForge Carpet 仍处于 Beta 测试阶段。安装或升级前请先备份存档，并在副本上测试。**

>**Cannot be installed with Rolling Gate, Carpet Neoforged, Bedsheet.**
>
>**无法与Rolling Gate, Carpet Neoforged, Bedsheet, 和Curtain同时安装。**

NeoForge Carpet is an unofficial NeoForge port of [Fabric Carpet](https://github.com/gnembon/fabric-carpet). It brings most of Carpet's core tools to Minecraft 1.21.1, including diagnostics, hopper counters, fake players and Scarpet.

NeoForge Carpet 是 Fabric Carpet 的非官方 NeoForge 移植版，为 Minecraft 1.21.1 提供大部分核心工具，包括诊断、漏斗计数、假人和 Scarpet。

[Installation / 安装](#installation--安装) · [Highlights / 新增与增强](#highlights--新增与增强) · [Commands / 指令](#commands--指令) · [Rules / 规则](#rules--规则) · [Scarpet events and shapes / Scarpet 事件与形状](#scarpet-events-and-shapes--scarpet-事件与形状) · [Changelog / 更新日志](CHANGELOG.md)

## Installation / 安装

| Dependency / 依赖 | Required / 必需性 | Version or role / 版本或用途 |
| --- | --- | --- |
| Minecraft: Java Edition | **Required / 必需** | 1.21.1 |
| NeoForge | **Required / 必需** | 21.1.267 or later in the 21.1.x line / 21.1.267 或更新的 21.1.x |
| Java | **Required / 必需** | 21 |

Back up your world and replace the previous NeoForge Carpet JAR in `mods/`. Restart the game or server to load the update. Clients without the mod can use server commands, receive localized chat and Tab text, and open the fake player's main inventory. [GitHub releases](https://github.com/CIR-Server/NeoForge-Carpet/releases)

备份存档后，替换 `mods/` 中的 NeoForge Carpet JAR，再重启游戏或服务器。未安装本模组的客户端仍可使用服务端指令、接收本地化聊天和 Tab 文案，并打开假人主背包。 [GitHub 发行页](https://github.com/CIR-Server/NeoForge-Carpet/releases)

### Optional integrations / 可选联动

| Mod or tool / 模组或工具 | Required / 必需性 | Integration / 联动内容 |
| --- | --- | --- |
| Create | Optional / 可选 | Fake players can stand on moving trains and run schedules from valid conductor seats. Lifetime recognizes machine outputs and removals. Funnels support empty shulker box transfers with `stackableShulkerBoxes`. `movableBlockEntities=true` lets pistons move item vault parts with their inventories, using Create's connectivity rules to reform the vault. Tested with Create 6.0.10. <br> 假人可站在运行中的列车上，也可在符合条件的驾驶座上执行时刻表。Lifetime 可区分机器输出和移除原因。开启 `stackableShulkerBoxes` 后支持漏斗转移成堆的空潜影盒。开启 `movableBlockEntities` 后，活塞可连同库存移动物品保险库的组件，保险库按 Create 的规则重新连接。已测试 Create 6.0.10。 |
| Create Aeronautics and Sable | Optional / 可选 | Supports fake players on physics structures. `/lifetime sable` reports existing, loaded, added and removed structures. <br> 支持假人在物理结构上活动。`/lifetime sable` 可查询现存、已加载、本次新增和移除的结构。 |
| Create: Enchantment Industry (CEI) | Optional / 可选 | Lifetime identifies experience orbs released from open fluid pipes. <br> Lifetime 可识别敞口流体管道释放的经验球。 |
| Inventory Profiles Next (IPN) | Optional / 可选 | Sorting support for the fake player's main inventory. The equipment and action pages stay outside the sorting area. <br> 支持整理假人主背包，装备与动作页独立于整理范围。 |
| Curios API | Optional / 可选 | The equipment page shows and edits the fake player's Curios slots. Equipping follows Curios slot rules and grants its effects. <br> 装备页可直接穿戴、取下假人的 Curios 饰品，槽位限制与饰品效果由 Curios 处理。 |
| Applied Energistics 2 (AE2) | Optional / 可选 | `movableAmethyst=true` lets pistons move matching budding quartz blocks. `explosionNoBlockDamage=true` disables the Tiny TNT terrain damage. `movableBlockEntities=true` also moves the two Sky Stone Chests. ME storage keeps its item limits. <br> 开启 `movableAmethyst` 后活塞能推动符合条件的赛特斯母岩。开启 `explosionNoBlockDamage` 后，迷你 TNT 不会破坏地形。开启 `movableBlockEntities` 后，两种陨石箱也可推动。ME 存储沿用自身的物品上限。 |
| Twilight Forest | Optional / 可选 | `movableBlockEntities=true` supports its wooden chests and trapped chests. <br> 开启 `movableBlockEntities` 后可推动暮色森林的木箱与陷阱箱。 |
| Supplementaries | Optional / 可选 | `movableBlockEntities=true` supports eligible storage and display blocks such as the lunch basket, item shelf and pedestal. Compatible with Supplementaries' own piston movement setting. <br> 开启 `movableBlockEntities` 后可推动符合条件的午餐篮、物品架、展示台等方块，并兼容 Supplementaries 自带的活塞移动设置。 |
| AE2 Lightning Tech (AE2LT) | Optional / 可选 | `movableAmethyst=true` lets pistons move matching budding crystals. With `explosionNoBlockDamage=true`, a dedicated mixin suppresses Overload TNT terrain destruction and keeps its lightning strikes. <br> 开启 `movableAmethyst` 后可推动符合条件的过载水晶母岩。开启 `explosionNoBlockDamage` 后，独立 Mixin 拦截过载 TNT 的地形破坏，保留闪电。 |
| ExtendedAE and NeoEcoAE | Optional / 可选 | `movableAmethyst=true` lets pistons move matching registered budding blocks. <br> 开启 `movableAmethyst` 后，活塞可推动符合条件的注册母岩。 |
| Apotheosis and Farmer's Delight | Optional / 可选 | Included in the tested server combination. <br> 神化与农夫乐事均已纳入服务端组合测试。 |
| KubeJS 7+ and Rhino | Optional / 可选 | `ScarpetEvents.call` registers server-side JavaScript callable from Scarpet. `CarpetBots` controls fake players, which KubeJS recognizes with `player.isFake()`. <br> 可通过 `ScarpetEvents.call` 注册 Scarpet 可调用的服务端 JavaScript。`CarpetBots` 可控制假人，KubeJS 可用 `player.isFake()` 识别假人。 |
| MCDReforged Bot | Optional / 可选 | The plugin recognizes Carpet-style `[local]` join messages. Its default bot name prefix is `bot_`. <br> Bot 插件可识别 Carpet 风格的 `[local]` 上线日志，默认假人名称前缀为 `bot_`。 |

## Highlights / 新增与增强

**Localized mob caps and a classic mode.** `/log mobcaps` displays colored counts and caps on two localized lines. `/log carpetLegacyMobcaps` restores the single-line Carpet layout and colors. The two styles share one subscription and retain the selected dimension when you switch. `/log tps` shows TPS and MSPT. At a target of 20 TPS, its load colors change from green to yellow, gold, red and magenta at 25, 30, 40 and 50 MSPT. In single-player, hold Tab after subscribing to see the footer.

**本地化刷怪上限与原版样式。** `/log mobcaps` 用两行本地化文案显示彩色数量和上限。`/log carpetLegacyMobcaps` 保留 Carpet 原版的单行布局和配色。两个样式互斥，切换时保留所选维度。`/log tps` 可显示 TPS 和 MSPT，目标为 20 TPS 时按 25、30、40、50 MSPT 从绿色依次切换到黄色、金橙色、红色和品红色。单人游戏订阅后按住 Tab 即可查看页脚。

**Redesigned fake player inventory with Curios.** Right-click a bot or run `/player <name> inventory`. With the mod on the client, the three pages are **Inventory**, **Equipment** and **Actions**. The 36 main slots support sorting. Shift-click on the inventory page moves items between main inventories. On the Equipment page, use Shift + left-click to equip items in eligible empty armor or Curios slots and to return equipment to your inventory. Place items in the offhand slot directly. The three pages follow the client's Minecraft language. A resource pack can override their labels and feedback through `assets/neoforge_carpet/lang/`. Press `F3+T` to reload client resources.

**重做假人背包并支持 Curios。** 右键假人或输入 `/player <名字> inventory`。客户端安装后提供**背包、装备、动作**三页。主背包的 36 格可排序。背包页中的 Shift 快速转移只经过双方主背包。装备页支持 Shift＋左键，将盔甲和饰品穿戴到符合条件的空槽，也可以取回装备。副手可直接放入物品。三页界面跟随 Minecraft 客户端语言。资源包可通过 `assets/neoforge_carpet/lang/` 覆盖界面文案和动作反馈，按 `F3+T` 重载客户端资源。

**String farm restoration, enabled by default.** `tripwireDupeReintroduced` restores shears disarming and supports the common two-hook, two-string water design. Water supplied through waterlogged trapdoors can produce string continuously, stop and resume. Set the rule to `false` to restore NeoForge's behavior. [NeoForge tripwire patch](https://raw.githubusercontent.com/neoforged/NeoForge/1.21.1/patches/net/minecraft/world/level/block/TripWireHookBlock.java.patch)

**刷线机修复回退，默认开启。** `tripwireDupeReintroduced` 恢复旧版剪刀剪线特性，支持常见的双钩双线式水流刷线机。含水活板门供水时可持续产线，关水可停机，再开水可重启。设为 `false` 可恢复 NeoForge 的行为。

**Expanded piston and stacking rules.** `movableAmethyst` covers vanilla budding amethyst and non-block-entity members of the shared `#c:budding_blocks` block tag. The three compression rules can raise ordinary slot limits to 64 for eggs, ender pearls and empty buckets. Filled buckets and AE2 digital storage keep their original limits.

**扩展母岩推动与物品堆叠。** `movableAmethyst` 覆盖原版紫水晶母岩，以及 `#c:budding_blocks` 方块标签中没有方块实体的成员。三个压缩规则可把普通容器槽中的鸡蛋、末影珍珠及空桶上限提高到 64。装满的桶和 AE2 数字存储沿用原上限。

**Empty shulker boxes in physical inventories.** Set `/carpet stackableShulkerBoxes true` for 64 boxes per slot or supply a limit from 2 to 64. The rule defaults to `false`. Filled boxes, boxes with pending loot, and AE2 network storage keep their limits. Dropping or transferring a stack preserves its item count, and separate shulker box drops stay separate on the ground.

**普通物品槽的空潜影盒堆叠。** 使用 `/carpet stackableShulkerBoxes true` 可叠 64 个，也可指定 2–64 的上限。默认 `false`。装有物品或待生成战利品的盒子，以及 AE2 网络存储沿用原上限。投掷和转移保留整堆数量，地面上的不同掉落物各自独立。

**PvP rules.** `limitedPVPDamage` caps each final PvP damage instance after armor, effects and absorption. AE2LT railgun impact and execution damage count separately. `PVPcontrol` warns the attacker in their client language and disconnects them if they keep attacking within the warning window. `disablePVP` turns off PvP and updates `server.properties` on dedicated servers. Turning it off restores the prior PvP setting.

**PvP 规则。** `limitedPVPDamage` 对减伤和吸收结算后的每一段 PvP 伤害分别封顶。AE2LT 电磁炮的普通命中和处决伤害分开结算。`PVPcontrol` 使用攻击者的客户端语言发出警告，警告窗口内继续攻击会被踢出。`disablePVP` 关闭 PvP 并在专用服写入 `server.properties`，关闭规则时恢复原有 PvP 设置。

**Server-side localization.** `/language` supports English, Simplified Chinese and Traditional Chinese. `auto` follows the client's language. The server can send translated text to clients through the vanilla chat and Tab protocols.

**服务端本地化。** `/language` 支持英文、简体中文和繁体中文，`auto` 跟随客户端语言。服务端可以通过原版聊天和 Tab 协议发送已翻译的文字。

## Commands / 指令

Square brackets mark optional arguments. `/carpet <rule>` shows a rule. Operators can set a value for the current session with `/carpet <rule> <value>` or save a world startup value with `/carpet setDefault <rule> <value>`.

方括号表示可选参数。`/carpet <规则>` 查看规则，`/carpet <规则> <数值>` 在有权限时修改规则。

Type part of a rule name, such as `/carpet shu`, and press Tab to complete it. The same search works for candidate values and startup defaults. Use `/carpet list <keyword>` to search names, categories and descriptions in your selected language.

输入规则名的一部分后按 Tab 即可补全。例如 `/carpet shu` 会匹配 `shulkerSpawningInEndCities` 和 `stackableShulkerBoxes`。候选值和启动默认值也支持片段匹配。`/carpet list <关键词>` 可按名称、分类或当前语言的描述搜索。

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `/carpet` | 规则菜单 | `list`, `list defaults`, `list <category or keyword>` | Opens the rules and diagnostics menu or filters the registered rules. <br> 打开规则和诊断菜单，或筛选已注册规则。 |
| `/carpet setDefault` and `removeDefault` | 设置与重置启动默认值 | `setDefault <rule> <value>`, `removeDefault <rule>` | Saves a startup value in `neoforge_carpet-server.toml` or restores the built-in default. `/carpet <rule> <value>` applies for the current session. <br> 在 `neoforge_carpet-server.toml` 保存启动默认值，或恢复内置默认值。`/carpet <规则> <值>` 在本次开服期间生效。 |
| `/carpet tps` | TPS / MSPT 查询 | — | Reports server tick rate and tick time. <br> 查询服务端刻速和每刻耗时。 |
| `/carpet mobcaps` and `/spawn mobcaps` | 刷怪上限查询 | `[dimension]` | Shows loaded mob counts and global caps. Defaults to the current dimension. <br> 查询已加载生物数量和对应全局上限，默认当前维度。 |
| `/spawn list` and `/spawn entities` | 刷怪候选与实体查询 | `list <pos>`, `entities [category [all]]` | Checks spawn candidates or lists loaded entities in the current dimension. Add a mob category for clickable coordinates and `all` to include persistent mobs. <br> 检查候选刷怪类型或查询当前维度已加载实体。指定生物类别后列出可点击传送的坐标，追加 `all` 纳入持久生物。 |
| `/spawn tracking` | 自然刷怪追踪 | `start [<from> <to>]`, `stop`, `<category>` | Reports natural spawning rounds and recent positions. An optional box applies in the selected dimension. <br> 统计自然刷怪轮次并查看近期生成坐标，可在当前维度框选范围。 |
| `/spawn test` | 加速刷怪测试 | `[ticks [counter]]` | Starts tracking, resets hopper counters and starts a vanilla tick sprint. The default is 72,000 ticks. <br> 开启追踪、重置漏斗计数并执行原版游戏刻冲刺，默认 72,000 刻。 |
| `/spawn rates` | 自然刷怪轮数 | `<category> <rounds>`, `reset` | Sets the number of spawn rounds per eligible chunk for a category. Zero disables its rounds. <br> 设置指定类别在单个合格区块的刷怪尝试轮数，填 0 可停用该类别的轮次。 |
| `/spawn mocking` | 模拟自然刷怪 | `true`, `false` | Uses native spawn checks and records simulated results while preventing mob insertion. <br> 保留原生刷怪检查，将通过的结果计入模拟统计并拦截实体入场。 |
| `/spawn mobcaps set` | 设置刷怪上限 | `<hostile cap>`, 1–1400 | Sets the base hostile cap and scales the other categories proportionally. <br> 设置敌对生物的基础上限，并按相同比例调整其他类别。 |
| `/info block` | 方块信息 | `<pos> [grep <regex>]` | Shows block information with an optional text filter. <br> 查询方块信息，可按正则表达式筛选。 |
| `/distance` | 距离测量 | `from [pos]`, `to [pos]`, `from <pos> to <pos>` | Measures straight-line, horizontal and Manhattan distance. <br> 测量直线、水平和曼哈顿距离。 |
| `/profile health` | 游戏刻耗时分析 | `[ticks]` | Reports average server tick time and timings by dimension and subsystem. <br> 报告服务端平均刻耗时，并按维度和子系统列出用时。 |
| `/profile entities` | 实体耗时分析 | `[ticks]` | Ranks ticking entities and block entities by updates and time per server tick. <br> 按每刻更新次数和用时排行实体与方块实体。 |
| `/perimeterinfo` | 刷怪范围检查 | `[<pos> [mob]]` | Scans loaded columns between 24 and 128 blocks from the center and reports ground, water and optional mob-specific candidates. <br> 检查距中心 24 至 128 格的已加载区域，报告地面、水中及指定生物的候选点。 |
| `/track villager` | 村民 AI 追踪 | `breeding`, `iron_golem_spawning`, `clear` | Shows breeding and golem state through temporary labels and particles. <br> 用临时标签和粒子显示村民繁殖及铁傀儡生成相关状态。 |
| `/language` | 个人语言 | `auto`, `en_us`, `zh_cn`, `zh_tw` | Chooses the user's saved language and refreshes the Tab text. <br> 保存个人语言选择并刷新 Tab 文案。 |
| `/counter` or `/carpet counter` | 漏斗计数查询与重置 | `[color]`, `[color] realtime`, `[color] reset` | Shows counted items and hourly rates when `hopperCounters` is on. Counter values reset at server restart. <br> 开启漏斗计数后查询总量与每小时速率，可按颜色重置。重启服务端会清空计数。 |
| `/log` | 实时日志订阅 | `<logger> [option] [player]`, `<logger> clear`, `clear [player]` | Toggles subscriptions, with operator access to other online players' subscriptions. <br> 切换实时订阅，管理员可管理其他在线玩家的订阅。 |
| `/log tps` | Tab 刻速与耗时 | Toggle / 开关 | Shows the colored TPS and MSPT footer. <br> 在 Tab 页脚显示彩色 TPS 与 MSPT。 |
| `/log serverLoad` | Tab 服务端负载 | Toggle / 开关 | Shows the server Java process CPU percentage and used/max heap in GiB alongside other Tab loggers. <br> 在 Tab 页脚显示服务端 Java 进程的 CPU 百分比和已用／最大堆内存（GiB），可与其他日志同时订阅。 |
| `/log mobcaps` and `/log carpetLegacyMobcaps` | 本地化与原版刷怪上限 | `dynamic`, `overworld`, `nether`, `end` | Shows one style at a time and keeps the selected dimension when switching. <br> 两种样式只会同时订阅一种，切换时保留维度选项。 |
| `/log counter` | Tab 漏斗计数 | One color or a comma-separated list / 单色或逗号分隔色名 | Shows selected totals and hourly rates. The default color is `white`. <br> 显示指定颜色的计数和每小时速率，默认白色。 |
| `/log packets` | Tab 数据包计数 | Toggle / 开关 | Shows server packet receive and send counts. <br> 显示服务端收发包计数。 |
| `/log pathfinding` | 寻路日志 | `[milliseconds]`, `clear` | Shows particles for searches that meet the subscriber's duration threshold. The default is 20 ms. <br> 用粒子显示达到订阅者耗时阈值的寻路，默认 20 毫秒。 |
| `/log tnt`, `fallingBlocks`, `projectiles` | TNT、下落方块与投射物日志 | `brief`, `full` | Prints the selected event details in chat. <br> 在聊天栏输出所选事件的简要或完整记录。 |
| `/log explosions` | 爆炸日志 | `brief`, `full` | Reports explosions in chat. Full mode shows the blast power, fire setting, block interaction and knockback from the vanilla explosion path. Explosions handled by mods such as AE2 Tiny TNT show the information their NeoForge event provides. The TNT label requires a fuse, a registry path containing `tnt`, and a detonation event. <br> 在聊天栏记录爆炸。完整模式显示原版爆炸流程的强度、起火设置、方块处理和击退。AE2 迷你 TNT 等由模组处理的爆炸显示其 NeoForge 事件提供的信息。TNT 分类要求实体注册名含 `tnt`、存在引信和实际触发爆炸事件。 |
| `/draw` | 方块几何绘制 | `sphere`, `ball`, `diamond`, `pyramid`, `cone`, `cylinder`, `cuboid` | Operators can create block shapes, optionally using `replace <filter>`. Example `/draw ball ~ ~ ~ 3 minecraft:glass`. <br> 管理员可绘制方块图形，也可用 `replace <过滤器>` 限定替换目标。例如 `/draw ball ~ ~ ~ 3 minecraft:glass`。 |
| `/lifetime` | 实体寿命追踪 | `tracking start`, `tracking stop`, `tracking restart`, `realtime` | Starts a manual session or shows a summary for the current dimension. <br> 手动启停会话，或查看当前维度的统计。 |
| `/lifetime <entity_type>` | 指定实体追踪详情 | `life_time`, `spawning`, `removal`, optional `realtime` / 可选 | Reports lifetime in ticks and per-hour entry rates. <br> 按游戏刻显示寿命，按小时显示实体加入速率。 |
| `/lifetime filter` | 寿命追踪筛选 | `global` or entity ID, `set <selector>`, `clear` | Selects newly observed entities using an `@e` selector. <br> 通过 `@e` 选择器筛选新加入观测的实体。 |
| `/lifetime recorder` | 寿命追踪记录器 | `status`, `enable`, `disable` | Writes events to CSV under the world folder. <br> 在存档目录下保存事件 CSV。 |
| `/log lifetime` | 寿命追踪 Tab | — | Shows this dimension's counts and most frequent item removal reasons in Tab. <br> 在 Tab 中显示当前维度统计与常见掉落物移除原因。 |
| `/lifetime sable` | Sable 物理结构统计 | — | Shows existing and loaded structures in this dimension and additions and removals during the tracking session. Chunk reloads do not count as a new structure. <br> 显示本维度的现存和已加载结构，以及本次追踪中实际加入与移除的数量。区块重载不计为新建。 |
| `/lifetime minecraft:item <item_id>` | 按物品 ID 查询掉落物 | Same report options / 同上 | Counts item entities by the item ID they carried on entry and identifies recognized vanilla, Create, and Enchantment Industry producers. For example, use `/lifetime minecraft:item minecraft:iron_ingot removal`. <br> 按实体加入时携带的物品 ID 统计，并区分已识别的原版、机械动力和附魔工业来源。例如 `/lifetime minecraft:item minecraft:iron_ingot removal`。 |
| `/script` | Scarpet 脚本 | `load`, `unload`, `run`, `invoke` and more / 等 | Runs Scarpet apps and expressions. With KubeJS and Rhino, `kubejs_call` can invoke server-side JavaScript functions. <br> 加载 Scarpet 应用或运行表达式。安装 KubeJS 及 Rhino 时可用 `kubejs_call` 调用服务端 JavaScript 函数。 |

### Server diagnostics / 服务端诊断

Both profile reports default to 100 ticks and accept 20–24,000 ticks. `/profile` opens the health report. The `commandProfile`, `commandPerimeterInfo` and `commandTrackAI` rules control access. Perimeter scans run in slices across server ticks. They report skipped columns from unloaded chunks and provide sample coordinates if a mob is selected.

两种性能分析默认采样 100 刻，可指定 20–24,000 刻。`/profile` 默认执行耗时分析。`commandProfile`、`commandPerimeterInfo` 和 `commandTrackAI` 分别控制指令权限。刷怪扫描分刻执行，报告未加载区块中跳过的列。指定生物类型时会提供符合条件的示例坐标。

`/log serverLoad` shows CPU in green, yellow, gold, red, dark red and magenta with thresholds of 30%, 50%, 70%, 80% and 90%. Heap usage uses thresholds of 50%, 60%, 80% and 95% relative to the maximum heap. A single-player game reports its shared game Java process.

`/log serverLoad` 的 CPU 数值由绿色在 30%、50%、70%、80% 和 90% 依次变为黄色、金橙色、红色、深红色和品红色。堆内存按已用比例以 50%、60%、80% 和 95% 分级。单人游戏显示游戏 Java 进程的总占用。

With breeding tracking enabled, use an emerald to mark the villager's claimed bed, a bed item to inspect nearby bed availability, or rotten flesh to consume stored food. These interactions follow `commandTrackAI`. `/track villager clear` restores ordinary labels.

开启繁殖追踪后，手持绿宝石可标出村民认领的床，手持床可检查附近床位，手持腐肉可消耗村民的存粮。这些交互也受 `commandTrackAI` 控制。`/track villager clear` 恢复普通名牌。

### Natural spawning / 自然刷怪

Use `/spawn tracking start` to record actual and simulated natural spawns. `/spawn tracking` shows the report, and `/spawn tracking monster` lists recent hostile spawn positions. `/spawn tracking stop` prints the final report. Spawn rates, cap overrides and mocking apply during the current server session.

使用 `/spawn tracking start` 记录实际与模拟的自然刷怪。用 `/spawn tracking` 查看报告，或用 `/spawn tracking monster` 查询最近的敌对生物生成坐标。`/spawn tracking stop` 会输出最终报告。刷怪轮数、上限和模拟开关在本次开服期间生效。

`/spawn test 1200 red` starts a 1,200-tick sprint and resets the red hopper counter. Leave out the color to reset every counter. Use the tracking commands to inspect the results after the sprint.

`/spawn test 1200 red` 加速运行 1,200 刻，并重置红色漏斗计数器。省略颜色会重置所有计数器。冲刺结束后可继续使用追踪指令查看结果。

`/log pathfinding 5` shows searches taking at least 5 ms when the subscriber is near the mob or destination. The line uses yellow, orange and red based on how much time the search took. Green or angry-villager particles mark whether the destination was reachable.

订阅 `/log pathfinding 5` 后，玩家在生物或目标附近时可看到耗时至少 5 毫秒的寻路。目标连线按耗时显示黄色、橙色或红色，目标处用绿色或生气粒子标出能否到达。

### Lifetime tracking / 实体寿命追踪

Run `/lifetime tracking start`, then query `/lifetime minecraft:item removal` after the farm has run. `/lifetime tracking stop` stops collection and keeps the report until the next session. Operators control the session. `commandLifeTime` controls report access.

用 `/lifetime tracking start` 开始记录。机器运行一段时间后，执行 `/lifetime minecraft:item removal` 查看掉落物的结束原因。执行 `/lifetime tracking stop` 可停止采集并保留报告，直至开启新会话。管理员负责启停，`commandLifeTime` 控制报告的查询权限。

Lifetime observes newly added mobs, dropped items, XP orbs, boats and minecarts. Partial transfers keep the observation open. Create fan processing records the end of the input and the start of the output, including recipes that reuse the item entity. Unloading ends the observation separately from a completed lifetime.

Lifetime 观测会话中新加入的生物、掉落物、经验球、船和矿车。部分转移时原实体继续计时。Create 鼓风机加工会结束原料计时并开始记录产物，原地转化掉落物时也照常记录。区块卸载单列为结束观测，不计入完整寿命。

Mob reports distinguish natural spawns, raid waves, zombie reinforcements, broken infested blocks, summoning, and spawners. Summoning covers built golems, built Withers, and the Cataclysm Boss Respawner. Create reports distinguish contraption drops and Sable physics structure output. A moving funnel that collects an entire dropped stack records a contraption intake.

生物报告区分自然生成、袭击、僵尸增援、破坏虫蚀方块、召唤和刷怪笼。搭建的傀儡和凋灵以及灾变的 Boss 重生笼计入召唤。Create 报告区分动态结构掉落和 Sable 物理结构输出。移动漏斗收走整堆掉落物时，计为动态结构吸取。

Crushing wheels end a dropped item's lifetime at intake. If processing clears the item because no crushing or milling recipe is available, the report replaces the intake reason with destruction without a recipe.

粉碎轮收取掉落物时结束其实体寿命。如果加工时找不到粉碎或研磨配方并清空物品，报告将该条结束原因改为无配方销毁。

Lifetime distinguishes explosion, lava, fire, cactus, void, command cleanup and Create chute intake. Each drop source and removal reason has its own color. Explosions use red and cactus destruction uses green.

Lifetime 区分爆炸、岩浆、火焰、仙人掌、虚空、指令清除和 Create 溜槽收取。掉落物的来源与移除原因使用不同颜色，例如爆炸为红色，仙人掌为绿色。

Use `/lifetime filter global set @e[type=minecraft:item]` to track newly appearing items. Set a type-specific filter with `/lifetime filter <entity_type> set <selector>`. Use `/lifetime recorder enable` during a running session to record events in `<world>/neoforge_carpet/lifetime/`. Stopping the session finishes the CSV. Enable `lifeTimeTrackerConsidersMobcap` to observe mobs that contribute to the vanilla mob cap.

可用 `/lifetime filter global set @e[type=minecraft:item]` 筛选新出现的掉落物，也可用 `/lifetime filter <实体类型> set <选择器>` 为指定类型增加条件。会话运行时使用 `/lifetime recorder enable`，事件会写入存档下的 `neoforge_carpet/lifetime/`。停止会话会完成 CSV 写入。启用 `lifeTimeTrackerConsidersMobcap` 后，生物观测只统计计入原版刷怪上限的实体。

### Fake players / 假人

Operators can target bots. Players with the rule's command permission can also target themselves for supported actions. On a dedicated server, `shadow` hands an online player's character to a bot until that player signs back in. Bots can interact with blocks, items and entities while suppressing interactive screens.

管理员可控制假人。具有指令权限的玩家也可让自己执行支持的动作。在专用服务器上，`shadow` 可用假人接替在线角色，玩家重新登录时接回控制。假人可与方块、物品和实体交互，交互界面会被拦截。

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `/player <name> spawn` | 生成假人 | `[at <pos> [facing <rotation> [in <dimension>]]]` | Spawns a bot using the allowed profile and location. Operators can set game mode. <br> 按允许的账号和位置生成假人，管理员也可设置游戏模式。 |
| `/player <name> attack`, `use`, `jump` | 攻击、使用与跳跃 | `once`, `continuous`, `interval <ticks>`, `stop` | Performs an action once, continuously or at a positive tick interval. The Actions page accepts 1–32767 ticks. <br> 执行一次、持续执行或按正整数游戏刻重复执行。动作页的间隔输入为 1–32767。 |
| `/player <name> move` | 移动 | `forward`, `backward`, `left`, `right`, empty / 省略 | Sets movement or stops movement when the direction is omitted. <br> 设置移动方向，省略方向时停止移动。 |
| `/player <name> look` and `turn` | 朝向与转身 | Cardinal/vertical presets, rotation, position / 预设方向、角度或目标坐标 | Sets an absolute look direction or relative turn. <br> 设置绝对视线方向或相对转身角度。 |
| `/player <name> sneak`, `unsneak`, `sprint`, `unsprint` | 潜行与疾跑 | On or off commands / 启停指令 | Starts or ends sneaking and sprinting. <br> 开始或结束潜行、疾跑。 |
| `/player <name> mount` and `dismount` | 乘骑与下车 | `mount [anything]`, `dismount` | Mounts an eligible target or dismounts. <br> 乘骑符合条件的目标或下车。 |
| `/player <name> hotbar`, `drop`, `dropStack`, `swapHands` | 快捷栏、丢弃与换手 | Hotbar 1–9, drop targets `all` / `mainhand` / `offhand` / 0–40 | Changes selected slots, drops items or swaps hands. <br> 选择快捷栏、丢弃物品或交换主副手。 |
| `/player <name> inventory` | 假人背包 | Command or right-click / 指令或右键 | Opens the inventory. Whitelisted profiles are excluded from inventory access. <br> 打开假人背包。白名单档案的物品栏受保护。 |
| `/player <name> refill` | 自动补货 | `[true / false]` | Refills a used-up hand stack from a matching item and component stack in the bot's inventory. <br> 手中一组用完后，从假人背包补入相同物品与组件的一组。 |
| `/player <name> stop`, `kill`, `shadow` | 停止、下线与接管 | — | Stops actions, disconnects a bot, or hands a live player's state to a replacement bot. <br> 停止动作、让假人下线，或用假人接替在线玩家。 |
| Scarpet and KubeJS 7+ | 假人脚本接口 | `/script`, `CarpetBots`, ticks / 游戏刻 | Scarpet can drive `/player`. KubeJS can spawn, move, time actions and disconnect bots from server scripts. <br> Scarpet 可调用 `/player`。KubeJS 可在服务端脚本中召唤、移动、安排动作和下线。 |

See the [bot scripting examples](docs/bot-scripting.md) for Scarpet and KubeJS scheduling and API calls.

Scarpet 和 KubeJS 的时序示例及接口见[假人脚本文档](docs/bot-scripting.md)。

Scarpet apps can handle a dimension change with `__on_player_changes_dimension(player, from_pos, from_dimension, to_pos, to_dimension)`. The first End exit reports `null` as the destination position while the credits screen is active.

Scarpet 应用可通过 `__on_player_changes_dimension(player, from_pos, from_dimension, to_pos, to_dimension)` 监听换维度。首次离开末地触发字幕时，事件的目的地坐标为 `null`。

Register a JavaScript callback with `ScarpetEvents.call` in `kubejs/server_scripts/` and invoke it with `/script run kubejs_call(...)` or from a `.sc` app. Native Scarpet works on servers without KubeJS. The single-player owner and server operators receive a login notice when JavaScript support is active. [JavaScript scripting guide](docs/scarpet-kubejs.md)

在 `kubejs/server_scripts/` 用 `ScarpetEvents.call` 注册 JavaScript 函数，再通过 `/script run kubejs_call(...)` 或 `.sc` 调用。服务端未安装 KubeJS 时仍可编写和运行原生 Scarpet。启用联动后，单人存档主人和服务器 OP 登录时收到明文提示。 [JavaScript 编写指南](docs/scarpet-kubejs.md)

### SiliconeDolls-style commands and rules / SiliconeDolls 假人指令与规则

Use `/carpet list bot` to find the new rules. Change them for the current session with `/carpet <rule> <value>` or save a startup value with `/carpet setDefault <rule> <value>`. The `continue` action and `dropstack` command also work. [SiliconeDolls 1.21.1](https://github.com/Anvil-Dev/SiliconeDolls/tree/releases/1.21)

使用 `/carpet list bot` 查看新增规则。用 `/carpet <规则> <数值>` 修改本次运行的值，用 `/carpet setDefault <规则> <数值>` 保存为启动默认值。动作参数 `continue` 和指令 `dropstack` 也可使用。

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `fakePlayerNamePrefix` and `fakePlayerNameSuffix` | 假人名前后缀 | `#none` (default / 默认), e.g. / 如 `bot_`, `_fake` | Adds missing affixes when using `/player <name> spawn`. Use the resulting name to control the bot. The KubeJS API accepts the exact name supplied by the script. <br> 通过指令生成假人时补齐前后缀，用生成后的完整名称控制假人。KubeJS 接口按脚本明确传入的名称生成。 |
| `openFakePlayerInventory` | 打开假人背包 | `true` / `false` (`true`) | Allows right-click and `/player <name> inventory`. Whitelisted accounts remain protected. <br> 允许右键或用指令打开假人背包，白名单账号继续受保护。 |
| `openFakePlayerEnderChest` | 打开假人末影箱 | `false`, `true`, `ender_chest` (`false`) | Sneak and right-click to open the bot's ender chest. The `ender_chest` mode requires an ender chest in either hand. <br> 潜行右键打开假人末影箱。`ender_chest` 模式要求主手或副手持有末影箱。 |
| `fakePlayerAutoReplenishment` | 假人自动补货 | `true` / `false` (`false`) | Enables default replenishment from matching stacks. Individual `/player <name> refill` settings take precedence. <br> 默认从背包补入相同物品，单个假人的补货设置优先。 |
| `fakePlayerAutoReplenishmentFromShulkerBox` | 从潜影盒自动补货 | `true` / `false` (`false`) | Allows replenishment from shulker boxes carried by the bot when no matching loose stack is available. <br> 启用补货的假人可在背包中没有匹配散装物品时，从携带的潜影盒补货。 |
| `fakePlayerAutoFish` | 假人自动钓鱼 | `true` / `false` (`false`) | After the fake player casts a rod, a bite triggers reeling in and recasting. <br> 假人抛竿后，鱼咬钩会触发自动收竿和重新抛竿。 |
| `fakePlayerAutoReplaceTool` | 假人自动更换工具 | `true` / `false` (`false`) | Before scripted attack or use, swaps a hand item with 10 or fewer durability points for a healthier spare of the same item. <br> 攻击或使用前，将耐久不超过 10 的手持物品换成耐久充足的同种备用品。 |
| `fakePlayerSpawnNoKnockback` | 生成时清除速度 | `true` / `false` (`false`) | Resets velocity, fire and fall distance when the bot joins. <br> 假人进入世界后清除速度、着火和下落状态。 |
| `fakePlayerResident` | 假人驻留 | `true` / `false` (`false`) | Restores eligible bots that were online at a normal server shutdown. Whitelisted profiles and shadows are excluded. <br> 正常关服后重新加载符合条件的在线假人。白名单档案与接管玩家保持受保护。 |
| `fakePlayerReloadAction` | 恢复驻留假人动作 | `true` / `false` (`false`) | Restores saved actions and movement when resident bots rejoin. <br> 恢复驻留假人的移动与进行中的动作。 |
| `commandBot` | 假人管理权限 | Permission / 权限 (`ops`) | Enables `/bot list`, `add`, `load`, `remove` and `/bot group` management. <br> 开放 `/bot list`、`add`、`load`、`remove` 和 `/bot group` 分组管理。 |

Use `/bot add <player> <description>` to save a running bot's position and actions. `/bot group create <group>` and `/bot group add <bot> <group>` create and populate a group. `/bot group load <group>` and `/bot group unload <group>` start or stop its bots together. The world stores presets and groups separately from each player's inventory data.

用 `/bot add <假人> <备注>` 保存在线假人的位置与动作。用 `/bot group create <分组>` 建组，再用 `/bot group add <假人> <分组>` 添加成员。`/bot group load <分组>` 和 `/bot group unload <分组>` 可整组上线或下线。预设和分组按存档保存，物品继续由各自的玩家数据保存。

## Rules / 规则

The values below come from this build's rule registry. The default is shown in parentheses. Permission rules accept `true`, `false`, `ops` or levels `0`–`4`. `ops` means operator level 2 or higher. Rule values are stored in `neoforge_carpet-server.toml` in the server config or the world's `serverconfig/`. The config's `locked` flag blocks rule changes.

以下数值来自本版规则注册表，括号内为默认值。权限规则接受 `true`、`false`、`ops` 或 `0`–`4`，其中 `ops` 对应管理员权限等级 2 及以上。规则保存在服务端配置或世界 `serverconfig/` 下的 `neoforge_carpet-server.toml`。配置中的 `locked` 会锁定规则修改。

### Administration, scripting and diagnostics / 管理、脚本与诊断

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `carpetCommandPermissionLevel` | 规则修改权限 | Permission / 权限 (`ops`) | Controls who may change Carpet rules. <br> 控制谁可以修改 Carpet 规则。 |
| `commandPlayer` | 假人指令权限 | Permission / 权限 (`ops`) | Controls access to the player command and opening fake player inventories. <br> 控制使用假人指令和打开假人背包的权限。 |
| `commandDraw` | 绘制权限 | Permission / 权限 (`ops`) | Controls operator access to `/draw`. <br> 控制管理员使用绘制指令的权限。 |
| `commandDistance` | 距离指令权限 | Permission / 权限 (`true`) | Controls access to the distance command. <br> 控制使用距离指令的权限。 |
| `commandScript` | 脚本指令权限 | Permission / 权限 (`true`) | Controls access to the Scarpet command. <br> 控制使用 Scarpet 指令的权限。 |
| `commandScriptACE` | 执行 Scarpet 代码的权限 | Permission / 权限 (`ops`) | Controls arbitrary Scarpet evaluation and app loading. <br> 控制执行任意 Scarpet 代码和加载应用的权限。 |
| `commandSpawn` | 刷怪查询权限 | Permission / 权限 (`ops`) | Controls access to the read-only spawn queries. <br> 控制使用只读刷怪查询指令的权限。 |
| `commandLifeTime` | 寿命报告权限 | Permission / 权限 (`ops`) | Controls access to `/lifetime` reports and the Lifetime HUD. Operators control the session. <br> 控制寿命报告和 HUD 的查看权限，管理员负责启停追踪。 |
| `lifeTimeTrackerConsidersMobcap` | 寿命追踪按刷怪上限筛选 | `true` / `false` (`false`) | Tracks mobs that count toward the vanilla mob cap when enabled. <br> 开启后只观测计入原版刷怪上限的生物。 |
| `commandLog` | 日志订阅权限 | Permission / 权限 (`true`) | Controls access to log subscriptions. <br> 控制订阅实时日志的权限。 |
| `commandInfo` | 方块查询权限 | Permission / 权限 (`true`) | Controls access to the block information command. <br> 控制使用方块信息指令的权限。 |
| `commandTick` | 原版 tick 指令权限 | `true` / `ops` / `1` / `2` / `3` / `4` (`2`) | Sets the minimum permission level for vanilla `/tick`. `true` allows all players and `ops` requires level 2. <br> 设置原版 `/tick` 的最低权限。`true` 允许所有玩家使用，`ops` 需要 2 级权限。 |
| `perfPermissionLevel` | 原版性能记录权限 | Integer / 整数 0–4 (`4`) | Sets the minimum permission level for the vanilla perf command. <br> 设置使用原版性能记录指令的最低权限等级。 |
| `scriptsAutoload` | 自动加载脚本 | `true` / `false` (`true`) | Loads persistent Scarpet apps from the world scripts folder. <br> 从世界的 scripts 文件夹自动加载常驻 Scarpet 应用。 |
| `scriptsDebugging` | 脚本调试输出 | `true` / `false` (`false`) | Prints Scarpet debugging messages in the server log. <br> 把 Scarpet 调试信息输出到服务端日志。 |
| `scriptsOptimization` | 脚本表达式优化 | `true` / `false` (`true`) | Enables Scarpet expression optimizations. <br> 启用 Scarpet 表达式优化。 |
| `scriptsAppStore` | Scarpet 应用仓库 | Repository path or `none` / 仓库路径或 `none` (`gnembon/scarpet/contents/programs`) | Sets the repository used for Scarpet app downloads. <br> 设置 Scarpet 下载应用所用的仓库。 |
| `language` | 服务端默认语言 | `auto` / `en_us` / `zh_cn` / `zh_tw` (`auto`) | Sets the default localized text language for players without an explicit language choice. <br> 设置尚未手动选定语言的玩家所用的默认文案语言。 |
| `defaultLoggers` | 默认日志订阅 | Logger list or `none` / 日志器列表或 `none` (`none`) | Subscribes first-time players to the selected logger list. <br> 为首次加入的玩家订阅指定日志器。 |
| `customMOTD` | 自定义服务器简介 | Text / 文本 (`_`) | Sets the message shown in the multiplayer server list. <br> 设置多人服务器列表显示的简介。 |
| `pingPlayerListLimit` | 服务器列表玩家样本上限 | Integer / 整数 0–1000 (`12`) | Sets how many player names the server status can show. <br> 设置服务器状态可显示的玩家名数量。 |
| `allowListingFakePlayers` | 在服务器列表显示假人 | `true` / `false` (`false`) | Includes fake player names in the multiplayer server list's player sample. <br> 在多人服务器列表的玩家预览中显示假人。 |
| `allowSpawningOfflinePlayers` | 允许离线档案假人 | `true` / `false` (`true`) | Allows an offline profile when a matching online account cannot be found. <br> 找不到匹配的正版账号时允许用离线档案生成假人。 |
| `allowSpawningWhitelistedPlayers` | 允许召唤白名单玩家 | `true` / `false` (`false`) | Allows operators to spawn whitelisted profiles as fake players. Their inventories remain protected. <br> 允许管理员用白名单档案生成假人，继续保护其物品栏。 |
| `fakePlayerClearInventory` | 生成假人时清空背包 | `false` / `firstSpawn` / `true` (`firstSpawn`) | Keeps items, clears them on the first spawn without existing player data, or clears them on every spawn. Whitelisted profiles retain their items. <br> 可保留物品、仅在该世界没有玩家数据时首次清空，或每次生成都清空。白名单档案始终保留物品。 |
| `viewDistance` | 服务器视距 | Integer / 整数 0–32 (`0`) | Overrides the server view distance in chunks. Zero uses the server default. <br> 按区块设置服务器视距，0 沿用服务器默认值。 |
| `simulationDistance` | 服务器模拟距离 | Integer / 整数 0–32 (`0`) | Overrides simulation distance in chunks. Zero uses the server default. <br> 按区块设置服务器模拟距离，0 沿用服务器默认值。 |
| `forceloadLimit` | 强制加载区域上限 | Integer / 整数 1–65536 (`256`) | Sets the maximum chunk count used by a forceload area command. <br> 设置单次强制加载区域指令可覆盖的区块上限。 |
| `maxEntityCollisions` | 实体碰撞上限 | Integer / 整数 0–1024 (`0`) | Caps processed collisions. Zero leaves the limit open. <br> 限制处理的实体碰撞数，0 表示不限。 |

### Survival, redstone and world behavior / 生存、红石与世界行为

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `hopperCounters` | 漏斗计数 | `true` / `false` (`false`) | Counts and consumes items sent from hoppers into vanilla wool. <br> 消耗并计数漏斗送入原版羊毛的物品。 |
| `tripwireDupeReintroduced` | 恢复刷线机 | `true` / `false` (`true`) | Restores shears disarming and supports two-hook, two-string water-driven farms. <br> 恢复剪刀剪线特性，支持双钩双线式水流刷线机。 |
| `stackableShulkerBoxes` | 空潜影盒容器堆叠 | `false`, `true` for 64, or an integer 2–64 / 整数 (`false`) | Raises the physical slot limit of empty vanilla shulker boxes. <br> 提高普通物品槽中原版空潜影盒的堆叠上限。 |
| `compressedEggs` | 鸡蛋 64 堆叠 | `true` / `false` (`false`) | Raises the egg limit in ordinary inventory slots to 64. <br> 鸡蛋在普通物品槽内可堆叠至 64。 |
| `compressedPearl` | 末影珍珠 64 堆叠 | `true` / `false` (`false`) | Raises the ender pearl limit in ordinary inventory slots to 64. <br> 末影珍珠在普通物品槽内可堆叠至 64。 |
| `compressedBucket` | 空桶 64 堆叠 | `true` / `false` (`false`) | Raises the empty bucket limit in ordinary inventory slots to 64. <br> 空桶在普通物品槽内可堆叠至 64。 |
| `limitedPVPDamage` | PvP 最终伤害上限 | `false`, `300`, `200`, `150`, `100`, `80`, `60`, `40` (`false`) | Caps health damage dealt by one player to another after reductions and absorption. Values are health points. <br> 在减伤与吸收生命值结算后限制玩家之间的单次伤害，单位为生命值。 |
| `PVPcontrol` | PvP 管制 | `false`, `ops`, `true` (`false`) | Warns after three attacks against real survival players within five seconds. Another attack within five seconds of the warning disconnects the attacker. `ops` exempts operators. <br> 对生存模式真人玩家五秒内攻击三次后发出警告。警告后五秒内再攻击会被踢出。`ops` 豁免管理员。 |
| `disablePVP` | 禁止 PvP | `true` / `false` (`false`) | Disables vanilla PvP immediately. Dedicated servers save `pvp=false` and restore the previous setting when the rule is turned off. <br> 立即关闭原版 PvP。专用服写入 `pvp=false`，关闭规则时恢复原来的设置。 |
| `movableBlockEntities` | 活塞移动方块实体 | `true` / `false` (`false`) | Moves eligible vanilla and supported modded block entities with their saved data in regular world chunks. Includes Create item vaults and chest or barrel variants built on their vanilla classes. <br> 在普通区块内移动符合条件的原版及已适配的模组方块实体并保留存档数据，包括 Create 物品保险库和复用原版实现的箱桶变种。 |
| `movableShulkerBox` | 活塞移动潜影盒 | `true` / `false` (`false`) | Independently allows pistons to push and sticky pistons to pull shulker boxes with their contents. <br> 独立启用潜影盒移动，活塞推动和黏性活塞拉回时会一起保留内容物。 |
| `fastRedstoneDust` | 快速红石粉 | `true` / `false` (`false`) | Uses Carpet’s breadth-first dust updates outside Sable structures. The update order can affect circuits that depend on exact vanilla timing. <br> 在 Sable 物理结构外使用 Carpet 的广度优先红石粉更新。依赖原版更新顺序的电路可能表现不同。 |
| `lagFreeSpawning` | 自然刷怪优化 | `true` / `false` (`false`) | Skips redundant block collision scans in clear spawn spaces. Complex shapes use the native check, and NeoForge spawn events and entity collisions still apply. <br> 跳过已确认无碰撞的刷怪空间扫描。复杂方块形状走原版检查，仍会执行 NeoForge 刷怪事件和实体碰撞判断。 |
| `movableAmethyst` | 活塞推动水晶母岩 | `true` / `false` (`false`) | Lets pistons move eligible blocks in `#neoforge_carpet:budding_blocks`, which includes vanilla budding amethyst and the common `#c:budding_blocks` tag. <br> 允许活塞推动 `#neoforge_carpet:budding_blocks` 中符合条件的方块，该标签包含原版紫水晶母岩及共享标签 `#c:budding_blocks` 的成员。 |
| `carpets` | 彩色地毯快捷功能 | `true` / `false` (`false`) | Allows non-operators to use colored carpet shortcuts. <br> 允许非管理员使用彩色地毯快捷功能。 |
| `persistentParrots` | 鹦鹉停留肩上 | `true` / `false` (`false`) | Keeps shoulder parrots in place until the player takes damage. <br> 让肩上的鹦鹉留到玩家受伤时才飞走。 |
| `silverFishDropGravel` | 破壳蠹虫掉落沙砾 | `true` / `false` (`false`) | Makes silverfish drop gravel when they emerge from infested blocks. <br> 蠹虫从被虫蚀方块钻出时掉落沙砾。 |
| `missingTools` | 镐加速破坏玻璃 | `true` / `false` (`false`) | Lets pickaxes break glass faster. <br> 用镐更快地破坏玻璃。 |
| `moreBlueSkulls` | 提高凋灵蓝头概率 | `true` / `false` (`false`) | Raises the wither's blue skull chance for testing. <br> 提高凋灵发射蓝色头颅的概率，便于测试。 |
| `flippinCactus` | 仙人掌翻转方块 | `true` / `false` (`false`) | Uses a cactus to rotate blocks or reverse placement orientation. <br> 用仙人掌旋转方块或反转放置朝向。 |
| `chainStone` | 锁链粘连 | `TRUE` / `FALSE` / `STICK_TO_ALL` (`FALSE`) | Lets pistons move blocks linked by chains. STICK_TO_ALL extends the attachment to blocks on the chain's ends. <br> 让活塞移动锁链连在一起的方块，STICK_TO_ALL 扩展至锁链两端的其他方块。 |
| `creativePlayersLoadChunks` | 创造玩家加载区块 | `true` / `false` (`true`) | Controls whether creative players load chunks. <br> 控制创造模式玩家是否加载区块。 |
| `interactionUpdates` | 交互放置邻居更新 | `true` / `false` (`true`) | Controls neighbor updates from ordinary block placement. Placement on Sable structures keeps its updates. <br> 控制普通世界放置方块时是否更新邻居。Sable 结构上的放置照常更新。 |
| `updateSuppressionBlock` | 屏障方块更新抑制 | Integer −1–10000 / 整数，default / 默认 `-1` | Limits the remaining neighbor updates when an activator rail above a barrier turns off in the ordinary world. <br> 普通世界的屏障上方激活铁轨断电时，限制剩余的邻居更新次数。 |
| `tickSyncedWorldBorders` | 按游戏刻移动世界边界 | `true` / `false` (`false`) | Makes world border movement advance with game time. <br> 让世界边界按游戏时间移动。 |
| `thickFungusGrowth` | 粗壮下界菌 | `FALSE` / `RANDOM` / `ALL` (`FALSE`) | Bone meal can grow fungi on a 3×3 base. RANDOM uses a 6% chance. <br> 用骨粉可将菌类催生成 3×3 底座，RANDOM 的概率为 6%。 |
| `rotatorBlock` | 发射器仙人掌旋转 | `true` / `false` (`false`) | Uses a dispenser containing a cactus to rotate blocks in front of it. <br> 让装有仙人掌的发射器旋转前方方块。 |
| `antiCheatDisabled` | 放宽原版移动与挖掘校验 | `true` / `false` (`false`) | Relaxes server movement checks and extends mining reach. <br> 放宽服务端移动校验并扩大挖掘距离。 |
| `fillUpdates` | 批量放置方块更新 | `true` / `false` (`true`) | Controls neighbor updates for fill, clone, setblock and structure placement. <br> 控制 fill、clone、setblock 和结构放置引起的邻居更新。 |
| `quasiConnectivity` | 准连接检查范围 | Integer / 整数 0–1024 (`1`) | Sets the quasi-connectivity check range. Zero disables it. <br> 设置准连接检查范围，0 表示关闭。 |
| `ctrlQCraftingFix` | Ctrl+Q 扔出整组合成结果 | `true` / `false` (`false`) | Makes Ctrl+Q drop the full stack from the crafting result slot. <br> 在合成结果槽按 Ctrl+Q 时丢弃整组产物。 |
| `xpNoCooldown` | 移除经验拾取间隔 | `true` / `false` (`false`) | Lets players absorb experience orbs without the pickup cooldown. <br> 拾取经验球无需等待冷却间隔。 |
| `huskSpawningInTemples` | 沙漠神殿生成尸壳 | `true` / `false` (`false`) | Uses husks for hostile spawning in desert temples. <br> 让沙漠神殿的敌对生物生成使用尸壳。 |
| `shulkerSpawningInEndCities` | 末地城重新生成潜影贝 | `true` / `false` (`false`) | Allows shulkers to respawn in End cities. <br> 允许末地城的潜影贝重新生成。 |
| `piglinsSpawningInBastions` | 堡垒遗迹重新生成猪灵 | `true` / `false` (`false`) | Allows piglins, brutes and some hoglins to respawn in bastion remnants. <br> 允许堡垒遗迹重新生成猪灵、猪灵蛮兵和少量疣猪兽。 |
| `renewableSponges` | 可再生海绵 | `true` / `false` (`false`) | Turns guardians struck by lightning into elder guardians. <br> 让被闪电击中的守卫者变为远古守卫者。 |
| `desertShrubs` | 干旱树苗变枯灌木 | `true` / `false` (`false`) | Turns saplings into dead bushes in hot, dry conditions. <br> 让炎热干燥处的树苗变为枯灌木。 |
| `moreLightning` | 雷暴闪电增频 | `true` / `false` (`false`) | During thunderstorms, each ticking chunk within two chunks of a real, non-spectating player rolls for natural lightning at ten times the usual rate. Vanilla targeting still applies. <br> 雷暴期间，每名非旁观真人玩家周围 5×5 区块范围内，参与刻更新的区块以十倍频率尝试生成自然闪电。落点由原版机制决定。 |
| `summonNaturalLightning` | 召唤自然效果的闪电 | `true` / `false` (`false`) | Gives command-summoned lightning the side effects of natural lightning. <br> 让指令召唤的闪电具有自然闪电的附带效果。 |
| `liquidDamageDisabled` | 阻止液体冲毁方块 | `true` / `false` (`false`) | Prevents flowing liquids from breaking blocks. <br> 阻止流动液体冲毁方块。 |
| `pushLimit` | 活塞推动数量上限 | Integer / 整数 1–1000 (`12`) | Sets the number of blocks a piston can push. <br> 设置活塞一次可推动的方块数。 |
| `railPowerLimit` | 动力铁轨供电范围 | Integer / 整数 1–256 (`9`) | Sets how far powered rail activation propagates. <br> 设置动力铁轨的激活信号传播范围。 |
| `renewableCoral` | 可再生珊瑚 | `FALSE` / `TRUE` / `EXPANDED` (`FALSE`) | Allows coral growth with bone meal. EXPANDED includes coral fans. <br> 允许用骨粉催生珊瑚，EXPANDED 包含珊瑚扇。 |
| `renewableBlackstone` | 可再生黑石 | `true` / `false` (`false`) | Lets basalt-style generators produce blackstone without soul soil. <br> 在下方无灵魂土时让玄武岩式生成器产出黑石。 |
| `renewableDeepslate` | 可再生深板岩 | `true` / `false` (`false`) | Allows deepslate generation below Y=0. <br> 允许在 Y=0 以下生成深板岩。 |
| `placementRotationFix` | 方块放置朝向修复 | `true` / `false` (`false`) | Corrects placement rotation during rapid player turns. <br> 修正玩家快速转身时的方块放置朝向。 |
| `lightningKillsDropsFix` | 闪电击杀掉落物保护 | `true` / `false` (`false`) | Keeps lightning from destroying the drops of entities it kills. <br> 保护被闪电击杀实体的掉落物。 |
| `sculkSensorRange` | 幽匿感测体范围 | Integer / 整数 1–32 (`8`) | Sets the sculk sensor vibration range. <br> 设置幽匿感测体的振动接收范围。 |

With the respective rule enabled, creative inventory transfers preserve compressed stacks and an empty Create depot can accept the full stack of 64. AE2 storage uses the item's ordinary limit.

开启对应规则后，创造栏转移会保留压缩堆叠，空置物台可收下整组 64 个。AE2 存储按物品原版上限处理。

### Explosions, structure blocks and clients / 爆炸、结构方块与客户端

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `explosionNoBlockDamage` | 爆炸保护方块 | `true` / `false` (`false`) | Suppresses terrain damage from NeoForge detonation events, including TNT, creepers, ghast fireballs and AE2 Tiny TNT. The AE2LT integration protects terrain and keeps Overload TNT lightning. <br> 阻止 NeoForge 爆炸事件破坏地形，包括 TNT、苦力怕、恶魂火球和 AE2 迷你 TNT。AE2LT 联动保护地形并保留过载 TNT 的闪电。 |
| `optimizedTNT` | TNT 爆炸优化 | `true` / `false` (`false`) | Reuses block and fluid reads within each delayed TNT explosion that uses Minecraft's ray tracing. Preserves NeoForge explosion events. <br> 复用单次延时 TNT 爆炸射线的方块与流体读取，保留 NeoForge 爆炸事件。 |
| `tntRandomRange` | 固定 TNT 爆炸射线强度 | `-1` or a nonnegative decimal / 或非负小数 (`-1`) | With `optimizedTNT` enabled, sets the sample used for each ray. `-1` keeps vanilla randomness, and `0` to `1` span the vanilla range. AE2LT Overload TNT is excluded from both rules. <br> 开启 `optimizedTNT` 后固定每条射线的随机采样值。`-1` 保留原版随机，`0` 至 `1` 对应原版采样区间。两项规则均跳过 AE2LT 过载 TNT。 |
| `tntPrimerMomentumRemoved` | 移除 TNT 初始水平动量 | `true` / `false` (`false`) | Removes random horizontal momentum from newly primed TNT. <br> 移除刚点燃的 TNT 的随机水平动量。 |
| `hardcodeTNTangle` | 固定 TNT 初始角度 | Decimal / 小数 -1.0–360.0 (`-1.0`) | Sets the horizontal priming angle. A value of −1 keeps random angles. <br> 设置 TNT 点燃后的水平运动角度，−1 沿用随机角度。 |
| `tntDoNotUpdate` | 放置 TNT 时跳过立即点燃 | `true` / `false` (`false`) | Prevents TNT from priming immediately when placed beside a power source. <br> 在红石电源旁放置 TNT 时避免立即点燃。 |
| `mergeTNT` | 合并静止 TNT | `true` / `false` (`false`) | Merges matching primed vanilla TNT entities at rest. <br> 合并符合条件的静止原版点燃 TNT。 |
| `xpFromExplosions` | 爆炸破坏方块掉经验 | `true` / `false` (`false`) | Allows eligible blocks broken by explosions to drop experience. <br> 让被爆炸破坏的方块按条件掉落经验。 |
| `structureBlockLimit` | 结构方块大小上限 | Integer / 整数 48–4096 (`48`) | Sets the size limit per axis for structure blocks. <br> 设置结构方块单轴的大小上限。 |
| `structureBlockIgnored` | 结构方块忽略的方块 | Registered block ID / 已注册方块 ID (`minecraft:structure_void`) | Sets the block ID that structure blocks ignore. <br> 设置结构方块忽略的方块 ID。 |
| `structureBlockOutlineDistance` | 结构方块轮廓距离 | Integer / 整数 0–4096 (`96`) | Sets the render distance of structure outlines on modded clients. <br> 设置安装本模组的客户端显示结构方块轮廓的距离。 |
| `cleanLogs` | 减少音效日志噪音 | `true` / `false` (`false`) | Suppresses the maximum sound pool size message on clients. <br> 抑制客户端音效池达到上限的日志。 |
| `smoothClientAnimations` | 平滑客户端动画 | `true` / `false` (`true`) | Keeps client animations smooth at low server tick rates. <br> 服务端降刻时保持客户端动画平滑。 |
| `fogOff` | 下界与末地去雾 | `true` / `false` (`false`) | Removes Nether and End fog on modded clients. <br> 为安装本模组的客户端移除下界和末地雾效。 |
| `creativeFlySpeed` | 创造飞行速度 | Decimal / 小数 0.0–1024.0 (`1.0`) | Sets the creative flight speed multiplier on modded clients. <br> 设置安装本模组的客户端的创造飞行速度倍率。 |
| `creativeFlyDrag` | 创造飞行阻力 | Decimal / 小数 0.0–1.0 (`0.09`) | Sets creative flight air drag on modded clients. <br> 设置安装本模组的客户端的创造飞行空气阻力。 |
| `creativeNoClip` | 创造飞行穿墙 | `true` / `false` (`false`) | Lets creative players fly through blocks with NeoForge Carpet installed on both ends. <br> 双端安装本模组时，创造模式玩家可以在飞行中穿过方块。 |
| `creativeOpenContainerForcibly` | 创造玩家强行打开容器 | `true` / `false` (`false`) | Lets creative players open obstructed chests, trapped chests, ender chests and shulker boxes. Server-side. <br> 仅服务端安装即可让创造玩家打开受遮挡的箱子、陷阱箱、末影箱和潜影盒。 |

TNT logging and ray rules recognize the `#neoforge_carpet:primed_tnt` entity type tag and the primed block state in `#neoforge_carpet:tnt_blocks`. The block tag includes the shared `#c:tnts` and `#c:tnt` tags when present.

TNT 日志和射线规则识别 `#neoforge_carpet:primed_tnt` 实体类型标签，以及已点燃 TNT 的 `#neoforge_carpet:tnt_blocks` 方块标签。存在时会合并共享标签 `#c:tnts` 和 `#c:tnt`。

Scarpet apps can subscribe to `__on_explosion`, `__on_explosion_outcome`, and `__on_lightning`. Explosion outcomes use the native explosion path and reflect terrain protection. The lightning callback reports natural thunderstorm strikes.

Scarpet 应用可订阅 `__on_explosion`、`__on_explosion_outcome` 和 `__on_lightning`。爆炸结果对应原版爆炸流程，并反映地形保护的结果。闪电回调对应雷暴中的自然落雷。

## Scarpet events and shapes / Scarpet 事件与形状

| Feature / 功能名 | 中文译名 | Values / 可用数值 | Description / 功能介绍 |
| --- | --- | --- | --- |
| `__on_chunk_generated`, `__on_chunk_loaded`, `__on_chunk_unloaded` | 区块生命周期 | `(x, z)` | Receives the world block coordinates of the chunk origin. Load callbacks run after the chunk has completed loading. <br> 参数为区块原点的世界方块坐标。加载回调在区块加载完成后运行。 |
| `__on_player_takes_damage`, `__on_player_deals_damage`, `entity_event` | 玩家与实体伤害事件 | `on_damaged`, `on_death` | Player damage callbacks receive the damage before armor and may return `'cancel'`. Attach entity callbacks with `entity_event`. <br> 玩家伤害事件收到护甲减伤前的数值，可返回 `'cancel'`。可用 `entity_event` 监听单个实体的受伤和死亡。 |
| `__on_player_rides`, `__on_player_collides_with_entity` | 载具输入与实体接触 | — | Reports riding controls and the vanilla player touch event. <br> 监听载具控制输入和原版玩家接触实体事件。 |
| `draw_shape` | Scarpet 客户端形状 | `line`, `box`, `sphere`, `cylinder`, `polygon`, `label`, `block`, `item` | A client with NeoForge Carpet renders temporary shapes in the world. Clients without shape support see vanilla particles for supported shapes. <br> 安装 NeoForge Carpet 的客户端在世界中渲染临时形状。未安装的客户端用原版粒子显示适用的形状。 |

Port coverage and deliberate exclusions are recorded in [the port status](docs/REMAINING.md).

移植覆盖范围与已确定舍弃的功能见[移植状态](docs/REMAINING.md)。

## Build and validation / 构建与验证

Use Java 21 and Gradle 9.2.1. Run `gradle build` to build the mod JAR in `build/libs/`. Run `gradle runGameTestServer` for the dedicated-server tests. Optional mod tests exercise their integrations when those mods are loaded.

使用 Java 21 和 Gradle 9.2.1。执行 `gradle build`，模组 JAR 位于 `build/libs/`。执行 `gradle runGameTestServer` 可运行专用服务端测试，加载相应可选模组时会覆盖联动场景。

The test suite covers item stacks, fake-player inventory and train movement, Lifetime sources, PvP, Scarpet, diagnostics, natural spawning, TNT rules and string farms. Integration runs include Create, Create Aeronautics, Sable, Curios, AE2, AE2LT and KubeJS.

测试覆盖物品堆叠、假人背包和列车移动、Lifetime 来源、PvP、Scarpet、诊断、自然刷怪、TNT 规则和刷线机。联动测试包含 Create、Create Aeronautics、Sable、Curios、AE2、AE2LT 和 KubeJS。

## License and credits / 许可与致谢

The project uses the [MIT License](LICENSE), the same license as [Fabric Carpet](https://github.com/gnembon/fabric-carpet/blob/1.4.147/LICENSE). Copyright notices and upstream credits ship with the source and the mod JAR. [Upstream credits](NOTICE.md)

本项目采用 [MIT 许可证](LICENSE)，与 [Fabric Carpet](https://github.com/gnembon/fabric-carpet/blob/1.4.147/LICENSE) 一致。版权声明和上游致谢随源码及模组 JAR 一起分发。[上游致谢](NOTICE.md)

## AI use disclosure / AI 使用披露

Portions of the code were generated with assistance from DeepSeek and OpenAI Codex (GPT-6).

部分代码由 DeepSeek 和 OpenAI Codex（GPT-6）辅助生成。
