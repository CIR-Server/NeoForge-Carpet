# NeoForge Carpet 1.1.0

## English

- Exposed the project repository and issue tracker links in mod metadata.
- Removed the unreliable `createHosePulleyInfiniteFluids` rule.
- Renamed all Apotheosis rule IDs to the `apoth` prefix, so existing `apotheosis*` config keys must be set again.
- Reworked Cataclysm invader filtering to remove Cataclysm entries from the candidate registry, allowing boss spawners to choose another invader instead of failing, and restoring the entries when the rule is disabled.
- Changed `mobSpawnNetheriteGear` to replace only the material while copying all item components and keeping the original slot drop chance.
- Changed `createDieselUndergroundOilInfinite` to mark only newly placed pumpjack holes in high-yield chunks, record and restore the original amount, and reset tracked chunks when disabled.
- Changed diesel distillation efficiency to scale input and output per batch while keeping the 60-tick processing time.
- Extended the CEI lightning rule to convert a 5x5x5 area into super experience blocks.
- Moved `createDeployerKeepsGantryScaffolding` to normal `/carpet` permissions.
- Fixed CarryOn block carrying when switching to spectator and added a no-drop guard for gantry shafts and scaffolding.
- Hid rules whose optional mod is missing and added a green two-second join notice listing the missing mods with a GitHub Issues link.
- Added `apothInvaderSpawnInModdedDimensions` with `false`, `default`, and `true` modes and an editable `neoforge_carpet-dimensions.toml` allow-list.
- Added `apothInvaderSpawnNearHavenDisabled` to block invader attempts near Haven-tier players within 64 blocks, optionally only in the Overworld.
- Preserved each invader equipment slot's drop chance and added a death fallback that guarantees one same-rarity affix item.
- Replaced the old cleanup subcommands with `/cleanup` and `/xpcleanup`, with configurable permissions and separate item, XP-orb, and Touhou Little Maid P-point counts.
- Added `/lifetime` tracking for Touhou Little Maid P points from throwing, maid fairies, and other sources, with pickup, absorption, timeout, destruction, and command removal reasons.
- Added `/carpet ae2Generators` for AE2 crystal resonance and vibration chamber control, disabled with a prompt for Create CIR Addition older than 3.5.5.
- Added a client-server version handshake and a red warning when a client-dependent feature is used without NeoForge Carpet 1.1.0 or newer.
- Applied the client version check to `/creativefly start` and the client-dependent rules.
- Added a client-only green 3x3-chunk boundary for limited creative flight, refreshed every five seconds.
- Added overstacked inventory warnings for shulker boxes, compressed eggs, and stacks above the vanilla limit.
- Preserved rolled invader affixes and enchantments while stripping source-item lore, custom data, names, attributes, and default enchantment levels during gear replacement.
- Added Deeper and Darker armor options for top-rarity and diamond-tier invaders when the mod is installed on the server.
- Rendered rule warnings inline after the rule line.
- Fixed the version handshake so clients only send `client_version` when the server registers the payload, keeping old servers joinable.
- Added a bold blue five-second join notice when the client version is missing or differs from the server, plus an English console login version log.

## 中文

- 在模组元数据中补上项目仓库与问题追踪链接。
- 移除无法稳定生效的 `createHosePulleyInfiniteFluids` 规则。
- 神化规则 ID 统一为 `apoth` 前缀，旧的 `apotheosis*` 配置键需要重新设置。
- 灾变入侵者过滤改为从候选表中移除灾变条目，Boss 召唤器会改选其他入侵者而不是召唤失败，关闭规则时恢复条目。
- `mobSpawnNetheriteGear` 改为只替换材质，复制原物品全部组件，并保留装备槽原掉落率。
- `createDieselUndergroundOilInfinite` 改为只标记高产区新放置的抽油井，登记并恢复原储量，关闭时重置已登记区块。
- 柴油分馏效率改为按批次放大输入与产出，单次处理时间仍为 60 tick。
- CEI 闪电规则扩展为把落雷周围 5×5×5 区域转化为超经验方块。
- `createDeployerKeepsGantryScaffolding` 改为普通 `/carpet` 权限。
- 修复 CarryOn 搬运方块时切换旁观不自动放回，并为起重机杆和脚手架补上无掉落兜底。
- 缺少可选模组时隐藏对应规则，并在进服 2 秒后以绿色提示列出缺失模组和 GitHub Issues 链接。
- 新增 `apothInvaderSpawnInModdedDimensions`，支持 `false`、`default`、`true` 三种模式，并可在 `neoforge_carpet-dimensions.toml` 中编辑维度白名单。
- 新增 `apothInvaderSpawnNearHavenDisabled`，半径 64 格内存在居所层级玩家时阻止神化入侵者生成，可选仅主世界生效。
- 保留入侵者每个装备槽的原掉落率，并新增死亡保底，保证掉落一件同品质词条物品。
- 旧的清理子命令改为 `/cleanup` 和 `/xpcleanup`，权限可配置，并分别统计掉落物、经验球和车万女仆 P点。
- `/lifetime` 新增车万女仆 P点追踪，记录投掷、女仆妖精及其他来源，以及拾取、吸收、超时、破坏和命令清除等消失原因。
- 新增 `/carpet ae2Generators`，控制 AE2 水晶谐振与谐振仓，CIR Addition 低于 3.5.5 时禁用并提示。
- 新增客户端与服务端版本握手，客户端缺少 NeoForge Carpet 1.1.0 或更新版本时，依赖客户端的功能会显示红色提示。
- 客户端版本检查覆盖 `/creativefly start` 与所有依赖客户端配套的规则。
- 受限创造飞行新增仅客户端可见的 3×3 区块绿色边界，每 5 秒刷新。
- 新增超堆叠背包提醒，覆盖潜影盒、压缩鸡蛋以及超过原版上限的堆叠。
- 入侵者装备替换保留随机词条与附魔，同时剔除来源物品自带的 Lore、自定义数据、名称、属性和默认附魔等级。
- 服务端安装幽邃黑暗时，最高稀有度入侵者可使用监守者护甲，钻石档可使用谐振护甲。
- 规则警告改为在规则行之后内联显示。
- 修复版本握手，客户端只在服务端注册了该 payload 时发送 `client_version`，旧服仍可进入。
- 客户端版本缺失或与服务端不一致时，登录 5 秒后显示蓝色加粗提示，并在控制台输出英文版本检查日志。
