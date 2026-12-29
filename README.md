# NeoForge Carpet / 地毯NeoForge版

[![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-green)](https://www.minecraft.net/)
[![NeoForge 21.1.267+](https://img.shields.io/badge/NeoForge-21.1.267%2B-orange)](https://neoforged.net/)
[![MIT and CC BY-SA 4.0](https://img.shields.io/badge/License-MIT%20%2B%20CC%20BY--SA%204.0-lightgrey)](NOTICE.md)

### 版本与下载 / Versions and downloads

**Minecraft 1.21.1 是主要开发和更新版本。** 新功能、修复和模组联动优先在 1.21.1 上更新。其他版本均为移植版，更新进度可能不同，也不保证功能完全一致。大多数联动能否实现，取决于相关模组是否适配目标 Minecraft 版本和加载器，以及所需的接口和依赖是否可用。请以对应移植版发布说明中列出的实测功能为准。

**Minecraft 1.21.1 is the primary development and update target.** Other versions are ports. Their update schedules and features may differ. Most integrations depend on whether the other mod supports the target Minecraft version and loader and provides the required APIs and dependencies. Check each port’s release notes for verified features.

| Minecraft | 加载器 / Loader | Java | 下载 / Download |
| --- | --- | --- | --- |
| **1.21.1** | NeoForge 21.1.267+ | 21 | [1.3.0 主线正式版 / Stable](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0) |
| 1.20.1 | Forge / NeoForge（同一文件 / one JAR） | 17 | [1.3.0-alpha 移植版 / Port](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha) |
| 1.21.11 | NeoForge | 21 | [1.3.0-alpha 移植版 / Port](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha) |

两个移植版都保留了 Scarpet，都不含航空学和 Sable 联动。其中，只有 **1.20.1** 提供机械动力和 KubeJS 联动。

Both ports include Scarpet and omit Aeronautics and Sable integrations. Of the two ports, only **1.20.1** includes Create and KubeJS integrations.

[更新日志 / Changelog](CHANGELOG.md) · [移植版实测范围 / Tested port features](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha)

<p align="center">
  <img src="docs/images/carpet-poster-white.png" alt="NeoForge Carpet" width="100%">
</p>

### Language and tables / 语言与表格
#### [English](#english) · [简体中文](#中文) · [Table of contents / 表格目录](#rules)

Mod Language Support: English (US) /简体中文 (中国大陆) /繁體中文 (台灣)

<a id="english"></a>
## English

NeoForge Carpet is an unofficial NeoForge port of [Fabric Carpet](https://github.com/gnembon/fabric-carpet) for Minecraft 1.21.1. It brings Carpet's server-side rules, diagnostics, fake players and Scarpet to NeoForge, with optional client-side UI and rendering.

> [!WARNING]
> **NeoForge Carpet 1.3.0** · Back up your world and test on a copy before upgrading. Spawn and AI rules can change farm output. Do not install it alongside Rolling Gate, Carpet Neoforged, Bedsheet or Curtain.

### Requirements and installation for 1.21.1

- **Minecraft:** Java Edition 1.21.1
- **NeoForge:** 21.1.267 or a newer 21.1.x release
- **Java:** 21

1. Back up the world.
2. Place the JAR in the server’s `mods/` folder. Install it on the client for the full fake-player UI and client-side rules. Players without Carpet can still use server commands and the main fake-player inventory.
3. Restart and run `/carpet version` to check the installed version. On multiplayer servers the command also shows your client version or handshake status.
4. Remove older NeoForge Carpet JARs; do not run two versions side by side.

See [optional integrations](#integrations) for mod compatibility. Carpet works without Create CIR Addition. If you use Create CIR Addition 3.7.0 on a dedicated server, it requires Carpet 1.2.0 or later on the server.

After loading the world configuration, dedicated servers log the CARPET banner, version and startup status, then list only available rules that differ from their built-in defaults. Custom text is hidden. When Create is installed, players get one localized Create message with a project link two seconds after joining.

### Highlights

The new mob AI and perimeter spawning rules are opt-in. Test one at a time under the same load with `/profile blockEntities 300` or `/profile entities 300`. They work with server-side Carpet alone.

With Cataclysm installed, `/carpet cataclysm laserRangeLimit` defaults to `true` and limits each laser to 1,000 blocks of travel. The separate `projectileLifetimeLimit` rule defaults to `infinite`, and `entityHeightGuard` defaults to `false`.

**Vanilla**
- `passiveMobOptimization` reduces AI updates for idle passive mobs away from players. `hostileMobOptimization` pauses distant idle monsters after their first 100 ticks. See [mob and spawning rules](#rules-survival) for wake conditions and exceptions.
- `/carpet perimeterSpawnOptimization true` checks low cleared chunks after 100 unsuccessful natural spawning ticks. Capped, disabled and simulated rounds do not count. It checks the surface first, then underground cavities. Only block light counts, even during the day. Passing chunks retry once every 1200 ticks (60 seconds at 20 TPS). This includes slime chunks, so check the output of any lit slime farms.
- `lagFreeSpawning` reuses the biome for a single spawn attempt and skips redundant collision scans. With all three custom structure spawning rules off, Carpet skips its extra structure lookup.
- Vanilla frogs use indexed long-jump draws with the same weights and random sequence. With My Nether’s Delight, empty areas skip the magma cake search. Both optimizations run independently of AI throttling.
- Vanilla-style TNT, budding-block and spawn protections keep their original tags and fall back safely when optional mods are absent.

**NeoForge**
- The fake-player **Actions** page toggles attack/use, movement and jump actions between **Run** and **Stop**; one-shot actions grey out for four ticks and changing a preceding control force-stops the old action.
- **Jump** is a separate action with once, continuous and interval modes, plus a red **Stop all actions** row.
- The `announceSettingChanges` rule broadcasts successful `/carpet` changes (`true`, `ops` or `false`).
- Completed Scarpet chunk, damage, death, riding, contact, explosion and lightning callbacks; `draw_shape` renders on supported clients and falls back to particles otherwise.
- `/cleanup` removes item entities; `/xpcleanup` removes experience orbs and Touhou Little Maid power point entities and reports both counts.
- `/counter` colours item names and supports fraction multipliers; `/lifetime` separates spawn and removal causes and now tracks P-point entities.
- Any player can run `/carpet check` to compare client and server versions and see which client features their connection may lack. The server accepts compatible older clients and players without Carpet. Five seconds after login, players who report an older Carpet version above 1.1.0 receive one yellow upgrade notice. Late reports are handled when they arrive. Unconfirmed versions stay silent. Limited creative flight draws a client-only 3×3-chunk boundary.
- Rules for missing optional mods stay hidden.
- Optional Create and Apotheosis paths check that the mod is loaded and disable themselves when absent.

**Mod integrations**
- The [Create rules](#rules-create) cover inventory scans, seated mobs, covered belts and rotating bearings. Try `/carpet create betterChute true` for chutes attached to large item vaults. `/carpet create bearingCollisionOptimization true` keeps working blocks active on eligible unattended farms.
- Standing fake players respect Create carriage collisions and follow moving trains more reliably; clients interpolate the bot in carriage coordinates.
- Apotheosis invader equipment and drops preserve affixes, enchantments, rarity and drop chances; a same-rarity affix item is guaranteed on death, and Deeper and Darker armor can replace top-tier gear.
- `apotheosis invaderCataclysmDisabled`, `apotheosis invaderSpawnInModdedDimensions` and `apotheosis invaderSpawnNearHavenDisabled` control Cataclysm picks, modded-dimension spawning and Haven-player proximity.
- `/carpet ae2 generators` controls AE2 crystal resonance and vibration chambers, migrated from Create CIR Addition.
- Create CIR Addition cleanup, home, redstone-link and quantum permissions are documented in the shared integration table.
- `apotheosis bossGuard` adds boss damage protection and half-health phases using server-side titles and particles, with live Cataclysm boss limit changes. `create_enchantment_industry gemCutAllowance` caps the purity produced by the Enchantment Industry Gem Cutter.
- `commandLocate`, `createoreexcavation locate` and `createdieselgenerators oilLocate` set access to vanilla and modded location queries. With FTB Teams installed, use `/player <bot> joinFTBTeam <party>` to join an online fake player to a party.

### Fake players at a glance

Operators can spawn, control and script fake players with `/player`. The client install adds three pages to the fake-player inventory: **Inventory**, **Equipment** and **Actions**. The Actions page exposes attack/use, movement, jump, view, sneak, refill and a stop-all control. Details and values are in the shared [fake-player command table](#fake-players) and [fake-player rule table](#fake-player-rules).

### Scarpet and scripting

Scarpet apps can use Carpet's player, entity, chunk, damage, explosion and lightning callbacks. On servers with KubeJS 7 and Rhino, `ScarpetEvents.call` registers JavaScript functions callable from Scarpet; native Scarpet works without KubeJS. See the shared [Scarpet table](#scarpet) and the [scripting notes](docs/scarpet-kubejs.md).

### Commands and rules

Every mod/component, command, rule and Scarpet event is documented once in the shared bilingual [reference tables](#rules). Use `/carpet list <keyword>` to search in your language. Inspect general rules with `/carpet <rule>` and mod rules with `/carpet <mod_id> <rule>`. Click **Set as default** to save a change for this world.

See [counter usage](docs/counter.md) and [lifetime usage](docs/lifetime.md) for worked examples.

### Build and validation

Use Java 21 and Gradle 9.2.1. `gradle build` writes the mod JAR to `build/libs/`; `gradle runGameTestServer` runs the dedicated-server tests. Optional tests exercise Create, Create Aeronautics, Sable, Curios, AE2, AE2LT and KubeJS when those mods are present. The suite covers item stacks, fake-player inventory and train movement, Lifetime, PvP, Scarpet, diagnostics, spawning and TNT rules. It also checks public access to `/carpet check`, COE and CDG query permissions, and native FTB party membership when the relevant mods are loaded.

### License

The project uses the [MIT License](LICENSE) from Fabric Carpet. The Boss Guard code adapted from Create CIR Addition retains CC BY-SA 4.0. Upstream credits and license details are in [NOTICE.md](NOTICE.md).

<a id="中文"></a>
## 简体中文

NeoForge Carpet 是 [Fabric Carpet](https://github.com/gnembon/fabric-carpet) 的非官方 NeoForge 移植版，面向 Minecraft 1.21.1。它把 Carpet 的服务端规则、诊断、假人和 Scarpet 带到 NeoForge，并提供可选的客户端界面与渲染。

> [!WARNING]
> **NeoForge Carpet 1.3.0** · 安装或升级前请备份存档，并在副本上测试。刷怪与 AI 规则可能改变农场产量。不要与 Rolling Gate、Carpet Neoforged、Bedsheet 或 Curtain 同时安装。

### 1.21.1 环境与安装

- **Minecraft：** Java 版 1.21.1
- **NeoForge：** 21.1.267 或更新的 21.1.x
- **Java：** 21

1. 备份存档。
2. 将 JAR 放入服务端 `mods/`。客户端也安装后可使用完整的假人界面和客户端规则。未安装 Carpet 的玩家仍可使用服务端指令和假人主背包。
3. 重启后用 `/carpet version` 确认安装版本。联机时还会显示自己的客户端版本或握手状态。
4. 删除旧的 NeoForge Carpet JAR，不要同时运行两个版本。

兼容信息见[可选联动表](#integrations)。Carpet 可独立运行。若专用服同时安装 Create CIR Addition 3.7.0，服务端需要 Carpet 1.2.0 或更高版本。

专用服读完存档配置后，在游戏日志中逐行输出 CARPET 大字、版本和加载状态，随后仅列出当前可用且与内置默认值不同的规则。自定义文本不会写入启动摘要。若已安装机械动力，玩家进服两秒后只收到一条带项目链接的机械动力联动提示。

### 功能亮点

新增的生物 AI 和空置域刷怪优化默认关闭，只需服务端安装 Carpet。建议每次只开启一项，保持相同负载，在开关前后用 `/profile blockEntities 300` 或 `/profile entities 300` 对比耗时。

安装灾变后，`/carpet cataclysm laserRangeLimit` 默认开启，每枚激光弹的累计射程上限为 1,000 格。独立的投射物飞行时间规则 `projectileLifetimeLimit` 默认为 `infinite`，实体高度保护 `entityHeightGuard` 默认关闭。

**原版**
- `passiveMobOptimization` 降低远离玩家的空闲被动生物的 AI 更新频率。`hostileMobOptimization` 允许远处的空闲怪物在生成 100 刻后暂停 AI。唤醒条件和例外见[生物与刷怪规则](#rules-survival)。
- `/carpet perimeterSpawnOptimization true` 在连续 100 个有自然刷怪尝试的游戏刻均失败后，先检查地表，再检查地下空腔。已达上限、关闭的类别和模拟刷怪不计入失败。只看方块光，白天的天空光也不算。通过的区块每 1200 刻（20 TPS 下 60 秒）重试一次。史莱姆区块同样适用，开启后请留意有照明的史莱姆农场产量。
- `lagFreeSpawning` 复用单次刷怪尝试的群系结果并跳过已确认安全的空间碰撞扫描。三项自定义结构刷怪规则全部关闭时，Carpet 跳过额外的结构查询。
- 原版青蛙的长跳落点使用权重索引，保留原权重和随机序列。安装下界乐事后，附近确定没有岩浆蛋糕时跳过逐格搜索。两项优化均不依赖 AI 降频。
- 原版 TNT、母岩相关规则和生成保护沿用标签；缺少可选模组时安全回退。

**NeoForge**
- 假人**动作**页在持续/间隔模式下，把攻击/使用、移动和跳跃在执行与停止之间切换；单次动作按下后置灰 4 tick，修改前置控件会强制停止旧动作。
- **跳跃**是独立动作，支持单次、持续和间隔，最后一行红色“终止一切动作”执行 `/player <名字> stop`。
- `announceSettingChanges` 可把成功的 `/carpet` 修改广播给全服（`true`）、权限 1 及以上（`ops`）或关闭（`false`）。
- 补齐 Scarpet 的区块、伤害、死亡、乘骑、接触、爆炸和闪电回调；`draw_shape` 在支持客户端渲染，否则回退粒子。
- `/cleanup` 清理掉落物；`/xpcleanup` 清理经验球和车万女仆的 P 点实体，并分别回报数量。
- `/counter` 按材料与稀有度上色并支持分数乘数；`/lifetime` 区分生成/消失原因，并新增 P 点实体追踪。
- 任意玩家都可用 `/carpet check` 对比双端版本，并查看当前连接可能无法使用的客户端功能。服务端支持兼容的旧客户端，未安装 Carpet 的玩家也可以加入。若客户端明确上报的版本高于 1.1.0 且低于服务端，进入游戏 5 秒后会收到一次黄色升级提示。迟到的回包在确认后补发，版本不明时不提示。受限创造飞行显示仅客户端可见的 3×3 区块边界。
- 缺少可选模组时隐藏对应规则。
- Create / Apotheosis 可选路径先检查模组；未安装时自动关闭。

**具体模组联动**
- [机械动力规则](#rules-create)涵盖库存扫描、坐垫生物、封闭传送带和旋转轴承。溜槽连接大型保险库时可尝试 `/carpet create betterChute true`。`/carpet create bearingCollisionOptimization true` 可让符合条件的无人值守农场只保留工作方块的碰撞检测。
- 站立假人检查 Create 车厢碰撞体，在低速过弯和缓坡上更稳地跟随列车；安装本模组的客户端按车厢坐标插值假人。
- 神化入侵者装备和掉落保留词条、附魔、稀有度与掉落率；死亡时保底一件同品质词条物品，幽邃黑暗护甲可替换高稀有度装备。
- `apotheosis invaderCataclysmDisabled`、`apotheosis invaderSpawnInModdedDimensions`、`apotheosis invaderSpawnNearHavenDisabled` 分别控制灾变候选、模组维度生成和居所玩家附近禁刷。
- `/carpet ae2 generators` 控制 AE2 水晶谐振与谐振仓，从 Create CIR Addition 迁入。
- Create CIR Addition 的清理、主城、红石链路和量子环权限见共用联动表。
- `apotheosis bossGuard` 提供 BOSS 伤害防护与半血阶段，由服务端发送标题和粒子，并可热重载灾变 BOSS 限制。`create_enchantment_industry gemCutAllowance` 限制附魔工业宝石切割机的产出纯度。
- `commandLocate`、`createoreexcavation locate` 和 `createdieselgenerators oilLocate` 分别控制原版及模组查询权限。安装 FTB Teams 后，有权限的玩家可用 `/player <假人> joinFTBTeam <队伍>` 将在线假人加入队伍。

### 假人概览

管理员可用 `/player` 生成、控制和编写假人。客户端安装后，假人背包分为**背包、装备、动作**三页。动作页包含攻击/使用、移动、跳跃、视角、潜行、补货和终止一切动作。具体参数见共用的[假人指令表](#fake-players)和[假人规则表](#fake-player-rules)。

### Scarpet 与脚本

Scarpet 应用可监听 Carpet 的玩家、实体、区块、伤害、爆炸和闪电回调。安装 KubeJS 7 与 Rhino 时，可用 `ScarpetEvents.call` 注册 Scarpet 可调用的 JavaScript 函数；未安装 KubeJS 时仍可使用原生 Scarpet。见共用的[Scarpet 表](#scarpet)和[脚本说明](docs/scarpet-kubejs.md)。

### 指令与规则

所有模组/组件、指令、规则和 Scarpet 事件都只列在共用的[双语参考表](#rules)中。用 `/carpet list <关键词>` 按当前语言搜索。通用规则用 `/carpet <规则>` 查看，模组规则用 `/carpet <模组ID> <规则>` 查看。点击**设为默认**可将当前值保存为世界启动默认值。

计数器与寿命的详细用法见 [counter 使用说明](docs/counter.md) 与 [lifetime 使用说明](docs/lifetime.md)。

### 构建与验证

使用 Java 21 和 Gradle 9.2.1。`gradle build` 把模组 JAR 写到 `build/libs/`；`gradle runGameTestServer` 运行专用服务端测试。加载相应可选模组时，测试会覆盖 Create、Create Aeronautics、Sable、Curios、AE2、AE2LT 和 KubeJS。测试覆盖物品堆叠、假人背包和列车移动、Lifetime、PvP、Scarpet、诊断、自然刷怪和 TNT 规则，也会验证 `/carpet check` 的公开权限以及已加载模组的 COE、CDG 查询权限和 FTB 假人入队。

### 许可

本项目沿用 Fabric Carpet 的 [MIT 许可证](LICENSE)。移植自 Create CIR Addition 的 Boss Guard 代码保留 CC BY-SA 4.0。上游致谢与许可细节见 [NOTICE.md](NOTICE.md)。

<a id="rules"></a>
## Reference tables / 参考表目录

以下指令、规则和联动表适用于 **1.21.1**。其他版本请查看[移植版发布说明](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha)。

The commands, rules and integrations below apply to **1.21.1**. For other versions, see the [port release notes](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha).

- **Commands and scripting / 指令与脚本**<br>
  [Commands / 指令](#commands) · [Fake player commands / 假人指令](#fake-players) · [Scarpet events and shapes / 事件与形状](#scarpet)
- **Vanilla and general rules / 原版与通用规则**<br>
  [Administration and diagnostics / 管理与诊断](#rules-admin) · [Fake players / 假人](#fake-player-rules) · [Survival and redstone / 生存与红石](#rules-survival) · [Explosions, structures and clients / 爆炸、结构与客户端](#rules-explosions)
- **Mod integrations / 模组联动**
  - [Apotheosis / 神化](#rules-apotheosis)
  - [Applied Energistics 2 / 应用能源 2](#rules-ae2)
    - [Applied Generators / 应用发电机](#rules-appgen)
  - [Carry On / 搬运](#rules-carry-on)
  - [Create / 机械动力](#rules-create)
    - [CIR Addition / CIR 附加](#rules-cir)
    - [Crafts & Additions / 创想附加](#rules-cca)
    - [Diesel Generators / 柴油动力](#rules-cdg)
    - [Enchantment Industry / 附魔工业](#rules-cei)
    - [Ore Excavation / 矿石开掘](#rules-coe)
  - [FTB Teams / FTB 队伍](#rules-ftb-teams)
  - [Cataclysm / 灾变](#rules-cataclysm) · [Infernal Mobs / 精英怪](#rules-infernal)
  - [Sable / 航空学物理结构](#rules-sable)
  - [Spark](#rules-spark)
  - [Touhou Little Maid / 车万女仆](#rules-touhou-little-maid)
  - [WorldEdit / 创世神](#rules-worldedit)
- **Shared permissions / 共用权限**<br>
  [Create and Sable / 机械动力与物理结构](#rules-dynamic)
- [Optional mods and components / 可选模组与组件](#integrations)

Rules are grouped by the mod that uses them. A general rule such as `movableAmethyst` stays in the vanilla section even when it also works with modded blocks. The source column credits the project the feature came from.

规则按实际作用对象归类。`movableAmethyst` 等同时适用于原版和模组方块的规则保留在通用表中。来源列标明功能出处。

<a id="commands"></a>
### Commands / 指令

Mod-specific commands require the corresponding mod. <br> 联动指令需要安装对应模组。

Square brackets mark optional arguments. Use `/carpet <rule> [value]` for general rules and `/carpet <mod_id> <rule> [value]` for mod rules. Omit the value to inspect the rule. `/carpet create` lists Create rules. Search with `/carpet list <keyword>` or press Tab to complete a partial name. An edit lasts until restart. Click **Set as default** to save it for this world.

方括号内的参数可省略。通用规则用 `/carpet <规则> [值]`，模组规则用 `/carpet <模组ID> <规则> [值]`。省略值可查看当前值和启动默认值。用 `/carpet create` 列出机械动力规则，`/carpet list <关键词>` 搜索，或输入部分名称后按 Tab 补全。修改只在本次开服生效，点击**设为默认**可保存到当前世界。

| Action / 操作 | Example / 示例 |
| --- | --- |
| Inspect / 查看 | `/carpet create contraptionOverflow` |
| Change for this session / 临时修改 | `/carpet create contraptionOverflow pause` |
| Save for this world / 保存为世界默认值 | `/carpet setDefault create contraptionOverflow pause` |
| Restore the built-in default / 恢复内置默认值 | `/carpet removeDefault create contraptionOverflow` |

| 指令 ID / Command ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `/carpet` | 规则菜单 — Opens the rules and diagnostics menu or filters the registered rules. <br> 打开规则和诊断菜单，或筛选已注册规则。 | `list`, `list defaults`, `list <category or keyword>` | Fabric Carpet |
| `/xpcleanup` | 清理经验球和 P 点 — Removes experience orbs and Touhou Little Maid power point entities, reporting both counts. <br> 清理经验球和车万女仆的 P 点实体，分别回报数量。 | `commandExperienceCleanup` | 原创 / Original |
| `/cleanup` | 清理掉落物 — Removes dropped item entities and reports the count. With Create CIR Addition installed, the command points to `/cir forceCleanup`. <br> 清理掉落物实体并回报数量；安装 Create CIR Addition 时提示使用 `/cir forceCleanup`。 | `commandItemCleanup` | 原创 / Original |
| `/carpet check` | 客户端兼容性查询 — Any player can compare their client and server versions and see which client features may be unavailable. <br> 任意玩家均可查询双端版本差异及可能受影响的客户端功能。 | — | 原创 / Original |
| `/carpet apotheosis bossGuard reload` | 重载 Boss Guard — Reloads `config/neoforge_carpet-boss-guard.json` without restarting. Requires Apotheosis and permission level 2. <br> 在运行中重载 BOSS 防护配置，需要神化和 2 级权限。 | — | Create CIR Addition |
| `/carpet mobcaps` and `/spawn mobcaps` | 刷怪上限查询 — Shows loaded mob counts and global caps. Defaults to the current dimension. <br> 查询已加载生物数量和对应全局上限，默认当前维度。 | `[dimension]` | Fabric Carpet |
| `/carpet serverOwner <player>` | 设置服主 — The dedicated server console assigns one owner by UUID and broadcasts the change. A new assignment replaces the previous owner and grants the new owner kick, ban, pardon, ban list and whitelist access. <br> 专用服控制台按 UUID 设置唯一服主并广播。再次设置会替换旧服主，授权新服主使用踢出、封禁、解封、封禁列表和白名单指令。 | — | 原创 / Original |
| `/carpet setDefault` and `removeDefault` | 设置与重置启动默认值 — Saves a startup value in `neoforge_carpet-server.toml` or restores the built-in default. `/carpet <rule> <value>` applies for the current session. <br> 在 `neoforge_carpet-server.toml` 保存启动默认值，或恢复内置默认值。`/carpet <规则> <值>` 在本次开服期间生效。 | `setDefault <rule> <value>`, `removeDefault <rule>` | Fabric Carpet |
| `/carpet tps` | TPS / MSPT 查询 — Reports server tick rate and tick time. <br> 查询服务端刻速和每刻耗时。 | — | Fabric Carpet |
| `/carpet version` | 版本查询 — Shows the installed version in singleplayer or the console. On a server it also shows your client version or handshake status. <br> 单人游戏及控制台显示模组版本。联机时同时显示服务端版本和自己的客户端版本或握手状态。 | — | 原创 / Original |
| `/counter create [<x> <y> <z>]` | 机械动力吞吐计数 — Lists measurement points in the current dimension or reports the total and per-minute item rates at one point. Operators manage points. Bindings persist across restarts and counts reset. <br> 列出当前维度的计数点，或查看单点的总量及各物品每分钟通过量。管理员可管理计数点。重启后保留坐标，计数从零开始。 | `realtime`, `add`, `remove`, `reset` after the coordinates / 跟在坐标之后 | 原创 / Original |
| `/counter` or `/carpet counter` | 漏斗计数查询、教程与重置 — Shows counted items and hourly rates when `hopperCounters` is on. With no arguments it shows the tutorial; `/counter list` lists every channel. Counter values reset at server restart. <br> 开启漏斗计数后查询总量与每小时速率；不带参数显示教程，`/counter list` 列出全部通道。重启服务端会清空计数。 | `[color]`, `[color] realtime`, `[color] reset`, `reset` | Fabric Carpet |
| `/counter yield create` and `/counter yield manual` | 产率计算器 — Compares a Create transfer-counter total or a manual input total with a wool output total. Multipliers accept decimals and fractions such as `1/3`. Use totals only; rates remain in `/counter`. <br> 将机械动力传输计数器或手动输入总数与羊毛输出总数比较；乘数支持小数和 `1/3` 这类分数，只用总数量，速率仍看 `/counter`。 | `create <pos> <output color> [multiplier]`, `manual <input total> <output color> [multiplier]` | 原创 / Original |
| `/distance` | 距离测量 — Measures straight-line, horizontal and Manhattan distance. <br> 测量直线、水平和曼哈顿距离。 | `from [pos]`, `to [pos]`, `from <pos> to <pos>` | Fabric Carpet |
| `/draw` | 方块几何绘制 — Operators can create block shapes, optionally using `replace <filter>`. Example `/draw ball ~ ~ ~ 3 minecraft:glass`. <br> 管理员可绘制方块图形，也可用 `replace <过滤器>` 限定替换目标。例如 `/draw ball ~ ~ ~ 3 minecraft:glass`。 | `sphere`, `ball`, `diamond`, `pyramid`, `cone`, `cylinder`, `cuboid` | Fabric Carpet |
| `/dynamic <create\|sable> [dimension]` | 结构坐标 — Lists world coordinates for Create contraptions and trains or Sable physics structures. Defaults to the command source's dimension. Unloaded entries show saved positions. <br> 列出机械动力动态结构与列车，或 Sable 物理结构的世界坐标。省略维度时使用指令所在维度，未加载的结构显示已保存的位置。 | Governed by `create commandDynamicQuery` / 权限见 `create commandDynamicQuery` | 原创 / Original |
| `/dynamic remove <create\|sable> <x> <y> <z>` | 按坐标清除结构 — Removes one loaded structure occupying the specified block in the command source's dimension. Use Create's manual disassembly for trains. <br> 清除指令所在维度中占用指定方块坐标的一个已加载结构。列车请使用 Create 的手动拆解功能。 | Governed by `create commandDynamicRemove` / 权限见 `create commandDynamicRemove` | 原创 / Original |
| `/info block` | 方块信息 — Shows block information with an optional text filter. <br> 查询方块信息，可按正则表达式筛选。 | `<pos> [grep <regex>]` | Fabric Carpet |
| `/language` | 个人语言 — Chooses the user's saved language and refreshes the Tab text. <br> 保存个人语言选择并刷新 Tab 文案。 | `auto`, `en_us`, `zh_cn`, `zh_tw` | 原创 / Original |
| `/lifetime` | 实体寿命追踪 — Starts a manual session or shows a summary for the current dimension. <br> 手动启停会话，或查看当前维度的统计。 | `tracking start`, `tracking stop`, `tracking restart`, `realtime` | Carpet TIS Addition |
| `/lifetime <entity_type>` | 指定实体追踪详情 — Reports lifetime in ticks and per-hour entry rates. <br> 按游戏刻显示寿命，按小时显示实体加入速率。 | `life_time`, `spawning`, `removal`, optional `realtime` / 可选 | Carpet TIS Addition |
| `/lifetime create` | Create 动态结构统计 — Reports trains and other contraptions separately in this dimension. Ordinary contraptions count toward the existing total once observed on this server run. <br> 分别显示本维度列车和其他动态结构的现存、已加载及本次追踪加入和移除数量。其他结构在本次服务器运行中加载过后计入现存。 | — | 原创 / Original |
| `/lifetime createTrains` | Create 列车统计 — Counts registered trains in this dimension. A train counts as loaded when at least one of its carriages is loaded here. <br> 单独统计本维度的列车，每列计一次。有至少一节车厢在本维度加载的列车计入已加载。 | — | 原创 / Original |
| `/lifetime filter` | 寿命追踪筛选 — Selects newly observed entities using an `@e` selector. <br> 通过 `@e` 选择器筛选新加入观测的实体。 | `global` or entity ID, `set <selector>`, `clear` | Carpet TIS Addition |
| `/lifetime minecraft:item <item_id>` | 按物品 ID 查询掉落物 — Counts item entities by the item ID they carried on entry and identifies recognized vanilla, Create, and Enchantment Industry producers. For example, use `/lifetime minecraft:item minecraft:iron_ingot removal`. <br> 按实体加入时携带的物品 ID 统计，并区分已识别的原版、机械动力和附魔工业来源。例如 `/lifetime minecraft:item minecraft:iron_ingot removal`。 | Same report options / 同上 | Carpet TIS Addition |
| `/lifetime recorder` | 寿命追踪记录器 — Writes events to CSV under the world folder. <br> 在存档目录下保存事件 CSV。 | `status`, `enable`, `disable` | Carpet TIS Addition |
| `/lifetime sable` | Sable 物理结构统计 — Shows existing and loaded structures in this dimension and additions and removals during the tracking session. Chunk reloads do not count as a new structure. <br> 显示本维度的现存和已加载结构，以及本次追踪中实际加入与移除的数量。区块重载不计为新建。 | — | Carpet TIS Addition |
| `/log` | 实时日志订阅 — Toggles subscriptions, with operator access to other online players' subscriptions. <br> 切换实时订阅，管理员可管理其他在线玩家的订阅。 | `<logger> [option] [player]`, `<logger> clear`, `clear [player]` | Fabric Carpet |
| `/log cirStorageSync` | Tab CIR 随车库存压缩 — Displays CIR's cumulative mounted storage compression count, bytes saved and average compression time per packet. <br> 在 Tab 页脚显示 CIR 随车库存同步的累计压缩包数、节省的数据量和每包平均压缩耗时。 | Toggle / 开关 | 原创 / Original |
| `/log counter` | Tab 漏斗计数 — Shows selected totals and hourly rates. The default color is `white`. <br> 显示指定颜色的计数和每小时速率，默认白色。 | One color or a comma-separated list / 单色或逗号分隔色名 | Fabric Carpet |
| `/log explosions` | 爆炸日志 — Reports explosions in chat. Full mode shows the blast power, fire setting, block interaction and knockback from the vanilla explosion path. Explosions handled by mods such as AE2 Tiny TNT show the information their NeoForge event provides. The TNT label requires a fuse, a registry path containing `tnt`, and a detonation event. <br> 在聊天栏记录爆炸。完整模式显示原版爆炸流程的强度、起火设置、方块处理和击退。AE2 迷你 TNT 等由模组处理的爆炸显示其 NeoForge 事件提供的信息。TNT 分类要求实体注册名含 `tnt`、存在引信和实际触发爆炸事件。 | `brief`, `full` | Fabric Carpet |
| `/log lifetime` | 寿命追踪 Tab — Shows this dimension's counts and most frequent item removal reasons in Tab. <br> 在 Tab 中显示当前维度统计与常见掉落物移除原因。 | — | Fabric Carpet |
| `/log mobcaps` and `/log carpetLegacyMobcaps` | 本地化与原版刷怪上限 — Shows one style at a time and keeps the selected dimension when switching. <br> 两种样式只会同时订阅一种，切换时保留维度选项。 | `dynamic`, `overworld`, `nether`, `end` | Fabric Carpet |
| `/log packets` | Tab 数据包计数 — Shows server packet receive and send counts. <br> 显示服务端收发包计数。 | Toggle / 开关 | Fabric Carpet |
| `/log pathfinding` | 寻路日志 — Shows particles for searches that meet the subscriber's duration threshold. The default is 20 ms. <br> 用粒子显示达到订阅者耗时阈值的寻路，默认 20 毫秒。 | `[milliseconds]`, `clear` | Fabric Carpet |
| `/log serverLoad` | Tab 服务端负载 — Shows the server Java process CPU percentage and used/max heap in GiB alongside other Tab loggers. <br> 在 Tab 页脚显示服务端 Java 进程的 CPU 百分比和已用／最大堆内存（GiB），可与其他日志同时订阅。 | Toggle / 开关 | Fabric Carpet |
| `/log tnt`, `fallingBlocks`, `projectiles` | TNT、下落方块与投射物日志 — Prints the selected event details in chat. <br> 在聊天栏输出所选事件的简要或完整记录。 | `brief`, `full` | Fabric Carpet |
| `/log tps` | Tab 刻速与耗时 — Shows the colored TPS and MSPT footer. <br> 在 Tab 页脚显示彩色 TPS 与 MSPT。 | Toggle / 开关 | Fabric Carpet |
| `/owner` | 查询服主 — Shows the current owner or prompts the player to set one through the console. <br> 显示当前服主，或提示通过控制台设置。 | — | 原创 / Original |
| `/perimeterinfo` | 刷怪范围检查 — Scans loaded columns between 24 and 128 blocks from the center and reports ground, water and optional mob-specific candidates. <br> 检查距中心 24 至 128 格的已加载区域，报告地面、水中及指定生物的候选点。 | `[<pos> [mob]]` | Fabric Carpet |
| `/profile blockEntities` | 方块实体耗时分析 — Ranks block entity types by time per tick across dimensions. Each row includes updates per tick and mean time per update. Other time includes iteration, eligibility checks and sampling overhead. <br> 单列各维度方块实体耗时前十，同时显示每刻更新次数和单次平均耗时。其余耗时包括遍历、更新条件检查和采样开销。 | `[ticks]` | 原创 / Original |
| `/profile entities` | 实体耗时分析 — Ranks entities and block entities by updates and time per tick, with mean time per update. <br> 按每刻更新次数和用时排行实体与方块实体，并显示单次平均耗时。 | `[ticks]` | Fabric Carpet |
| `/profile health` | 游戏刻耗时分析 — Reports average server tick time and timings by dimension and subsystem. <br> 报告服务端平均刻耗时，并按维度和子系统列出用时。 | `[ticks]` | Fabric Carpet |
| `/script` | Scarpet 脚本 — Runs Scarpet apps and expressions. With KubeJS and Rhino, `kubejs_call` can invoke server-side JavaScript functions. <br> 加载 Scarpet 应用或运行表达式。安装 KubeJS 及 Rhino 时可用 `kubejs_call` 调用服务端 JavaScript 函数。 | `load`, `unload`, `run`, `invoke` and more / 等 | Fabric Carpet |
| `/spawn list` and `/spawn entities` | 刷怪候选与实体查询 — Checks spawn candidates or lists loaded entities in the current dimension. Add a mob category for clickable coordinates and `all` to include persistent mobs. <br> 检查候选刷怪类型或查询当前维度已加载实体。指定生物类别后列出可点击传送的坐标，追加 `all` 纳入持久生物。 | `list <pos>`, `entities [category [all]]` | Fabric Carpet |
| `/spawn mobcaps set` | 设置刷怪上限 — Sets the base hostile cap and scales the other categories proportionally. <br> 设置敌对生物的基础上限，并按相同比例调整其他类别。 | `<hostile cap>`, 1–1400 | Fabric Carpet |
| `/spawn mocking` | 模拟自然刷怪 — Uses native spawn checks and records simulated results while preventing mob insertion. <br> 保留原生刷怪检查，将通过的结果计入模拟统计并拦截实体入场。 | `true`, `false` | Fabric Carpet |
| `/spawn rates` | 自然刷怪轮数 — Sets the number of spawn rounds per eligible chunk for a category. Zero disables its rounds. <br> 设置指定类别在单个合格区块的刷怪尝试轮数，填 0 可停用该类别的轮次。 | `<category> <rounds>`, `reset` | Fabric Carpet |
| `/spawn test` | 加速刷怪测试 — Starts tracking, resets hopper counters and starts a vanilla tick sprint. The default is 72,000 ticks. <br> 开启追踪、重置漏斗计数并执行原版游戏刻冲刺，默认 72,000 刻。 | `[ticks [counter]]` | Fabric Carpet |
| `/spawn tracking` | 自然刷怪追踪 — Reports natural spawning rounds and recent positions. An optional box applies in the selected dimension. <br> 统计自然刷怪轮次并查看近期生成坐标，可在当前维度框选范围。 | `start [<from> <to>]`, `stop`, `<category>` | Fabric Carpet |
| `/track villager` | 村民 AI 追踪 — Shows breeding and golem state through temporary labels and particles. <br> 用临时标签和粒子显示村民繁殖及铁傀儡生成相关状态。 | `breeding`, `iron_golem_spawning`, `clear` | Fabric Carpet |

[↑ Table of contents / 返回目录](#rules)

<a id="fake-players"></a>
### Fake player commands / 假人指令

With `/player` permission you can control bots and yourself. Only you can run actions or `shadow` on your own live character. This restriction also applies to operators, the console and `/execute as`. On dedicated servers, a shadow bot takes over until you sign back in. Bots interact with blocks, items and entities without opening screens.

拥有 `/player` 权限的玩家可以控制假人或自己。包括 OP 在内，任何人都不能操控其他在线真人，控制台和 `/execute as` 同样受限。专用服务器上只有本人可使用 `shadow`，重新登录后接回角色。假人可以与方块、物品和实体交互，交互界面会被拦截。

| 指令 ID / Command ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `/player <name> attack`, `use`, `jump` | 攻击、使用与跳跃 — Performs an action once, continuously or at a positive tick interval. The Actions page toggles continuous/interval actions between Run and Stop, offers a Stop all actions button, and accepts 1–32767 ticks. <br> 执行一次、持续执行或按正整数游戏刻重复执行。动作页会让持续/间隔动作在执行与停止间切换，并提供“终止一切动作”，间隔输入为 1–32767。 | `once`, `continuous`, `interval <ticks>`, `stop` | Fabric Carpet |
| `/player <name> hotbar`, `drop`, `dropStack`, `swapHands` | 快捷栏、丢弃与换手 — Changes selected slots, drops items or swaps hands. <br> 选择快捷栏、丢弃物品或交换主副手。补全显示 `dropStack` 和 `continuous`。旧写法 `dropstack` 和 `continue` 仍可执行。<br> Suggestions use `dropStack` and `continuous`. Existing commands using `dropstack` or `continue` still work. | Hotbar 1–9, drop targets `all` / `mainhand` / `offhand` / 0–40 | Fabric Carpet |
| `/player <name> inventory` | 假人背包 — Opens the inventory. Whitelisted profiles are excluded from inventory access. <br> 打开假人背包。白名单档案的物品栏受保护。 | Command or right-click / 指令或右键 | 原创 / Original |
| `/player <name> look` and `turn` | 朝向与转身 — Sets an absolute look direction or relative turn. <br> 设置绝对视线方向或相对转身角度。 | Cardinal/vertical presets, rotation, position / 预设方向、角度或目标坐标 | Fabric Carpet |
| `/player <name> mount` and `dismount` | 乘骑与下车 — Mounts an eligible target or dismounts. <br> 乘骑符合条件的目标或下车。 | `mount [anything]`, `dismount` | Fabric Carpet |
| `/player <name> move` | 移动 — Sets movement or stops movement when the direction is omitted. <br> 设置移动方向，省略方向时停止移动。 | `forward`, `backward`, `left`, `right`, empty / 省略 | Fabric Carpet |
| `/player <name> refill` | 自动补货 — Refills a used-up hand stack from a matching item and component stack in the bot's inventory. <br> 手中一组用完后，从假人背包补入相同物品与组件的一组。 | `[true / false]` | 原创 / Original |
| `/player <name> sneak`, `unsneak`, `sprint`, `unsprint` | 潜行与疾跑 — Starts or ends sneaking and sprinting. <br> 开始或结束潜行、疾跑。 | On or off commands / 启停指令 | Fabric Carpet |
| `/player <name> spawn` | 生成假人 — Spawns a bot using the allowed profile and location. Operators can set game mode. <br> 按允许的账号和位置生成假人，管理员也可设置游戏模式。 | `[at <pos> [facing <rotation> [in <dimension>]]]` | Fabric Carpet |
| `/player <name> stop`, `kill`, `shadow` | 停止、下线与接管 — Stops actions, disconnects a bot, or hands your own character to a replacement bot. <br> 停止动作、让假人下线，或用假人接替自己的在线角色。 | — | Fabric Carpet |
| Scarpet and KubeJS 7+ | 假人脚本接口 — Scarpet can drive `/player`. KubeJS can spawn, move, time actions and disconnect bots from server scripts. <br> Scarpet 可调用 `/player`。KubeJS 可在服务端脚本中召唤、移动、安排动作和下线。 | `/script`, `CarpetBots`, ticks / 游戏刻 | Fabric Carpet |

[↑ Table of contents / 返回目录](#rules)

<a id="scarpet"></a>
### Scarpet events and shapes / Scarpet 事件与形状

Port coverage and deliberate exclusions are recorded in [the port status](docs/REMAINING.md).

移植覆盖范围与已确定舍弃的内容见[移植状态](docs/REMAINING.md)。
| 事件/API ID / Event or API ID | 介绍 / Description | 参数 / Arguments | 来源 / Source |
| --- | --- | --- | --- |
| `__on_chunk_generated`, `__on_chunk_loaded`, `__on_chunk_unloaded` | 区块生命周期 — Receives the world block coordinates of the chunk origin. Load callbacks run after the chunk has completed loading. <br> 参数为区块原点的世界方块坐标。加载回调在区块加载完成后运行。 | `(x, z)` | Fabric Carpet |
| `__on_explosion`, `__on_explosion_outcome`, `__on_lightning` | 爆炸与闪电事件 — Explosion callbacks receive the native explosion and its post-protection outcome; lightning covers natural thunderstorm strikes. <br> 爆炸回调使用原版爆炸流程并反映地形保护后的结果；闪电回调覆盖雷暴中的自然落雷。 | — | Fabric Carpet |
| `__on_player_rides`, `__on_player_collides_with_entity` | 载具输入与实体接触 — Reports riding controls and the vanilla player touch event. <br> 监听载具控制输入和原版玩家接触实体事件。 | — | Fabric Carpet |
| `__on_player_takes_damage`, `__on_player_deals_damage`, `entity_event` | 玩家与实体伤害事件 — Player damage callbacks receive the damage before armor and may return `'cancel'`. Attach entity callbacks with `entity_event`. <br> 玩家伤害事件收到护甲减伤前的数值，可返回 `'cancel'`。可用 `entity_event` 监听单个实体的受伤和死亡。 | `on_damaged`, `on_death` | Fabric Carpet |
| `draw_shape` | Scarpet 客户端形状 — A client with NeoForge Carpet renders temporary shapes in the world. Clients without shape support see vanilla particles for supported shapes. <br> 安装 NeoForge Carpet 的客户端在世界中渲染临时形状。未安装的客户端用原版粒子显示适用的形状。 | `line`, `box`, `sphere`, `cylinder`, `polygon`, `label`, `block`, `item` | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

## Vanilla and general rules / 原版与通用规则

<a id="rules-admin"></a>
### Administration, scripting and diagnostics / 管理、脚本与诊断

The default is shown in parentheses. Permission rules accept `true`, `false`, `ops` or levels `0`–`4`; `ops` means permission level 2 or higher. Rule values are stored in `neoforge_carpet-server.toml` in the server config or the world's `serverconfig/`; the config's `locked` flag blocks changes.

On startup, Carpet updates legacy `op` values to `ops` for `fakePlayerJoinTeams`, `coeLocate` and `cdgOilLocate` in the active server configuration. The required permission level stays at 2.

括号内为默认值。权限规则接受 `true`、`false`、`ops` 或 `0`–`4`，其中 `ops` 对应权限等级 2 及以上。规则保存在服务端配置或世界 `serverconfig/` 下的 `neoforge_carpet-server.toml`；配置中的 `locked` 会锁定修改。

启动时，Carpet 会在当前生效的配置中将 `fakePlayerJoinTeams`、`coeLocate` 和 `cdgOilLocate` 的旧值 `op` 更新为 `ops`，权限要求仍为 2 级。

| 规则 ID / Rule ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `allowSpectator` | 旁观命令权限 — Permission for `/spectator start` and `/spectator stop`. The saved position, dimension and game mode are restored silently. <br> `/spectator start` 与 `/spectator stop` 的权限。stop 静默恢复坐标、维度和模式。 | `true` / `ops` / `4` / `3` / `2` / `1` (`ops`) | 原创 / Original |
| `announceSettingChanges` | 规则修改通报 — Broadcasts successful `/carpet` rule changes. `true` sends to every player, `ops` to permission level 1 or higher, and `false` disables announcements. <br> 广播成功的 `/carpet` 规则修改。`true` 全服可见，`ops` 权限等级 1 及以上，`false` 关闭。 | `true` / `ops` / `false` (`false`) | 原创 / Original |
| `carpetCommandPermissionLevel` | 规则修改权限 — Controls who may change Carpet rules. <br> 控制谁可以修改 Carpet 规则。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `commandDistance` | 距离指令权限 — Controls access to the distance command. <br> 控制使用距离指令的权限。 | Permission / 权限 (`true`) | Fabric Carpet |
| `commandDraw` | 绘制权限 — Controls operator access to `/draw`. <br> 控制管理员使用绘制指令的权限。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `commandInfo` | 方块查询权限 — Controls access to the block information command. <br> 控制使用方块信息指令的权限。 | Permission / 权限 (`true`) | Fabric Carpet |
| `commandItemCleanup`, `commandExperienceCleanup` | 清理权限 — Sets access to `/cleanup` and `/xpcleanup`; default `ops`. <br> 分别设置 `/cleanup` 和 `/xpcleanup` 的权限，默认 `ops`。 | `true`, `1`–`4`, `ops` (`ops`) | 原创 / Original |
| `commandLifeTime` | 寿命报告权限 — Controls access to `/lifetime` reports and the Lifetime HUD. Operators control the session. <br> 控制寿命报告和 HUD 的查看权限，管理员负责启停追踪。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `commandLog` | 日志订阅权限 — Controls access to log subscriptions. <br> 控制订阅实时日志的权限。 | Permission / 权限 (`true`) | Fabric Carpet |
| `commandPerimeterInfo` | 边界扫描权限 — Controls access to `/perimeterinfo` spawn-candidate scans. <br> 控制使用 `/perimeterinfo` 扫描刷怪候选点的权限。 | Permission / 权限 (`true`) | Fabric Carpet |
| `commandProfile` | Minimum level for `/profile`, including `health`, `entities`, `blockEntities` and Create CIR Addition's `create` and `create chunkloads`. Existing `true` settings stay public. Legacy `0` becomes `true` and `false` becomes `4`. <br> 设置 `/profile` 的最低权限，涵盖耗时报告和 Create CIR Addition 的机械动力采样、强加载查询。默认 1 级，`ops` 为 2 级。已保存的 `true` 保持公开，旧值 `0` 迁移为 `true`，`false` 迁移为 `4`。 | `true` / `ops` / `1` / `2` / `3` / `4` (`1`) | Fabric Carpet |
| `commandScript` | 脚本指令权限 — Controls access to the Scarpet command. <br> 控制使用 Scarpet 指令的权限。 | Permission / 权限 (`true`) | Fabric Carpet |
| `commandScriptACE` | 执行 Scarpet 代码的权限 — Controls arbitrary Scarpet evaluation and app loading. <br> 控制执行任意 Scarpet 代码和加载应用的权限。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `commandSpawn` | 刷怪查询权限 — Controls access to the read-only spawn queries. <br> 控制使用只读刷怪查询指令的权限。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `commandStopsound` | 停止声音权限 — Controls direct `/stopsound` execution. The `self` setting is subject to the vanilla level-2 parsing requirement. <br> 控制直接执行 `/stopsound` 的权限，`self` 模式受原版 2 级解析门槛限制。 | `self`, `true`, `ops`, `1`–`4` (`self`) | 原创 / Original |
| `commandLocate` | 原版 locate 指令权限 — Sets the minimum permission for vanilla `/locate` (structure, biome and poi). `true` allows everyone, and `ops` requires level 2. <br> 设置原版 `/locate`（结构、生物群系、兴趣点）的最低权限。`true` 允许所有玩家使用，`ops` 需要 2 级权限。 | `true` / `ops` / `4` / `3` / `2` / `1` (`ops`) | 原创 / Original |
| `commandTick` | 原版 tick 指令权限 — Sets the minimum permission level for vanilla `/tick`. `true` allows all players and `ops` requires level 2. <br> 设置原版 `/tick` 的最低权限。`true` 允许所有玩家使用，`ops` 需要 2 级权限。 | `true` / `ops` / `1` / `2` / `3` / `4` (`2`) | Fabric Carpet |
| `commandTp`, `commandTellraw`, `commandTitle`, `commandSay`, `commandPlaysound` | 原版指令执行检查 — Sets the execution permission for the corresponding direct command. Vanilla command parsing requires level 2. <br> 设置对应直接指令的执行权限。原版指令解析要求 2 级权限。 | `true`, `ops`, `1`–`4` (`2`) | 原创 / Original |
| `commandTrackAI` | AI 追踪权限 — Controls access to `/track` mob AI inspection. <br> 控制使用 `/track` 查看生物 AI 的权限。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `customMOTD` | 自定义服务器简介 — Sets the message shown in the multiplayer server list. <br> 设置多人服务器列表显示的简介。 | Text / 文本 (`_`) | Fabric Carpet |
| `defaultLoggers` | 默认日志订阅 — Subscribes first-time players to the selected logger list. <br> 为首次加入的玩家订阅指定日志器。 | Logger list or `none` / 日志器列表或 `none` (`none`) | Fabric Carpet |
| `forceloadLimit` | 强制加载区域上限 — Sets the maximum chunk count used by a forceload area command. <br> 设置单次强制加载区域指令可覆盖的区块上限。 | Integer / 整数 1–65536 (`256`) | Fabric Carpet |
| `language` | 服务端默认语言 — Sets the default localized text language for players without an explicit language choice. <br> 设置尚未手动选定语言的玩家所用的默认文案语言。 | `auto` / `en_us` / `zh_cn` / `zh_tw` (`auto`) | Fabric Carpet |
| `lifeTimeTrackerConsidersMobcap` | 寿命追踪按刷怪上限筛选 — Tracks mobs that count toward the vanilla mob cap when enabled. <br> 开启后只观测计入原版刷怪上限的生物。 | `true` / `false` (`false`) | Carpet TIS Addition |
| `perfPermissionLevel` | 原版性能记录权限 — Sets the minimum permission level for the vanilla perf command. <br> 设置使用原版性能记录指令的最低权限等级。 | Integer / 整数 0–4 (`4`) | Fabric Carpet |
| `pingPlayerListLimit` | 服务器列表玩家样本上限 — Sets how many player names the server status can show. <br> 设置服务器状态可显示的玩家名数量。 | Integer / 整数 0–1000 (`12`) | Fabric Carpet |
| `scriptsAppStore` | Scarpet 应用仓库 — Sets the repository used for Scarpet app downloads. <br> 设置 Scarpet 下载应用所用的仓库。 | Repository path or `none` / 仓库路径或 `none` (`gnembon/scarpet/contents/programs`) | Fabric Carpet |
| `scriptsAutoload` | 自动加载脚本 — Loads persistent Scarpet apps from the world scripts folder. <br> 从世界的 scripts 文件夹自动加载常驻 Scarpet 应用。 | `true` / `false` (`true`) | Fabric Carpet |
| `scriptsDebugging` | 脚本调试输出 — Prints Scarpet debugging messages in the server log. <br> 把 Scarpet 调试信息输出到服务端日志。 | `true` / `false` (`false`) | Fabric Carpet |
| `scriptsOptimization` | 脚本表达式优化 — Enables Scarpet expression optimizations. <br> 启用 Scarpet 表达式优化。 | `true` / `false` (`true`) | Fabric Carpet |
| `simulationDistance` | 服务器模拟距离 — Overrides simulation distance in chunks. Zero uses the server default. <br> 按区块设置服务器模拟距离，0 沿用服务器默认值。 | Integer / 整数 0–32 (`0`) | Fabric Carpet |
| `viewDistance` | 服务器视距 — Overrides the server view distance in chunks. Zero uses the server default. <br> 按区块设置服务器视距，0 沿用服务器默认值。 | Integer / 整数 0–32 (`0`) | Fabric Carpet |

[↑ Table of contents / 返回目录](#rules)

<a id="fake-player-rules"></a>
### Fake player rules / 假人规则

Use `/carpet list bot` for bot actions and `/carpet list fakePlayer` to search by name. After spawning a bot, use its full name including the configured prefix and suffix.

用 `/carpet list bot` 查询假人动作规则，或用 `/carpet list fakePlayer` 按名称搜索。生成假人后，请使用带有配置前后缀的完整名称。

The source column identifies the upstream rule or its closest documented equivalent. The [0.2.2alpha implementation](CHANGELOG.md#022alpha-2026-12-04) also followed [SiliconeDolls](https://github.com/Anvil-Dev/SiliconeDolls) for bot management, inventory access and automation.

来源列标注上游规则或与之对应的公开实现。假人管理、背包交互与自动化在 [0.2.2alpha](CHANGELOG.md#022alpha-2026-12-04) 中也参考了 [SiliconeDolls](https://github.com/Anvil-Dev/SiliconeDolls)。

[Fabric Carpet](https://github.com/gnembon/fabric-carpet/blob/1.4.147/src/main/java/carpet/CarpetSettings.java#L568-L575) · [GugleCarpetAddition](https://github.com/Gu-ZT/gugle-carpet-addition#openfakeplayerinventory) · [Carpet Org Addition](https://github.com/fcsailboat/Carpet-Org-Addition/blob/26.1/docs/rules.md#假玩家生成无击退fakeplayerspawnnoknockback) · [Carpet TIS Addition](https://carpet.tis.world/docs/rules#fakeplayernameprefix)

| 规则 ID / Rule ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `allowListingFakePlayers` | 在服务器列表显示假人 — Includes fake player names in the multiplayer server list's player sample. <br> 在多人服务器列表的玩家预览中显示假人。 | `true` / `false` (`false`) | Fabric Carpet |
| `allowSpawningCreativePlayers` | 召唤创造假人权限 — Sets the permission required for non-creative players to spawn creative-mode fake players. <br> 设置非创造玩家召唤创造模式假人的权限。 | `false` (default / 默认), `ops`, `1`–`4` | 原创 / Original |
| `allowSpawningOfflinePlayers` | 允许离线档案假人 — Allows an offline profile when a matching online account cannot be found. <br> 找不到匹配的正版账号时允许用离线档案生成假人。 | `true` / `false` (`true`) | Fabric Carpet |
| `allowSpawningWhitelistedPlayers` | 白名单假人召唤 — Extends Fabric Carpet’s whitelist check. When disabled, even operators cannot spawn whitelisted profiles. When enabled, spawning them requires permission level 2. Inventories stay protected. <br> 扩展 Fabric Carpet 的白名单检查。关闭时管理员也不能召唤白名单账号，开启后仍需 2 级权限，白名单账号的物品栏始终受保护。 | `true` / `false` (`false`) | 原创 / Original |
| `commandBot` | 假人管理权限 — Enables `/bot list`, `add`, `load`, `remove` and `/bot group` management. <br> 开放 `/bot list`、`add`、`load`、`remove` 和 `/bot group` 分组管理。 | Permission / 权限 (`ops`) | GugleCarpetAddition |
| `commandPlayer` | 假人指令权限 — Controls access to `/player`. This port also checks it when opening a fake player’s inventory. <br> 控制 `/player` 的使用权限。本移植版在打开假人背包时也会检查此权限。 | Permission / 权限 (`ops`) | Fabric Carpet |
| `fakePlayerAutoFish` | 假人自动钓鱼 — After the fake player casts a rod, a bite triggers reeling in and recasting. <br> 假人抛竿后，鱼咬钩会触发自动收竿和重新抛竿。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerAutoReplaceTool` | 假人自动更换工具 — Before scripted attack or use, swaps a hand item with 10 or fewer durability points for a healthier spare of the same item. <br> 攻击或使用前，将耐久不超过 10 的手持物品换成耐久充足的同种备用品。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerAutoReplenishment` | 假人自动补货 — Enables default replenishment from matching stacks. Individual `/player <name> refill` settings take precedence. <br> 默认从背包补入相同物品，单个假人的补货设置优先。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerAutoReplenishmentFromShulkerBox` | 从潜影盒自动补货 — Allows replenishment from shulker boxes carried by the bot when no matching loose stack is available. <br> 启用补货的假人可在背包中没有匹配散装物品时，从携带的潜影盒补货。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerClearInventory` | 生成假人时清空背包 — Keeps items, clears them on the first spawn without existing player data, or clears them on every spawn. Whitelisted profiles retain their items. <br> 可保留物品、仅在该世界没有玩家数据时首次清空，或每次生成都清空。白名单档案始终保留物品。 | `false` / `firstSpawn` / `true` (`firstSpawn`) | 原创 / Original |
| `fakePlayerNamePrefix` and `fakePlayerNameSuffix` | 假人名前后缀 — Adds missing affixes when using `/player <name> spawn`. Use the resulting name to control the bot. The KubeJS API accepts the exact name supplied by the script. <br> 通过指令生成假人时补齐前后缀，用生成后的完整名称控制假人。KubeJS 接口按脚本明确传入的名称生成。 | `#none` (default / 默认), e.g. / 如 `bot_`, `_fake` | Carpet TIS Addition |
| `fakePlayerReloadAction` | 恢复驻留假人动作 — Restores saved actions and movement when resident bots rejoin. <br> 恢复驻留假人的移动与进行中的动作。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerResident` | 假人驻留 — Restores eligible bots that were online at a normal server shutdown. Whitelisted profiles and shadows are excluded. <br> 正常关服后重新加载符合条件的在线假人。白名单档案与接管玩家保持受保护。 | `true` / `false` (`false`) | GugleCarpetAddition |
| `fakePlayerSpawnNoKnockback` | 生成时清除速度 — Resets velocity, fire and fall distance when the bot joins. <br> 假人进入世界后清除速度、着火和下落状态。 | `true` / `false` (`false`) | Carpet Org Addition |
| `openFakePlayerEnderChest` | 打开假人末影箱 — Sneak and right-click to open the bot's ender chest. The `ender_chest` mode requires an ender chest in either hand. <br> 潜行右键打开假人末影箱。`ender_chest` 模式要求主手或副手持有末影箱。 | `false`, `true`, `ender_chest` (`false`) | GugleCarpetAddition |
| `openFakePlayerInventory` | 打开假人背包 — Allows right-click and `/player <name> inventory`. Whitelisted accounts remain protected. <br> 允许右键或用指令打开假人背包，白名单账号继续受保护。 | `true` / `false` (`true`) | GugleCarpetAddition |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-survival"></a>
### Survival, redstone and world behavior / 生存、红石与世界行为

| 规则 ID / Rule ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `antiCheatDisabled` | 放宽原版移动与挖掘校验 — Relaxes server movement checks and extends mining reach. <br> 放宽服务端移动校验并扩大挖掘距离。 | `true` / `false` (`false`) | Fabric Carpet |
| `bossMoreExperience` | Multiply boss XP, including each Ender Dragon payout. Configure `bossMods` and `entityIds` in `config/neoforge_carpet-boss-experience.toml`. Defaults cover vanilla, Cataclysm, Twilight Forest and The Aether II. <br> 首领经验倍率，末影龙按每批掉落分别计算。独立配置文件的 `bossMods` 默认包含 `minecraft`、`cataclysm`、`twilightforest`、`aether_ii`。原版匹配凋灵和末影龙，模组按 `c:bosses` 标签或 `ServerBossEvent` 字段识别首领。可在 `entityIds` 单独指定实体，如 `examplemod:guardian`。 | `false` / `2x` / `4x` / `8x` / `16x` (`false`) | 原创 / Original |
| `carpets` | 彩色地毯快捷操作 — Allows non-operators to use colored carpet shortcuts. <br> 允许非管理员使用彩色地毯快捷操作。 | `true` / `false` (`false`) | Fabric Carpet |
| `chainStone` | 锁链粘连 — Lets pistons move blocks linked by chains. `stick_to_all` extends the attachment to blocks on the chain's ends. <br> 让活塞移动锁链连在一起的方块，`stick_to_all` 扩展至锁链两端的其他方块。 | `true` / `false` / `stick_to_all` (`false`) | Fabric Carpet |
| `compressedBucket` | 空桶 64 堆叠 — Raises the empty bucket limit in ordinary inventory slots to 64. <br> 空桶在普通物品槽内可堆叠至 64。 | `true` / `false` (`false`) | Fabric Carpet |
| `compressedEggs` | 鸡蛋 64 堆叠 — Raises the egg limit in ordinary inventory slots to 64. <br> 鸡蛋在普通物品槽内可堆叠至 64。 | `true` / `false` (`false`) | Fabric Carpet |
| `compressedPearl` | 末影珍珠 64 堆叠 — Raises the ender pearl limit in ordinary inventory slots to 64. <br> 末影珍珠在普通物品槽内可堆叠至 64。 | `true` / `false` (`false`) | Fabric Carpet |
| `creativePlayersLoadChunks` | 创造玩家加载区块 — Controls whether creative players load chunks. <br> 控制创造模式玩家是否加载区块。 | `true` / `false` (`true`) | Fabric Carpet |
| `ctrlQCraftingFix` | Ctrl+Q 扔出整组合成结果 — Makes Ctrl+Q drop the full stack from the crafting result slot. <br> 在合成结果槽按 Ctrl+Q 时丢弃整组产物。 | `true` / `false` (`false`) | Fabric Carpet |
| `desertShrubs` | 干旱树苗变枯灌木 — Turns saplings into dead bushes in hot, dry conditions. <br> 让炎热干燥处的树苗变为枯灌木。 | `true` / `false` (`false`) | Fabric Carpet |
| `disablePVP` | 禁止 PvP — Disables vanilla PvP immediately. Dedicated servers save `pvp=false` and restore the previous setting when the rule is turned off. <br> 立即关闭原版 PvP。专用服写入 `pvp=false`，关闭规则时恢复原来的设置。 | `true` / `false` (`false`) | 原创 / Original |
| `perimeterSpawnOptimization` | 空置域判定 — Works in all dimensions. All surface columns must be below Y=30. Any usable spawning floor with zero block light at foot level, on the surface or in a cavity, keeps normal rates. Player mining or placement, removal of a light source, or damage to a tracked spawn-proof surface restores normal rates. Automatic modded hostiles are blocked, with spawners, eggs and commands exempt. Successful retries and unrelated machine edits keep the interval. Each dimension caches up to 8,192 unloaded chunks per session. Evicted chunks return to normal rates until they qualify again. <br> 所有维度均可生效。全部地表低于 Y=30 后，检查地表与地下空腔。任一可刷怪落脚点的方块光为 0，就保留正常频率。玩家挖放方块、拆除光源或破坏防刷地表时解除降频。靠照明防刷的列不监测普通地表变化。暂停模组敌对生物自动生成，保留刷怪笼、刷怪蛋和指令。重试成功或机器改动普通内部方块不解除降频。同次开服期间，每个维度最多保留 8192 个已卸载区块的优化状态。被淘汰的区块在重新通过检查前按正常频率刷怪。 | `true` / `false` (`false`) | 原创 / Original |
| `adjacentChunkOptimization` | 优化相邻区块 — Overworld only. Requires `perimeterSpawnOptimization`. Two or more edge-connected optimized chunks reduce natural attempts to one in five per category in the surrounding one-chunk ring, including corners. Roofed spawn platforms, portals, spawners, iron and snow golems, Guard Villagers and structure references keep full rates. The ring cannot spread further. <br> 仅主世界生效。开启空置域判定后，至少两个共边的完整优化区块让外围一圈（含斜角）按生物类别每 5 次自然刷怪尝试放行 1 次。遮光刷怪平台、传送门、刷怪笼、铁傀儡、雪傀儡、警卫村民和结构区块保持原频率。外围不会继续扩散。 | `true` / `false` (`false`) | 原创 / Original |
| `noSpawningWhileMovingFast` | 高速移动时不刷怪 — At 30 blocks/s or faster, pause the player’s natural spawn attempts even over mountains. Slower travel at Y≥180 qualifies while gliding, riding Sable structures or flying in creative only if the spawn area has no terrain above Y=120. Other eligible players still trigger spawns. <br> 每刻移动至少 1.5 格（20 TPS 时每秒 30 格），包括贴地和山区移动，暂停该玩家触发的自然刷怪。低于此速度时，仅在 Y≥180 滑翔、搭乘 Sable 物理结构或创造飞行且刷怪范围内没有 Y>120 的地形时暂停。其他正常玩家覆盖的区块保持刷怪。 | `true` / `false` (`false`) | 原创 / Original |
| `entityHeightGuard` | 强制传送与强制抹除 — Above Y=10,000,000, teleport to Y=9,990,000 at the same X/Z. Below Y=-2,000, discard nonliving entities and deal lethal void damage (`minecraft:out_of_world`) to living entities, including players. Retry every 20 ticks while alive and below the cutoff. <br> 高于 Y=10,000,000 时传送至 Y=9,990,000，横向坐标不变。低于 Y=-2,000 时直接移除非生物实体，对生物（含玩家）立即施加致命虚空伤害（`outOfWorld`），若仍存活且未脱离范围，每 20 游戏刻重试。 | `true` / `false` (`false`) | 原创 / Original |
| `projectileLifetimeLimit` | 高速实体存活时间限制 — Limits gravity-free projectiles. Bubble columns pause the timer. Exempts rounds that load chunks and shots from chunk-loading entities, contraptions and physics structures. <br> 限制无重力弹体累计飞行时间，气泡柱内暂停。普通箭矢、三叉戟、末影珍珠不受影响。豁免自行加载区块的弹体及区块加载实体、动态结构和物理结构发射的弹药。自定义弹体或发射实体可加入 `#neoforge_carpet:projectile_lifetime_exempt`。 | `infinite` / `30s` / `60s` / `120s` (`infinite`) | 原创 / Original |
| `passiveMobOptimization` | 被动生物极限优化 — Idle passive mobs use one AI tick in five outside the 3×3 chunk area around real players. Targets and damage wake them. A trader party gets one 30-second approach. Quiet villagers visit known workstations, meeting points and beds, with restock attempts at 2500, 5500 and 8500. <br> 周围九区块无真人且无交互目标时，被动生物 AI 降频 80%。发现目标或受伤时唤醒。行商及羊驼只在生成时追踪一次，最长 30 秒。村民按作息前往已绑定的工作站、集合点和床，每天第 2500、5500、8500 刻在有效工作站旁尝试补货。 | `true` / `false` (`false`) | 原创 / Original |
| `hostileMobOptimization` | 敌对生物极限优化 — After the first 100 ticks, idle hostiles beyond 64 blocks and their follow range pause AI. Players, attack or interaction targets and combat damage wake them. Bosses, wardens and active raiders keep their AI. <br> 前 100 刻正常索敌，此后玩家在 64 格和索敌范围外时，空闲怪物暂停 AI。玩家靠近、出现敌对或交互目标、遭到攻击时唤醒，单纯环境伤害不唤醒。首领、监守者与袭击中的怪物保留原有 AI。 | `true` / `false` (`false`) | 原创 / Original |
| `fastSpawner` | 快速刷怪笼 — Active vanilla spawner blocks count down by 1, 2 or 4 ticks per tick. Spawn count, player range and nearby mob limits stay unchanged. <br> 普通刷怪笼激活时加快冷却倒计时，保留每次生成数量、玩家距离和附近生物上限。试炼刷怪笼和刷怪笼矿车不受影响。 | `false` / `2x` / `4x` (`false`) | 原创 / Original |
| `fastRedstoneDust` | 快速红石粉 — Uses Carpet’s breadth-first dust updates outside Sable structures. The update order can affect circuits that depend on exact vanilla timing. <br> 在 Sable 物理结构外使用 Carpet 的广度优先红石粉更新。依赖原版更新顺序的电路可能表现不同。 | `true` / `false` (`false`) | Fabric Carpet |
| `fillLimit` | /fill 单次修改上限 — Maximum blocks a single `/fill` may change. <br> 单次 `/fill` 指令可修改的方块上限。 | `1`–`1000000` (`32768`) | Fabric Carpet |
| `fillUpdates` | 批量放置方块更新 — Controls neighbor updates for fill, clone, setblock and structure placement. <br> 控制 fill、clone、setblock 和结构放置引起的邻居更新。 | `true` / `false` (`true`) | Fabric Carpet |
| `flippinCactus` | 仙人掌翻转方块 — Uses a cactus to rotate blocks or reverse placement orientation. <br> 用仙人掌旋转方块或反转放置朝向。 | `true` / `false` (`false`) | Fabric Carpet |
| `hopperCounters` | 漏斗计数 — Counts and consumes items sent from hoppers into vanilla wool. <br> 消耗并计数漏斗送入原版羊毛的物品。 | `true` / `false` (`false`) | Fabric Carpet |
| `huskSpawningInTemples` | 沙漠神殿生成尸壳 — Uses husks for hostile spawning in desert temples. <br> 让沙漠神殿的敌对生物生成使用尸壳。 | `true` / `false` (`false`) | Fabric Carpet |
| `interactionUpdates` | 交互放置邻居更新 — Controls neighbor updates from ordinary block placement. Placement on Sable structures keeps its updates. <br> 控制普通世界放置方块时是否更新邻居。Sable 结构上的放置照常更新。 | `true` / `false` (`true`) | Fabric Carpet |
| `ironGolemRageDamage` | 铁傀儡受伤加攻 — Every 20 health actually lost to entity attacks grants +2.5 attack damage, capped at +10; healing does not reset. <br> 铁傀儡每因实体攻击实际失去 20 点生命值，攻击力 +2.5，最多 +10；治疗不重置。 | `true` / `false` (`false`) | 原创 / Original |
| `ironGolemRandomArmor` | 铁傀儡随机护甲 — Newly spawned iron golems get 8-20 armor. <br> 新生成的铁傀儡获得 8-20 点随机护甲。 | `true` / `false` (`false`) | 原创 / Original |
| `lagFreeSpawning` | 自然刷怪优化 — Reuses the biome once when validating the same spawn candidate and skips redundant collision scans in clear spaces. Keeps NeoForge spawn events, mob caps and entity collisions. <br> 同一次自然刷怪尝试在校验同一位置时复用一次群系结果。跳过已确认安全的空间扫描，保留 NeoForge 刷怪事件、刷怪上限和实体碰撞。 | `true` / `false` (`false`) | Fabric Carpet |
| `lightningKillsDropsFix` | 闪电击杀掉落物保护 — Keeps lightning from destroying the drops of entities it kills. <br> 保护被闪电击杀实体的掉落物。 | `true` / `false` (`false`) | Fabric Carpet |
| `limitedPVPDamage` | PvP 最终伤害上限 — Caps health damage dealt by one player to another after reductions and absorption. Values are health points. <br> 在减伤与吸收生命值结算后限制玩家之间的单次伤害，单位为生命值。 | `false`, `300`, `200`, `150`, `100`, `80`, `60`, `40` (`false`) | 原创 / Original |
| `liquidDamageDisabled` | 阻止液体冲毁方块 — Prevents flowing liquids from breaking blocks. <br> 阻止流动液体冲毁方块。 | `true` / `false` (`false`) | Fabric Carpet |
| `maxEntityCollisions` | 实体碰撞上限 — Caps processed collisions. Zero leaves the limit open. <br> 限制处理的实体碰撞数，0 表示不限。 | Integer / 整数 0–1024 (`0`) | Fabric Carpet |
| `missingTools` | 镐加速破坏玻璃 — Lets pickaxes break glass faster. <br> 用镐更快地破坏玻璃。 | `true` / `false` (`false`) | Fabric Carpet |
| `mobSpawnNetheriteGear` | 禁止生物生成时穿戴下界合金 — Newly spawned mobs have netherite equipment replaced with diamond equivalents; exceptNether allows it only in the Nether. <br> 新生成生物的下界合金装备替换为钻石装备；exceptNether 仅下界放行。 | `false` / `exceptNether` / `true` (`false`) | 原创 / Original |
| `moreBlueSkulls` | 提高凋灵蓝头概率 — Raises the wither's blue skull chance for testing. <br> 提高凋灵发射蓝色头颅的概率，便于测试。 | `true` / `false` (`false`) | Fabric Carpet |
| `moreLightning` | 雷暴闪电增频 — During thunderstorms, each ticking chunk within two chunks of a real, non-spectating player rolls for natural lightning at ten times the usual rate. Vanilla targeting applies unless `thunderstormCreeperLightning` redirects a strike. <br> 雷暴期间，每名非旁观真人玩家周围 5×5 区块范围内，参与刻更新的区块以十倍频率尝试生成自然闪电。落点可以受 `thunderstormCreeperLightning` 影响。 | `true` / `false` (`false`) | 原创 / Original |
| `movableAmethyst` | 活塞推动水晶母岩 — Lets pistons move eligible blocks in `#neoforge_carpet:budding_blocks`, including vanilla budding amethyst and the common `#c:budding_blocks` tag used by AE2, AE2LT, ExtendedAE, ExtendedAE Plus, NeoEcoAE and Applied Generators. <br> 允许活塞推动 `#neoforge_carpet:budding_blocks` 中符合条件的方块，包含原版紫水晶母岩及 AE2、AE2LT、ExtendedAE、ExtendedAE Plus、NeoEcoAE、应用发电机使用的共享标签 `#c:budding_blocks`。 | `true` / `false` (`false`) | Fabric Carpet |
| `movableBlockEntities` | 活塞移动方块实体 — Moves eligible vanilla and supported modded block entities with their saved data in regular world chunks. Includes Create item vaults and chest or barrel variants built on their vanilla classes. <br> 在普通区块内移动符合条件的原版及已适配的模组方块实体并保留存档数据，包括 Create 物品保险库和复用原版实现的箱桶变种。 | `true` / `false` (`false`) | Fabric Carpet |
| `movableShulkerBox` | 活塞移动潜影盒 — Independently allows pistons to push and sticky pistons to pull shulker boxes with their contents. <br> 独立启用潜影盒移动，活塞推动和黏性活塞拉回时会一起保留内容物。 | `true` / `false` (`false`) | 原创 / Original |
| `oreDropLimit` | 矿石掉落限制 — 玩家用精准采集挖掘矿石时，最多保留 1 个被挖掘的原矿方块，移除额外掉落的矿石方块。时运和无关物品不受影响。 <br> Silk Touch mining by a player keeps at most one block of the mined ore and removes bonus ore blocks. Fortune and unrelated drops are unaffected. | `true` / `false` (`true`) | 原创 / Original |
| `persistentParrots` | 鹦鹉停留肩上 — Keeps shoulder parrots in place until the player takes damage. <br> 让肩上的鹦鹉留到玩家受伤时才飞走。 | `true` / `false` (`false`) | Fabric Carpet |
| `piglinsSpawningInBastions` | 堡垒遗迹重新生成猪灵 — Allows piglins, brutes and some hoglins to respawn in bastion remnants. <br> 允许堡垒遗迹重新生成猪灵、猪灵蛮兵和少量疣猪兽。 | `true` / `false` (`false`) | Fabric Carpet |
| `placementRotationFix` | 方块放置朝向修复 — Corrects placement rotation during rapid player turns. <br> 修正玩家快速转身时的方块放置朝向。 | `true` / `false` (`false`) | Fabric Carpet |
| `preventLootOverflow` | 阻止战利品爆箱 — Caps discs/books, modded namespace slots, Apotheosis gems, vanilla equipment and guaranteed loot priority. All trimming is synchronous before the chest screen packet, so the chest still opens immediately. <br> 限制唱片/附魔书、模组槽位、神化宝石、原版装备并保护必给战利品；全部在页面包发出前同步完成，宝箱仍瞬间打开。 | `true` / `false` (`false`) | 原创 / Original |
| `pushLimit` | 活塞推动数量上限 — Sets the number of blocks a piston can push. <br> 设置活塞一次可推动的方块数。 | Integer / 整数 1–1000 (`12`) | Fabric Carpet |
| `PVPcontrol` | PvP 管制 — Warns after three attacks against real survival players within five seconds. Another attack within five seconds of the warning disconnects the attacker. `ops` exempts operators. <br> 对生存模式真人玩家五秒内攻击三次后发出警告。警告后五秒内再攻击会被踢出。`ops` 豁免管理员。 | `false`, `ops`, `true` (`false`) | 原创 / Original |
| `quasiConnectivity` | 准连接检查范围 — Sets the quasi-connectivity check range. Zero disables it. <br> 设置准连接检查范围，0 表示关闭。 | Integer / 整数 0–1024 (`1`) | Fabric Carpet |
| `railPowerLimit` | 动力铁轨供电范围 — Sets how far powered rail activation propagates. <br> 设置动力铁轨的激活信号传播范围。 | Integer / 整数 1–256 (`9`) | Fabric Carpet |
| `renewableBlackstone` | 可再生黑石 — Lets basalt-style generators produce blackstone without soul soil. <br> 在下方无灵魂土时让玄武岩式生成器产出黑石。 | `true` / `false` (`false`) | Fabric Carpet |
| `renewableCoral` | 可再生珊瑚 — Allows coral growth with bone meal. `expanded` includes coral fans. <br> 允许用骨粉催生珊瑚，`expanded` 包含珊瑚扇。 | `false` / `true` / `expanded` (`false`) | Fabric Carpet |
| `renewableDeepslate` | 可再生深板岩 — Below Y=0 in the Overworld, stone generators produce deepslate and cobblestone generators produce cobbled deepslate. <br> 在主世界 Y=0 以下，刷石机生成深板岩，刷圆石机生成深板岩圆石。 | `true` / `false` (`false`) | Fabric Carpet |
| `renewableSponges` | 可再生海绵 — Turns guardians struck by lightning into elder guardians. <br> 让被闪电击中的守卫者变为远古守卫者。 | `true` / `false` (`false`) | Fabric Carpet |
| `rotatorBlock` | 发射器仙人掌旋转 — Uses a dispenser containing a cactus to rotate blocks in front of it. <br> 让装有仙人掌的发射器旋转前方方块。 | `true` / `false` (`false`) | Fabric Carpet |
| `sculkSensorRange` | 幽匿感测体范围 — Sets the sculk sensor vibration range. <br> 设置幽匿感测体的振动接收范围。 | Integer / 整数 1–32 (`8`) | Fabric Carpet |
| `shulkerSpawningInEndCities` | 末地城重新生成潜影贝 — Allows shulkers to respawn in End cities. <br> 允许末地城的潜影贝重新生成。 | `true` / `false` (`false`) | Fabric Carpet |
| `silverFishDropGravel` | 破壳蠹虫掉落沙砾 — Makes silverfish drop gravel when they emerge from infested blocks. <br> 蠹虫从被虫蚀方块钻出时掉落沙砾。 | `true` / `false` (`false`) | Fabric Carpet |
| `stackableShulkerBoxes` | 空潜影盒容器堆叠 — Raises the physical slot limit of empty vanilla shulker boxes. <br> 提高普通物品槽中原版空潜影盒的堆叠上限。 | `false`, `true` for 64, or an integer 2–64 / 整数 (`false`) | Fabric Carpet |
| `summonNaturalLightning` | 召唤自然效果的闪电 — Gives command-summoned lightning the side effects of natural lightning. <br> 让指令召唤的闪电具有自然闪电的附带效果。 | `true` / `false` (`false`) | Fabric Carpet |
| `thickFungusGrowth` | 粗壮下界菌 — Bone meal can grow fungi on a 3×3 base. `random` uses a 6% chance. <br> 用骨粉可将菌类催生成 3×3 底座，`random` 的概率为 6%。 | `false` / `random` / `all` (`false`) | Fabric Carpet |
| `thunderstormCreeperLightning` | 雷雨雷击苦力怕 — 玩家 64 格内的自然落雷有 30% 概率改为命中该玩家 16 格内头顶无遮挡的苦力怕。避雷针优先，指令召唤保留原坐标。 <br> Natural lightning within 64 blocks of a player has a 30% chance to target an exposed creeper within 16 blocks of that player. Lightning rods take priority. Summoned bolts keep their coordinates. | `true` / `false` (`false`) | 原创 / Original |
| `enderDragonMobDamage` | 允许其他生物伤害末影龙。闪电苦力怕直接炸死末影龙时可掉落龙首，遵循原版生物头颅掉落限制。<br> Mobs can damage the Ender Dragon. A charged creeper can drop a dragon head on a direct kill, subject to vanilla mob skull limits. | `true` / `false` (`false`) | 原创 / Original |
| `playerHeadDrop` | 玩家头颅掉落 — 每名被闪电苦力怕直接炸死的玩家掉落一个自己的头颅，不占用原版生物头颅掉落名额。<br> Each player killed directly by a charged creeper explosion drops their own head, independently of vanilla mob skull drops. | `true` / `false` (`false`) | 原创 / Original |
| `thunderstormCreeperSpawn` | 雷雨闪电苦力怕 — 雷雨天自然生成的苦力怕有 25% 概率带电。 <br> During thunderstorms, each naturally spawned creeper has a 25% chance to be charged. | `true` / `false` (`false`) | 原创 / Original |
| `tickSyncedWorldBorders` | 按游戏刻移动世界边界 — Makes world border movement advance with game time. <br> 让世界边界按游戏时间移动。 | `true` / `false` (`false`) | Fabric Carpet |
| `tripwireDupeReintroduced` | 恢复刷线机 — Restores shears disarming and supports two-hook, two-string water-driven farms. <br> 恢复剪刀剪线特性，支持双钩双线式水流刷线机。 | `true` / `false` (`true`) | Fabric Carpet |
| `updateSuppressionBlock` | 屏障方块更新抑制 — Limits the remaining neighbor updates when an activator rail above a barrier turns off in the ordinary world. <br> 普通世界的屏障上方激活铁轨断电时，限制剩余的邻居更新次数。 | Integer −1–10000 / 整数，default / 默认 `-1` | Fabric Carpet |
| `xpNoCooldown` | 移除经验拾取间隔 — Lets players absorb experience orbs without the pickup cooldown. <br> 拾取经验球无需等待冷却间隔。 | `true` / `false` (`false`) | Fabric Carpet |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-explosions"></a>
### Explosions, structure blocks and clients / 爆炸、结构方块与客户端

TNT logging and ray rules recognize the `#neoforge_carpet:primed_tnt` entity type tag and the primed block state in `#neoforge_carpet:tnt_blocks`. The block tag includes the shared `#c:tnts` and `#c:tnt` tags when present.

TNT 日志和射线规则识别 `#neoforge_carpet:primed_tnt` 实体类型标签，以及已点燃 TNT 的 `#neoforge_carpet:tnt_blocks` 方块标签。存在时会合并共享标签 `#c:tnts` 和 `#c:tnt`。

| 规则 ID / Rule ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `allowLimitedCreativeFly` | 受限创造飞行 — Enables `/creativefly`. Players confirm a position, fly only within a 3x3 chunk area, and require an operator to clear the position before resetting it. <br> 启用 `/creativefly`。玩家确认坐标后只能在 3x3 区块内飞行，重设前需要管理员清理。 | `true` / `false` (`false`) | 原创 / Original |
| `cleanLogs` | 减少音效日志噪音 — Suppresses the maximum sound pool size message on clients. <br> 抑制客户端音效池达到上限的日志。 | `true` / `false` (`false`) | Fabric Carpet |
| `creativeFlyDrag` | 创造飞行阻力 — Sets creative flight air drag on modded clients. <br> 设置安装本模组的客户端的创造飞行空气阻力。 | Decimal / 小数 0.0–1.0 (`0.09`) | Fabric Carpet |
| `creativeFlySpeed` | 创造飞行速度 — Sets the creative flight speed multiplier on modded clients. <br> 设置安装本模组的客户端的创造飞行速度倍率。 | Decimal / 小数 0.0–1024.0 (`1.0`) | Fabric Carpet |
| `creativeNoClip` | 创造飞行穿墙 — Lets creative players fly through blocks with NeoForge Carpet installed on both ends. <br> 双端安装本模组时，创造模式玩家可以在飞行中穿过方块。 | `true` / `false` (`false`) | Fabric Carpet |
| `creativeOpenContainerForcibly` | 创造玩家强行打开容器 — Lets creative players open obstructed chests, trapped chests, ender chests and shulker boxes. Server-side. <br> 仅服务端安装即可让创造玩家打开受遮挡的箱子、陷阱箱、末影箱和潜影盒。 | `true` / `false` (`false`) | Carpet TIS Addition |
| `explosionNoBlockDamage` | 爆炸保护方块 — Suppresses terrain damage from NeoForge detonation events, including TNT, creepers, ghast fireballs and AE2 Tiny TNT. The AE2LT integration protects terrain and keeps Overload TNT lightning. <br> 阻止 NeoForge 爆炸事件破坏地形，包括 TNT、苦力怕、恶魂火球和 AE2 迷你 TNT。AE2LT 联动保护地形并保留过载 TNT 的闪电。 | `true` / `false` (`false`) | 原创 / Original |
| `fogOff` | 下界与末地去雾 — Removes Nether and End fog on modded clients. <br> 为安装本模组的客户端移除下界和末地雾效。 | `true` / `false` (`false`) | Fabric Carpet |
| `hardcodeTNTangle` | 固定 TNT 初始角度 — Sets the horizontal priming angle. A value of −1 keeps random angles. <br> 设置 TNT 点燃后的水平运动角度，−1 沿用随机角度。 | Decimal / 小数 -1.0–360.0 (`-1.0`) | Fabric Carpet |
| `mergeTNT` | 合并静止 TNT — Merges matching primed vanilla TNT entities at rest. <br> 合并符合条件的静止原版点燃 TNT。 | `true` / `false` (`false`) | Fabric Carpet |
| `optimizedTNT` | TNT 爆炸优化 — Reuses block and fluid reads within each delayed TNT explosion that uses Minecraft's ray tracing. Preserves NeoForge explosion events. <br> 复用单次延时 TNT 爆炸射线的方块与流体读取，保留 NeoForge 爆炸事件。 | `true` / `false` (`false`) | Fabric Carpet |
| `smoothClientAnimations` | 平滑客户端动画 — Keeps client animations smooth at low server tick rates. <br> 服务端降刻时保持客户端动画平滑。 | `true` / `false` (`true`) | Fabric Carpet |
| `structureBlockIgnored` | 结构方块忽略的方块 — Sets the block ID that structure blocks ignore. <br> 设置结构方块忽略的方块 ID。 | Registered block ID / 已注册方块 ID (`minecraft:structure_void`) | Fabric Carpet |
| `structureBlockLimit` | 结构方块大小上限 — Sets the size limit per axis for structure blocks. <br> 设置结构方块单轴的大小上限。 | Integer / 整数 48–4096 (`48`) | Fabric Carpet |
| `structureBlockOutlineDistance` | 结构方块轮廓距离 — Sets the render distance of structure outlines on modded clients. <br> 设置安装本模组的客户端显示结构方块轮廓的距离。 | Integer / 整数 0–4096 (`96`) | Fabric Carpet |
| `tntDoNotUpdate` | 放置 TNT 时跳过立即点燃 — Prevents TNT from priming immediately when placed beside a power source. <br> 在红石电源旁放置 TNT 时避免立即点燃。 | `true` / `false` (`false`) | Fabric Carpet |
| `tntPrimerMomentumRemoved` | 移除 TNT 初始水平动量 — Removes random horizontal momentum from newly primed TNT. <br> 移除刚点燃的 TNT 的随机水平动量。 | `true` / `false` (`false`) | Fabric Carpet |
| `tntRandomRange` | 固定 TNT 爆炸射线强度 — With `optimizedTNT` enabled, sets the sample used for each ray. `-1` keeps vanilla randomness, and `0` to `1` span the vanilla range. AE2LT Overload TNT is excluded from both rules. <br> 开启 `optimizedTNT` 后固定每条射线的随机采样值。`-1` 保留原版随机，`0` 至 `1` 对应原版采样区间。两项规则均跳过 AE2LT 过载 TNT。 | `-1` or a nonnegative decimal / 或非负小数 (`-1`) | Fabric Carpet |
| `xpFromExplosions` | 爆炸破坏方块掉经验 — Allows eligible blocks broken by explosions to drop experience. <br> 让被爆炸破坏的方块按条件掉落经验。 | `true` / `false` (`false`) | Fabric Carpet |

[↑ Table of contents / 返回目录](#rules)

## Mod-specific rules and controls / 模组专属规则与控制

Append the listed path to `/carpet`. Short aliases work in commands, including `setDefault` and `removeDefault`. The two `commandDynamic` permissions share their values across Create and Sable. Existing TOML keys, Scarpet rule names and flat setting commands remain valid.

将表中路径接在 `/carpet` 后使用。下列简写同样适用于 `setDefault` 和 `removeDefault`。两项 `commandDynamic` 权限在 Create 与 Sable 间共用。已有 TOML 配置、Scarpet 规则名和旧版单段规则命令继续有效。

| Mod ID / 模组 ID | Alias / 简写 | Example / 示例 |
| --- | --- | --- |
| `apotheosis` | `apoth` | `/carpet apoth bossGuard true` |
| `createoreexcavation` | `coe` | `/carpet coe locate ops` |
| `createdieselgenerators` | `cdg` | `/carpet cdg distillationEfficiency 2x` |
| `create_enchantment_industry` | `cei` | `/carpet cei gemCutAllowance perfect` |
| `createaddition` | `cca` | `/carpet cca blazeExtinguishAfterSuperheat true` |
| `create_cir_addition` | `cir` | `/carpet cir cleanup 1` |

<a id="rules-apotheosis"></a>
### Apotheosis / 神化

Use `/carpet list apotheosis` to browse this category in game. Boss Guard and its reload command are available when Apotheosis is installed.

游戏内可用 `/carpet list apotheosis` 查看神化分类。安装神化后，Boss Guard 及其重载指令才会出现。

[`oreDropLimit` and `preventLootOverflow` / 精准采集和战利品限制](#rules-survival)

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `apotheosis bossDungeonDisabled` | 禁止神化 Boss 地牢 — Disables the whole Apotheosis boss dungeon feature, including terrain, chests and the one-time boss spawner. <br> 完全禁止神化 Boss 地牢生成，包括地形、箱子和一次性 Boss 生成器。 | `true` / `false` (`false`) | 原创 / Original |
| `apotheosis bossSpawnerBreakable` | 神化 Boss 生成器可破坏 — Boss spawner has obsidian hardness (50) and no drops. <br> 神化 Boss 生成器按黑曜石硬度（50）可破坏，破坏后无掉落。 | `true` / `false` (`false`) | 原创 / Original |
| `apotheosis bossGuard` | BOSS 防护 — Adds CIR damage caps, berserk phases and execution protection. With no target, bosses can die in one hit from environmental damage such as unowned TNT, beds and respawn anchors. Player-primed TNT and attacks from living entities remain guarded. Arrows fired by players deal their full normal damage to a full-health Ender Dragon. A single subtitle shows the boss name and actual healing at half health to players within 64 blocks, or everyone in the End for the Ender Dragon. Standard server particles and titles work without a client-side Carpet install. With Cataclysm, enabling the rule saves and hot-reloads the boss damage and DPS caps at 3× the mod defaults and the range at 2×, within Cataclysm's allowed values. Disabling the rule or stopping the server restores the settings it took over. <br> 启用 CIR 首领伤害上限、狂暴与处决防护。未索敌时，无生物归属的伤害（含无主 TNT、床和重生锚爆炸）可直接致死。玩家点燃的 TNT 和其他生物攻击仍受防护。满血末影龙受到玩家箭矢攻击时，该箭按正常伤害完整结算。半血时仅用副标题向 64 格内玩家提示首领名称和实际回复量，末影龙则通知末地全体玩家。原版服务端粒子和标题支持没装 Carpet 的客户端。安装灾变时，启用会保存并热重载 BOSS 限制，单次伤害和 DPS 上限为灾变默认值的 3 倍，距离为 2 倍，数值受灾变配置范围约束。关闭规则或停止服务器后恢复接管前的设置。 | `true` / `false` (`false`) | Create CIR Addition |
| `apotheosis invaderCataclysmDisabled` | 禁止灾变入侵者 — Prevents Cataclysm mobs from being chosen as invaders; other invaders remain. Requires Apotheosis + Cataclysm. <br> 禁止选择灾变生物作为入侵者；其他入侵者保留。需要神化+灾变。 | `true` / `false` (`false`) | 原创 / Original |
| `apotheosis invaderExtraMaterial` | 神化入侵者额外材料 — Apotheosis invaders drop 2-4 rarity materials directly; Looting/criticals do not apply, Luck only biases toward 4. <br> 神化入侵者额外掉落 2-4 个对应等级珍宝材料；不吃抢夺/暴击，幸运只偏向 4 个。 | `true` / `false` (`false`) | 原创 / Original |
| `apotheosis invaderNoModArmor` | 禁止模组护甲 — Replaces modded invader armor with vanilla gear scaled by LootRarity (iron..netherite). false/true/JSON namespace array; true exempts apotheosis and #curios:curio. <br> 将入侵者模组护甲替换为按稀有度缩放的原版护甲（铁到下界合金）。false/true/JSON 命名空间数组。 | `false` / `true` / `["namespace"]` | 原创 / Original |
| `apotheosis invaderNoModWeapon` | 禁止模组武器 — Replaces modded invader weapons with vanilla gear scaled by LootRarity (iron..netherite). false/true/JSON namespace array; true exempts apotheosis and #curios:curio. <br> 将入侵者模组武器替换为按稀有度缩放的原版武器（铁到下界合金）。false/true/JSON 命名空间数组。 | `false` / `true` / `["namespace"]` | 原创 / Original |
| `apotheosis invaderSpawnDisabled` | 禁止神化入侵者 — Prevents all Apotheosis invader spawns. <br> 禁止神化入侵者生成。 | `true` / `false` (`false`) | 原创 / Original |
| `apotheosis invaderSpawnInModdedDimensions` | 模组维度入侵者生成 — `false` blocks invaders outside Minecraft dimensions. `default` follows Apotheosis. `true` allows only modded dimensions listed in `neoforge_carpet-dimensions.toml`. <br> `false` 禁止神化入侵者在模组维度生成。`default` 沿用神化规则。`true` 只允许清单中的模组维度。若要添加其他维度，请编辑 `neoforge_carpet-dimensions.toml`。原版维度不受影响。 | `false` / `default` / `true` (`default`) | 原创 / Original |
| `apotheosis invaderSpawnNearHavenDisabled` | 居所玩家附近禁刷 — Prevents invader spawns within 64 blocks of a player with Haven. Choose `overworld` for the Overworld, `true` for all dimensions, or `false` to disable. <br> 半径 64 格内有居所（Haven）玩家时阻止神化入侵者生成。`false` 关闭；`overworld` 仅主世界；`true` 所有维度。 | `false` / `overworld` / `true` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-ae2"></a>
### Applied Energistics 2 / 应用能源 2（AE2）

| 子指令 / Subcommand | 介绍 / Description | 可选参数 / Optional arguments | 权限 / Permission |
| --- | --- | --- | --- |
| `ae2 spatialAnchorLazyMobs` | Only chunks held exclusively by AE2 spatial anchors stop natural spawning and pause hostile and neutral mob AI. Damage wakes that mob for the current period of anchor-only loading. Players, Carpet fake players and other loaders such as Create Power Loader restore normal behavior. The usual AI exemptions for bosses, protected structure mobs, wardens, active raiders and mounts carrying passengers still apply. Spawners, eggs and commands still work. Villagers can breed and trade, and piglins can barter. <br> 仅由 AE2 空间锚加载的区块停止自然刷怪，敌对和中立生物暂停 AI 并保持静止。生物受伤后在本次独占加载期间保持清醒。真人、Carpet 假人或其他加载器（含机械动力的动力加载器）同时加载时恢复正常。保留 Boss、受保护的结构怪物、监守者、参与袭击的生物和载有乘客的生物等 AI 豁免。刷怪笼、刷怪蛋和指令仍然有效。村民繁殖、村民与猪灵交易不受影响，支持交易置物台。 | `true` / `false` (`false`) | 规则权限 / Rule permissions |
| `ae2 generators` | AE2 发电机控制 — Run `/carpet ae2 generators` to view generator settings. If Create CIR Addition is installed, it must be version 3.5.5beta or later. <br> 使用 `/carpet ae2 generators` 查看发电配置。若同时安装 Create CIR Addition，其版本须达到 3.5.5beta。 | `crystalResonance <true\|false>`, `vibrationChamber <low\|normal\|boost>`, `refresh` | Level 4 / 4 级 |

**Spatial anchor AI / 空间锚区块的 AI**

On upgrade, Carpet migrates the old TOML key `ae2SpatialAnchorNoSpawning` to `ae2SpatialAnchorLazyMobs`. If both are present, the new key takes precedence. The rule still defaults to `false`.

升级时，Carpet 自动将 TOML 旧键 `ae2SpatialAnchorNoSpawning` 迁移为 `ae2SpatialAnchorLazyMobs`。若两者同时存在，以新键为准。规则仍默认关闭。

- Passive mobs keep their AI. The first animal to request a new path uses the chunk's shared allowance for 2,400 game ticks, even if the search fails. Villagers use their own schedule.
- Villagers try one route per schedule phase to a known workstation, meeting point or bed. A failed route stops further scheduled searches until normal loading resumes. At ticks 2,500, 5,500 and 8,500 each day, villagers at a valid workstation can work and restock.
- Breeding runs through vanilla AI. A successful villager trade (including a Trading Floor depot) or piglin barter restores full AI for that species in the trader's chunk until it unloads. Neither exemption enables natural spawning.

- 被动生物保留普通 AI。每区块由最先发起寻路的生物使用一次机会，失败也计入，2,400 游戏刻后恢复额度。村民单独按时刻表行动。
- 村民每个日程阶段最多尝试一次前往已知的工作站、集合点或床。寻路失败后，暂停日程寻路直到恢复正常加载。每天第 2,500、5,500、8,500 刻，在有效工作站旁的村民可以工作和补货。
- 村民繁殖沿用原版 AI。村民交易（含交易置物台）或猪灵以物易物成功后，交易者所在区块的同类恢复完整 AI，直到区块卸载。两类交易互相独立，均不恢复自然刷怪。

[↑ Table of contents / 返回目录](#rules)

<a id="rules-appgen"></a>
### Applied Generators / 应用发电机

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `appgen betterFluxCell` | 通量单元输出优化 — Cache adjacent FE capabilities for Applied Generators flux cells. Devices that omit capability invalidation can require reconnection. <br> 缓存通量单元相邻设备的能量接口。未报告接口失效的设备可能需要重连。 | `true` / `false` (`false`) | 原创 / Original |

<a id="rules-carry-on"></a>
### Carry On / 搬运

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `carryon spectatorNoCarry` | 旁观禁止 CarryOn — Spectators cannot pick up entities/blocks; switching to spectator drops a carried entity in front or at the player's feet. <br> 旁观不能抱起生物/实体或方块；切旁观时携带的实体优先放前方，空间不足放脚下。 | `true` / `false` (`true`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-create"></a>
### Create / 机械动力

Create optimizations are off by default. Explicit per-world settings survive upgrades.

机械动力优化规则默认全部关闭，升级时保留世界已保存的设置。

[Shared `/dynamic` permissions / 共用结构指令权限](#rules-dynamic)

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `create cannonNoConsume` | 蓝图加农炮不消耗 — 打印时不消耗物品，相邻容器视为创造板条箱。 <br> Schematicannon printing consumes no items and treats adjacent inventories as creative crates. | `true` / `false` (`false`) | 原创 / Original |
| `create contraptionDrillRemovesLava` | 动态结构钻头清除岩浆源 — Contraption drills replace source lava at Y >= -59 with air. Lava at Y <= -60 and flowing lava are left alone. <br> 动态结构动力钻头经过 Y >= -59 的岩浆源时将其替换为空气；Y <= -60 及以下和流动岩浆不处理。 | `true` / `false` (`false`) | 原创 / Original |
| `create contraptionDrillStoneHardness` | 动态结构钻头统一硬度 — Mechanical drills mounted on Create contraptions calculate breaking time with stone hardness for all blocks they can break. Bedrock and other protected blocks retain Create's usual protection. <br> Create 动态结构上的动力钻头按石头硬度计算所有可破坏方块的钻掘耗时。基岩等方块沿用 Create 的破坏限制。 | `true` / `false` (`false`) | 原创 / Original |
| `create contraptionOverflow` | 动态结构满仓处理 — `drop` keeps normal drops. `pause` stalls moving drills or saws until storage frees up. `voidSameId` tries native insertion first, then destroys only the excess matching an item ID already in completely full mounted storage. Covers harvesting, tree cutting, moving funnels and dispenser returns. Names, enchantments and other components do not distinguish items. <br> `drop` 正常掉落。`pause` 让移动钻头和动力锯等待库存腾空。`voidSameId` 先正常入库，全部随车容器满后只销毁库存中已有同 ID 的新增余量。适用于采收、伐木、移动漏斗和发射器回收。**只比较物品 ID，名称、附魔等数据不参与判断。** | `drop` (default / 默认), `pause`, `voidSameId` | 原创 / Original |
| `create contraptionSpeedLimit` | 按等效转速限制活塞、滑轮、起重机和轴承的运动速度，单位 RPM。列车与自由物理运动不受影响。 <br> Cap actuator, gantry and bearing movement at the equivalent RPM. Trains and free physics are unaffected. | `false` / 正整数 / positive integer (`false`) | 原创 / Original |
| `create deployerKeepsGantryScaffolding` | 机械手保留起重机部件 — Contraption deployers place gantry shafts and Create scaffolding without consuming them. These blocks produce no drops when broken by a contraption. <br> 动态结构机械手放置起重机杆和机械动力脚手架时不消耗；这些方块被动态结构破坏时不会掉落。 | `true` / `false` (`false`) | 原创 / Original |
| `create ejectorRangeCheck` | 按真实世界水平距离与高度检查弹射置物台的投送范围，沿用机械动力的配置上限。 <br> Check the real horizontal range and height of weighted ejector transfers against Create's configured range. | `true` / `false` (`true`) | 原创 / Original |
| `create trainControlPermission` | 列车操作权限 — Controls manual driving and assigning or retrieving schedules. `owner` allows the train owner and operators. `ops` allows operators. Automated scheduling and seated fake conductors use their usual behavior. <br> 管理手动驾驶与交付、取回时刻表的权限。`owner` 允许所有者与管理员，`ops` 仅允许管理员。自动调度和就座的假人司机照常运行。 | `true` (default / 默认), `owner`, `ops` | 原创 / Original |
| `create betterMechanicalArm` | 动力臂输入优化 — Check the depot's held item and processing outputs before scanning. Empty pickups skip output simulation. Arm movement, input order and redstone checks keep their normal timing. <br> 先检查置物台主格和加工产物，取空时跳过输出模拟。保留动力臂原有的运动速度、取货顺序和红石响应。 | `true` / `false` (`false`) | 原创 / Original |
| `create betterFunnel` | 漏斗输入优化 — Fixed funnels watch item vaults and Create Diesel Generators bulk fermenters. They skip empty ranges, preserve exact extraction and recheck new stock on the next normal attempt. Other inventories use Create's normal checks. <br> 固定漏斗监听物品保险库和柴油动力大型发酵储罐的槽位变化。跳过中间的连续空槽，按原定时机和指定数量提取，保留压缩物品的堆叠上限。其他库存沿用原逻辑。 | `true` / `false` (`false`) | 原创 / Original |
| `create betterChute` | 溜槽输入优化 — Fixed chutes and smart chutes share the same inventory change tracking. Both suction directions, exact quantities, airflow and output timing are preserved. <br> 固定溜槽和智能溜槽也可监听上述库存。保留双向取货、精确数量、气流和原有输出节奏。 | `true` / `false` (`false`) | 原创 / Original |
| `create betterFluidNetwork` | 流体管网优化 — Busy pipes retry the idle check every 20 ticks. Flow and pump updates still run every tick. Dry internal pipes check for pressure and topology changes each tick. <br> 工作管段每 20 刻重新检查能否休眠，流体传输和泵仍按原频率工作。已休眠的内部管段每刻检查压力和连接变化。 | `true` / `false` (`false`) | 原创 / Original |
| `create betterMovingDeployer` | 动态机械手优化 — Skip item attribute hooks for empty-handed moving deployers. Mods adding empty-hand attributes may be affected. <br> 动态结构上的机械手空手时跳过物品属性事件。依赖空手属性的模组可能受影响。 | `true` / `false` (`false`) | 原创 / Original |
| `create seatMobOptimization` | 坐垫生物优化 — Idle passengers on stationary or contraption seats check for targets every 10 ticks. After waking they stay active for 200 ticks past the last target. <br> 固定坐垫和动态结构坐垫上的生物空闲时暂停 AI，每 10 刻检查目标，唤醒后连续 200 刻没有目标再暂停。 | `true` / `false` (`false`) | 原创 / Original |
| `create coveredBeltOptimization` | 传送带极限优化 — Steady empty belts skip movement calculations. Empty horizontal belts with full blocks over every segment, including glass, skip loose item pickup. Covers are rechecked every 50 ticks. Funnels, chutes and other direct inputs keep working. <br> 空带稳定运转时跳过空转计算。水平空带全段被完整方块覆盖时跳过掉落物吸收，玻璃也计入遮挡。每 50 刻复查，不影响漏斗、溜槽等直接输入。 | `true` / `false` (`false`) | 原创 / Original |
| `create bearingCollisionOptimization` | 轴承动态结构极限优化 — Unattended rotating bearings keep actor collisions after 60 clear seconds. A busy first minute requires 30 consecutive clear checks 40 ticks apart. Active rotors check mobs every tick. The bearing saves its result across power loss, reassembly and tool stalls. Shell checks exclude harvested blocks. Local explosions and players approaching the bearing or the sweep of a long arm reset the result. <br> 适用于树场、刷石机和自动农场。周围九区块无玩家时首分钟逐刻监测，出现生物或碰撞则改为每 40 刻采样，连续 30 次无生物才启用。仅跳过非工作方块碰撞。启用后逐刻检查生物，开放机器有生物时恢复完整碰撞。封闭判定排除产物方块。应力中断、重新组装及工作方块碰撞减速时保留轴承上的记录，玩家靠近轴承或长臂扫过的区域，或区块内发生爆炸时才清除。 | `true` / `false` (`false`) | 原创 / Original |
| `create betterBoiler` | 更好的锅炉 — Skip idle tank segments, duplicate water updates and unchanged steam engine output on the server. Create still handles heat, water sampling and stress. <br> 稳定运行时跳过从属储罐的空转，减少重复供水同步和蒸汽引擎输出计算。主储罐仍按 Create 的原有规则采样供水、判断热源和计算应力。 | `true` / `false` (`false`) | 原创 / Original |
| `create trainIntersectionProtection` | 当预定路线的连锁信号受阻时，让自动列车停在入口前半格。 <br> Hold scheduled trains half a block before a blocked cross signal on their selected route. | `true` / `false` (`false`) | 原创 / Original |
| `create transferCounters` | 机械动力吞吐计数 — Counts items actually transferred at registered brass funnels and smart chute outputs, including transfers into containers. Use `/counter create <x> <y> <z> add` to register a point. <br> 统计已登记黄铜漏斗及智能溜槽出口实际搬运的物品，包括转入容器的物品。用 `/counter create <x> <y> <z> add` 登记计数点。 | `true` / `false` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-cir"></a>
### Create CIR Addition / 机械动力 CIR 附加

[AE2 generator controls / AE2 发电机控制](#rules-ae2)

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `create_cir_addition cleanup` | CIR 清理权限 — Sets access to Create CIR Addition's `/cir cleanup`. <br> 设置 Create CIR Addition 的 `/cir cleanup` 执行权限。 | `true`, `ops`, `1` (default / 默认), `2`, `3`, `4` | 原创 / Original |
| `create_cir_addition forceCleanup` | CIR 强制清理权限 — Sets access to `/cir forceCleanup`. <br> 设置 `/cir forceCleanup` 执行权限。 | `true`, `ops`, `1`, `2`, `3`, `4` (default / 默认) | 原创 / Original |
| `create_cir_addition quantumScan` | CIR 量子环扫描权限 — Sets access to `/cir quantum scan`. <br> 设置 `/cir quantum scan` 执行权限。 | `true`, `ops`, `1`, `2`, `3`, `4` (default / 默认) | 原创 / Original |
| `create_cir_addition redstoneLinkOptimization` | CIR 红石链路优化权限 — Sets access to `/cir redstoneLinkOptimization`. <br> 设置 `/cir redstoneLinkOptimization` 执行权限。 | `true`, `ops`, `1`, `2`, `3`, `4` (default / 默认) | 原创 / Original |
| `create_cir_addition setHome` | CIR 设置主城权限 — Sets access to `/cir setHome`. <br> 设置 `/cir setHome` 执行权限。 | `true`, `ops`, `1`, `2`, `3`, `4` (default / 默认) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-cca"></a>
### Create Crafts & Additions / 机械动力：创想附加（CC&A）

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `createaddition blazeClearFluidOnExtinguish` | 燃烧室熄灭清空流体 — A straw-fed Blaze Burner clears its remaining tank fluid when it extinguishes. <br> 带吸管的烈焰人燃烧室熄灭时清空剩余流体。 | `true` / `false` (`true`) | 原创 / Original |
| `createaddition blazeExtinguishAfterSuperheat` | 带吸管燃烧室超燃后熄灭 — A straw-fed Blaze Burner (CC&A) extinguishes immediately when superheated burn time ends. <br> 带吸管的烈焰人燃烧室（创想附加）在超级燃烧时间结束后立即熄灭。 | `true` / `false` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-cdg"></a>
### Create Diesel Generators / 机械动力：柴油动力（CDG）

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `createdieselgenerators oilLocate` | 油田查询权限 — Sets the minimum permission for `/cdg oil get` and `/cdg oil locate`. `ops` is level 2. <br> 设置当前区块原油查询和附近油田定位的最低权限，`ops` 为 2 级。 | `true` / `ops` / `1` / `2` / `3` / `4` (`ops`) | 原创 / Original |
| `createdieselgenerators distillationEfficiency` | 柴油分馏处理量倍率 — Multiplies both input and output per batch. Each recipe keeps its original processing time. <br> 同步调整每批原油消耗与柴油、汽油产量，配方时长不变。 | `1x` / `2x` / `4x` / `8x` (`1x`) | 原创 / Original |
| `createdieselgenerators undergroundOilInfinite` | 地下原油无限 — After enabling, placing a new pumpjack hole in a high-yield chunk runs `/cdg oil set infinity` and records the chunk + original amount. Breaking the last hole restores the recorded value. Low/no-oil chunks and old holes are unchanged. <br> 开启后，在“大量原油”区块新放抽油井时执行 `/cdg oil set infinity` 并登记坐标/原值；拆掉最后一个井恢复登记值；低油/无油和旧井不变。 | `true` / `false` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-cei"></a>
### Create Enchantment Industry / 机械动力：附魔工业（CEI）

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `create_enchantment_industry gemCutAllowance` | 宝石切割纯度上限 — Caps the purity produced by the CEI Gem Cutter. `false` disables cutting and `perfect` keeps CEI's normal eligibility. Requires Apotheosis. <br> 限制附魔工业宝石切割机的产出纯度。`false` 禁止切割，`perfect` 沿用附魔工业原本的切割判定。需要神化。 | `false` / `chipped` / `flawed` / `normal` / `flawless` / `perfect` (`perfect`) | 原创 / Original |
| `create_enchantment_industry lightningMoreSuperExperienceBlocks` | 闪电更多超经验 — Also converts experience blocks in a 5x5x5 area around the lightning charge target into CEI super experience blocks. <br> 闪电额外把落雷目标周围 5×5×5 的经验方块转化为超经验方块。 | `true` / `false` (`false`) | 原创 / Original |
| `create_enchantment_industry printerNoExperienceCost` | 打印机复印附魔书免经验 — CEI printers use one regular book and no experience fluid per copy, even with an empty tank or a cost above capacity. This also allows enchantments on the printer denylist. Other jobs still use ink. Requires permission level 4. <br> 一本普通书可复印任意附魔书，包括禁印列表中的附魔。无需经验流体，空罐或需求超过容量时也能复印。其他任务照常耗墨。修改权限固定为 4 级。 | `true` / `false` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-coe"></a>
### Create Ore Excavation / 机械动力：矿石开掘（COE）

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `createoreexcavation locate` | 矿脉定位权限 — Sets the minimum permission for `/coe locate <vein recipe>`. `ops` is level 2. <br> 设置矿脉定位的最低权限，`ops` 为 2 级。 | `true` / `ops` / `1` / `2` / `3` / `4` (`ops`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-ftb-teams"></a>
### FTB Teams / FTB 队伍

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `ftbteams fakePlayerJoinTeams` | 假人加入 FTB 队伍 — Sets access to `/player <bot> joinFTBTeam <party>` for online fake players. Accepts a unique party name or an FTB ID such as `CIR_Party#d5cadd8a`. The `commandPlayer` permission also applies. <br> 设置将在线假人加入指定 FTB 队伍的权限。接受唯一队名或 FTB 短 ID，同时需要通过 `commandPlayer` 的权限检查。 | `true` / `ops` / `1` / `2` / `3` / `4` (`ops`) | 原创 / Original |
| `ftbteams setDefaultTeam` | Default party for `/ftbteams joinDefaultTeam`. Accepts a unique name or a short ID. <br> 设置默认队伍，仅接受存在且唯一的队名或短 ID。 | `<team>` / `#none` (`#none`) | 原创 / Original |
| `ftbteams removeDefaultTeam` | Clear the current and saved default without removing members. <br> 清除当前和已保存的默认队伍，保留队员。 | 无 / None | 原创 / Original |

Players can use `/ftbteams joinDefaultTeam` to join the configured party silently. Existing members receive a red reminder. Use `/carpet ftbteams setDefaultTeam <team>` for this session or `/carpet setDefault ftbteams setDefaultTeam <team>` to save it. FTB short IDs accept either `name#id` or `name@id`.

普通玩家可用 `/ftbteams joinDefaultTeam` 静默加入指定队伍。已在队伍中的玩家会收到红字提示。`/carpet ftbteams setDefaultTeam <队伍>` 只对本次运行生效，使用 `/carpet setDefault ftbteams setDefaultTeam <队伍>` 可在重启后保留。短 ID 支持 `队名#编号` 或 `队名@编号`。

<a id="rules-cataclysm"></a>
### Cataclysm / 灾变

| Rule / 规则 | Effect / 效果 | Values (default) / 取值（默认） | Source / 来源 |
| --- | --- | --- | --- |
| `cataclysm laserRangeLimit` | The server caps the total path of each `cataclysm:laser_beam` at 1000 blocks, including across saves. <br> 服务端将每枚灾变激光弹的累计射程限制为 1000 格。卸载重载后保留已飞距离，越界当刻移除。 | `true` / `false` (`true`) | 原创 / Original |

<a id="rules-infernal"></a>
### Infernal Mobs / 精英怪

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `infernalmobs maxHealthBreakLimit` | Only newly spawned bosses use the selected cap. `true` raises it to 65,536. Existing bosses keep their cap across rule changes and reloads. <br> 只调整新生成首领的生命上限。`true` 最高 65536，`false` 沿用原版 1024。切换规则或重载存档不改变已有首领的上限。 | `true` / `4096` / `2048` / `false` (`false`) | 原创 / Original |
| `infernalmobs bossBar` | Keep the original boss bars and rage meters for withers, the Ender Dragon and supported modded bosses, including Cataclysm and Twilight Forest. Show a colored rarity prefix and one set of modifiers per boss below all bars. Requires Carpet on both sides. <br> 精英凋灵、末影龙及灾变、暮色森林等模组首领保留原有血条和怒气槽，名称前显示彩色稀有度，所有血条下方每只首领显示一组词条。需双端安装。 | `true` / `false` (`true`) | 原创 / Original |

`infernalMobs` is an alias for `infernalmobs`. Without Infernal Mobs, use `/carpet maxHealthBreakLimit`. Existing `allowExtendedMaxHealth` settings are read from the same TOML key.

`infernalMobs` 是 `infernalmobs` 的别名。未安装精英怪时使用 `/carpet maxHealthBreakLimit`，旧版 `allowExtendedMaxHealth` 配置键继续生效。

[↑ Table of contents / 返回目录](#rules)

<a id="rules-sable"></a>
### Sable / Create Aeronautics 物理结构

[Shared `/dynamic` permissions / 共用结构指令权限](#rules-dynamic)

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `sable assemblyBlockLimit` | 限制每次新组装的方块数，原模组上限仍有效。 <br> Limit blocks in each new assembly. Native assembly limits still apply. | `false` / 正整数 / positive integer (`false`) | 原创 / Original |
| `sable maxActiveStructures` | 当前维度已加载的物理结构达到上限时禁止新组装，已有结构仍可加载。 <br> Stop new assembly in a dimension once its loaded structure count reaches this limit. Existing structures can still load. | `false` / 正整数 / positive integer (`false`) | 原创 / Original |
| `sable physicsStructureBedsDisabled` | 物理结构床禁止交互 — Disables beds on Sable and Create Aeronautics physical structures, including setting a spawn point. <br> 开启后无法使用物理结构上的床，也不能用它设置重生点。 | `true` / `false` (`false`) | 原创 / Original |
| `sable preserveDisplayLinks` | 组装、拆解时更新已加载的机械动力显示链接器，保留随结构移动的连接。 <br> Retarget loaded Create display links when their source or target moves during assembly or disassembly. | `true` / `false` (`true`) | 原创 / Original |
| `sable preventAssemblyDuplication` | Sable 组装、拆解时对机械臂和分液池使用静默移除，避免持有物重复掉落。 <br> Use silent removal for Create mechanical arms and item drains during Sable assembly and disassembly to prevent duplicate drops. | `true` / `false` (`true`) | 原创 / Original |
| `sable preventPlotyardTeleport` | 阻止玩家传送到物理结构内部储存区，保留正常的结构坐标投影。 <br> Block player teleports into Sable's internal storage area after normal coordinate projection. | `true` / `false` (`true`) | 原创 / Original |
| `sable safeRespawn` | 重生目标仍在物理结构内部储存区时回退到世界出生点。 <br> Fall back to world spawn when a respawn would place a player inside Sable storage coordinates. | `true` / `false` (`true`) | 原创 / Original |

The size and count limits apply to new assemblies made with Sable commands and Simulated’s assembly tool. They leave existing saves and automatic physics splits alone. Each dimension counts its own loaded structures. For example, use `/carpet sable assemblyBlockLimit 4096` and `/carpet sable maxActiveStructures 64`. Display link repair and duplicate drop protection require Create as well as Sable.

组装规模和数量限制作用于 Sable 组装指令和 Simulated 组装工具。已有存档的加载与物理自动分裂不受限制。已加载结构按维度计数。例如，使用 `/carpet sable assemblyBlockLimit 4096` 和 `/carpet sable maxActiveStructures 64` 限制每次组装方块数及维度内的结构数。显示链接修复和重复掉落保护需同时安装 Create 与 Sable。

[↑ Table of contents / 返回目录](#rules)

<a id="rules-dynamic"></a>
### Create and Sable / 动态与物理结构共用权限

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `create commandDynamicQuery` / `sable commandDynamicQuery` | 结构查询权限 — Sets the minimum permission level for the Create and Sable coordinate queries. <br> 设置查询 Create 和 Sable 结构坐标的最低权限等级。 | `true` (default / 默认), `ops`, `1`, `2`, `3`, `4` | 原创 / Original |
| `create commandDynamicRemove` / `sable commandDynamicRemove` | 结构清除权限 — Controls access to `/dynamic remove`. <br> 控制 `/dynamic remove` 的使用权限。 | `true`, `ops` (default / 默认), `1`, `2`, `3`, `4` | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-spark"></a>
### Spark

| 规则 ID / Rule ID | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `commandSpark` | Set the minimum permission for `/spark` and its subcommands. Available only with Spark installed on the server. `ops` requires level 2. `true` grants every player access to all Spark commands, including profiling. <br> 仅在服务端安装 Spark 时提供。`/carpet commandSpark ops` 要求 2 级权限，`true` 向所有玩家开放包括性能分析在内的全部 `/spark` 子指令。 | `true` / `ops` / `1` / `2` / `3` / `4` (`ops`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-touhou-little-maid"></a>
### Touhou Little Maid / 车万女仆

| Command / 指令 | Description / 说明 | Permission rule / 权限规则 |
| --- | --- | --- |
| `/xpcleanup` | Clears experience orbs and Touhou Little Maid power point entities. The report lists both counts separately. <br> 清理经验球和车万女仆的 P 点实体，分别显示清理数量。 | `commandExperienceCleanup` |
| `/lifetime touhou_little_maid:power_point` | Run `/lifetime tracking start` first to record how power points appear and disappear. <br> 先执行 `/lifetime tracking start` 开始追踪，再用本指令查看 P 点的产生和消失原因。 | `commandLifeTime` |

[↑ Table of contents / 返回目录](#rules)

<a id="rules-worldedit"></a>
### WorldEdit / 创世神

| 命令路径 / Command path | 介绍 / Description | 可选参数 / Optional arguments | 来源 / Source |
| --- | --- | --- | --- |
| `worldedit allowCompassTp` | 非创造指南针传送 — Allows WorldEdit navigation compass teleportation for non-creative players with its navigation permissions. <br> 允许拥有 WorldEdit 导航权限的非创造玩家使用导航指南针传送。 | `true` / `false` (`false`) | 原创 / Original |
| `worldedit allowInSurvival` | 非创造 WorldEdit 指令 — Allows non-creative players with WorldEdit permissions to use its commands. <br> 允许拥有 WorldEdit 权限的非创造玩家执行 WorldEdit 指令。 | `true` / `false` (`false`) | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

<a id="integrations"></a>
## Optional mods and components / 可选模组与组件

**Minecraft 1.21.1** · [其他版本的已验证联动 / Verified integrations for ports](https://github.com/CIR-Server/NeoForge-Carpet/releases/tag/v1.3.0-alpha)

> **Original** means the implementation was first written for this project. It does not claim that the underlying gameplay concept originated here.
>
> **原创** 指该实现首次在本项目中编写，不表示底层玩法概念由本项目首创。

| 模组/组件 ID / Mod or Component ID | 介绍 / Description | 必需性 / Requirement | 功能来源 / Source |
| --- | --- | --- | --- |
| Create | Fake players can stand on moving trains and run schedules from valid conductor seats. Lifetime recognizes machine outputs and removals. Funnels support empty shulker box transfers with `stackableShulkerBoxes`. `movableBlockEntities=true` lets pistons move item vault parts with their inventories, using Create's connectivity rules to reform the vault. Tested with Create 6.0.10. <br> 假人可站在运行中的列车上，也可在符合条件的驾驶座上执行时刻表。Lifetime 可区分机器输出和移除原因。开启 `stackableShulkerBoxes` 后支持漏斗转移成堆的空潜影盒。开启 `movableBlockEntities` 后，活塞可连同库存移动物品保险库的组件，保险库按 Create 的规则重新连接。已测试 Create 6.0.10。 | Optional / 可选 | 原创 / Original |
| Create Aeronautics and Sable | Supports fake players on physics structures. `/lifetime sable` reports existing, loaded, added and removed structures. <br> 支持假人在物理结构上活动。`/lifetime sable` 可查询现存、已加载、本次新增和移除的结构。 | Optional / 可选 | 原创 / Original |
| Create CIR Addition | `/carpet` controls cleanup, home setup, redstone link and quantum scan permissions. AE2 generator control now lives in `/carpet ae2 generators`. Lifetime tracks manual and automatic recovery and forced removal. The CIR recovery bin keeps unclaimed items from consecutive cleanups until each batch's original expiry. Reopen the bin to see newly added batches. Requires 3.5.5beta or later when installed. <br> 可用 `/carpet` 设置清理、设置主城、红石链路优化与量子环扫描权限。AE2 发电控制已迁到 `/carpet ae2 generators`。Lifetime 会区分手动回收、自动回收与强制清除。CIR 回收箱保留连续清理中尚未领取的物品，各批次沿用原到期时间。重新打开回收箱即可查看新增批次。安装时要求 3.5.5beta 或更高版本。 | Optional / 可选 | 原创 / Original |
| Create Crafts & Additions (CC&A) | [Blaze Burner rules](#rules-cca) control burnout and the remaining fuel. <br> [烈焰人燃烧室规则](#rules-cca)控制熄灭时机与剩余燃料。 | Optional / 可选 | 原创 / Original |
| Create Diesel Generators (CDG) | [Distillation and oil rules](#rules-cdg) control batch size, high-yield deposits and oil query permissions. Tested with 1.3.15. <br> [分馏与油田规则](#rules-cdg)控制单批处理量、高产油田与油田查询权限。已验证 1.3.15。 | Optional / 可选 | 原创 / Original |
| Create Ore Excavation (COE) | [`createoreexcavation locate`](#rules-coe) sets the `/coe locate` permission. Tested with 1.6.8. <br> [`createoreexcavation locate`](#rules-coe) 设置矿脉定位权限。已验证 1.6.8。 | Optional / 可选 | 原创 / Original |
| FTB Teams | Online fake players can join parties by unique name or short ID. Tested with 2101.1.12. <br> 在线假人可以使用唯一队伍名或短 ID 加入队伍。已验证 2101.1.12。 | Optional / 可选 | 原创 / Original |
| Carry On | [Spectator controls](#rules-carry-on) govern carrying blocks and entities. <br> [旁观限制](#rules-carry-on)控制旁观者搬运方块与实体的行为。 | Optional / 可选 | 原创 / Original |
| Create: Enchantment Industry (CEI) | Lifetime identifies experience orbs released from open fluid pipes. [`create_enchantment_industry gemCutAllowance`](#rules-cei) caps Apotheosis gem purity in the Gem Cutter. Tested with 2.5.4b. <br> Lifetime 可识别敞口流体管道释放的经验球。[`create_enchantment_industry gemCutAllowance`](#rules-cei) 限制切割机的神化宝石产出纯度。已验证 2.5.4b。 | Optional / 可选 | 原创 / Original |
| WorldEdit (`worldedit`) | `worldedit allowInSurvival` controls WorldEdit commands for non-creative players. `worldedit allowCompassTp` controls their navigation-compass teleportation. Both default to `false`. Tested in the WorldEdit 7.3.8 server combination. <br> `worldedit allowInSurvival` 控制非创造玩家使用 WorldEdit 指令，`worldedit allowCompassTp` 控制导航指南针传送。两项默认关闭。已通过 WorldEdit 7.3.8 服务端组合回归。 | Optional / 可选 | 原创 / Original |
| Inventory Profiles Next (IPN) | Sorting support for the fake player's main inventory. The equipment and action pages stay outside the sorting area. <br> 支持整理假人主背包，装备与动作页独立于整理范围。 | Optional / 可选 | 原创 / Original |
| Curios API | The equipment page shows and edits the fake player's Curios slots. Equipping follows Curios slot rules and grants its effects. <br> 装备页可直接穿戴、取下假人的 Curios 饰品，槽位限制与饰品效果由 Curios 处理。 | Optional / 可选 | 原创 / Original |
| Applied Energistics 2 (AE2) | `movableAmethyst=true` lets pistons move matching budding quartz blocks. `explosionNoBlockDamage=true` disables the Tiny TNT terrain damage. `movableBlockEntities=true` also moves the two Sky Stone Chests. ME storage keeps its item limits. <br> 开启 `movableAmethyst` 后活塞能推动符合条件的赛特斯母岩。开启 `explosionNoBlockDamage` 后，迷你 TNT 不会破坏地形。开启 `movableBlockEntities` 后，两种陨石箱也可推动。ME 存储沿用自身的物品上限。 | Optional / 可选 | 原创 / Original |
| [Applied Generators / 应用发电机](#rules-appgen) (`appgen`) | `appgen betterFluxCell` caches adjacent energy connections for flux cells. <br> `appgen betterFluxCell` 为通量单元缓存相邻设备的能量接口。 | Optional / 可选 | 原创 / Original |
| Twilight Forest | `movableBlockEntities=true` supports its wooden chests and trapped chests. <br> 开启 `movableBlockEntities` 后可推动暮色森林的木箱与陷阱箱。 | Optional / 可选 | 原创 / Original |
| Supplementaries | `movableBlockEntities=true` supports eligible storage and display blocks such as the lunch basket, item shelf and pedestal. Compatible with Supplementaries' own piston movement setting. <br> 开启 `movableBlockEntities` 后可推动符合条件的午餐篮、物品架、展示台等方块，并兼容 Supplementaries 自带的活塞移动设置。 | Optional / 可选 | 原创 / Original |
| AE2 Lightning Tech (AE2LT) | `movableAmethyst=true` lets pistons move matching budding crystals. With `explosionNoBlockDamage=true`, a dedicated mixin suppresses Overload TNT terrain destruction and keeps its lightning strikes. <br> 开启 `movableAmethyst` 后可推动符合条件的过载水晶母岩。开启 `explosionNoBlockDamage` 后，独立 Mixin 拦截过载 TNT 的地形破坏，保留闪电。 | Optional / 可选 | 原创 / Original |
| ExtendedAE and NeoEcoAE | `movableAmethyst=true` lets pistons move matching registered budding blocks. <br> 开启 `movableAmethyst` 后，活塞可推动符合条件的注册母岩。 | Optional / 可选 | 原创 / Original |
| Apotheosis and Cataclysm | [`apotheosis bossGuard`](#rules-apotheosis) manages boss combat phases and hot-reloads Cataclysm boss limits. Tested with Apotheosis 8.9.0 and Cataclysm 3.33. <br> [`apotheosis bossGuard`](#rules-apotheosis) 管理 BOSS 战斗阶段，并热重载灾变 BOSS 限制。已验证神化 8.9.0 和灾变 3.33。 | Optional / 可选 | Create CIR Addition |
| [Touhou Little Maid / 车万女仆](#rules-touhou-little-maid) (`touhou_little_maid`) | `/xpcleanup` clears power points. `/lifetime` tracks their sources and removal reasons. <br> `/xpcleanup` 清理 P 点，`/lifetime` 追踪 P 点的产生和消失原因。 | Optional / 可选 | 原创 / Original |
| Farmer's Delight | Included in the server compatibility tests. <br> 已纳入服务端兼容性测试。 | Optional / 可选 | 原创 / Original |
| KubeJS 7+ and Rhino | `ScarpetEvents.call` registers server-side JavaScript callable from Scarpet. `CarpetBots` controls fake players, which KubeJS recognizes with `player.isFake()`. <br> 可通过 `ScarpetEvents.call` 注册 Scarpet 可调用的服务端 JavaScript。`CarpetBots` 可控制假人，KubeJS 可用 `player.isFake()` 识别假人。 | Optional / 可选 | 原创 / Original |
| MCDReforged Bot | The plugin recognizes Carpet-style `[local]` join messages. Its default bot name prefix is `bot_`. <br> Bot 插件可识别 Carpet 风格的 `[local]` 上线日志，默认假人名称前缀为 `bot_`。 | Optional / 可选 | 原创 / Original |

[↑ Table of contents / 返回目录](#rules)

---

Table terminology follows the mod's existing translations. The tables are shared by both language sections.

表格术语沿用模组现有翻译；中英两种语言共用同一组表格。

## AI use disclosure / AI 使用披露

DeepSeek and OpenAI Codex (GPT-6) assisted with portions of the code.

部分代码由 DeepSeek 和 OpenAI Codex（GPT-6）辅助生成。
