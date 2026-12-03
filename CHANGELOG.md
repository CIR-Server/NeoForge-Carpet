# Changelog / 更新日志

## Unreleased / 未发布

- Added `/log explosions` with brief and full modes, including explosions reported through NeoForge by other mods. TNT reporting checks the registry path, fuse and detonation event.
- 新增 `/log explosions` 的简要与完整模式，并记录其他模组通过 NeoForge 上报的爆炸。TNT 日志按注册名、延时引信与真实爆炸事件判定。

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
