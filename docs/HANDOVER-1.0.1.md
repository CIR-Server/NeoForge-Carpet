# NeoForge Carpet 1.0.1 交接文档

> 2026-12-06 · 本地开发工作区 · 未发布、未提交

## 0. 一眼看

| 项 | 值 |
|---|---|
| 版本 | `1.0.1`（`gradle.properties: mod_version`） |
| 源码 | `D:\Minecraft\codex\neoforge_carpet-integration` |
| 构建 JAR | `build\libs\neoforge_carpet-1.0.1.jar` |
| JAR 大小 | `2,626,994` 字节 |
| SHA-256 | `3AA5A7B9FF3751F263F9D047DCCE8DCD025D1E90511ED024926D00C2FFBD55CC` |
| 目标环境 | Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21 |
| 发布状态 | **未提交、未推送、未创建 Release** |

本地客户端和创造服已放此 JAR；创造服保持关闭，生存服仍为 1.0.0。

## 1. 1.0.1 新增规则

| 规则 | 默认 | 可选值 | 作用 |
|---|---|---|---|
| `allowWorldEditInSurvival` | `false` | `true/false` | 非创造玩家使用 WorldEdit `//` 指令 |
| `allowCompassTp` | `false` | `true/false` | 非创造玩家使用 WorldEdit 导航指南针传送到 |
| `allowSpawningCreativePlayers` | `false` | `false, ops, 4, 3, 2, 1` | 生存模式玩家召唤创造模式假人 |
| `commandTp` | `2` | `ops, 4, 3, 2, 1, true` | `/tp` 权限 |
| `commandTellraw` | `2` | 同上 | `/tellraw` 权限 |
| `commandTitle` | `2` | 同上 | `/title` 权限 |
| `commandSay` | `2` | 同上 | `/say` 权限 |
| `commandPlaysound` | `2` | 同上 | `/playsound` 权限 |
| `commandStopsound` | `self` | `self, true, ops, 4, 3, 2, 1` | `/stopsound` 权限 |
| `commandItemCleanup` | `2` | `ops, 4, 3, 2, 1` | `/carpet itemCleanup` 权限 |
| `commandExperienceCleanup` | `2` | 同上 | `/carpet experienceCleanup` 权限 |

### 1.1 WorldEdit

- `allowWorldEditInSurvival=false` 时，**非创造玩家**的 WorldEdit `//` 指令被取消，提示走 `CarpetLanguage`。
- `allowCompassTp=false` 时，非创造玩家的 WorldEdit 导航指南针传送被禁用。
- 创造模式始终不受这两条限制。
- 未安装 WorldEdit 时把规则设为 `true`：自动恢复 `false`，提示“未安装 WorldEdit 模组！已恢复默认值”。

实现细节：

- `WorldEditRulesMixin` 只注入 `NeoForgeWorldEdit.onCommandEvent`，并通过
  `CommandWrapper.FAKE_COMMAND` 身份比较，避免误拦 `/gamemode` 等其他命令。
- 导航传送不使用右键/左键事件，而是在服务端启动时包装
  `NeoForgePermissionsProvider`，对非创造玩家拒绝 `worldedit.navigation.*` 权限。
  因此传送功能是**直接不可用**，磁石、方块等普通交互不会被取消。
- WorldEdit 缺失时 mixin 是 `@Pseudo`，`WorldEditRules.install()` 也会跳过。

### 1.2 创造模式假人

- 生存模式玩家选择 `in creative` 时，必须满足
  `allowSpawningCreativePlayers`；默认 `false` 直接拒绝。
- 创造模式玩家和控制台不受此限制。
- 提示：`[Carpet] 生存模式玩家无法召唤创造模式假人`。

### 1.3 原版命令权限

- 6 条规则在 `CommandEvent` 执行前按根命令名检查。
- 默认等级 `2`（跟随原版）；`true` 允许所有人，`ops` 等价等级 2。
- 只覆盖根命令：`tp/tellraw/title/say/playsound/stopsound`。
  不覆盖 `/execute ... run tp`、命名空间形式 `/minecraft:tp`。
- `commandStopsound=self`：
  - 非 OP：只能停自己的声音（目标必须是 `@s` 或自己的名字）
  - OP：保持原版权限，可以控制其他玩家
  - 控制台：不受限制
- 权限不足提示走三套语言文件。

### 1.4 清理指令

```text
/carpet itemCleanup
/carpet experienceCleanup
```

- `itemCleanup`：静默执行 `kill @e[type=item]`
- `experienceCleanup`：静默执行 `kill @e[type=experience_orb]`
- 执行时使用 `withSuppressedOutput()`，不向聊天栏输出结果。
- 检测到 `create_cir_addition` 时，`itemCleanup` 不执行，提示：

```text
请使用等效指令/cir forceCleanup
```

- 两个指令的权限由 `commandItemCleanup` / `commandExperienceCleanup` 控制。

## 2. 改动文件

新增：

```text
src/main/java/neoforge_carpet/compat/VanillaCommandPermissions.java
src/main/java/neoforge_carpet/compat/WorldEditRules.java
src/main/java/neoforge_carpet/mixin/compat/WorldEditRulesMixin.java
```

修改：

```text
CHANGELOG.md
gradle.properties
src/main/java/neoforge_carpet/NeoForgeCarpet.java
src/main/java/neoforge_carpet/command/CarpetCommands.java
src/main/java/neoforge_carpet/command/PlayerCommands.java
src/main/java/neoforge_carpet/settings/CarpetSettings.java
src/main/java/neoforge_carpet/settings/Setting.java
src/main/resources/neoforge_carpet.mixins.json
src/main/resources/neoforge_carpet/lang/en_us.json
src/main/resources/neoforge_carpet/lang/zh_cn.json
src/main/resources/neoforge_carpet/lang/zh_tw.json
```

三套语言文件均补了规则描述、`self` 提示、WorldEdit 提示、
清理指令提示和假人权限提示。

## 3. 验证

已做：

```text
tools/compile.ps1：485 个源文件，COMPILE OK
tools/package.ps1：JAR OK，版本 1.0.1
带 WorldEdit 7.3.8 的 GameTest：87 项执行
```

注意：

- 最后一次 GameTest 出现 `commandsandhoppertransfer` 的已知不稳定失败
  （“The log menu has no subscription links”），其余通过；该失败与本次
  命令权限改动不在同一路径。
- **没有实际模拟玩家**执行 `/tp`、`/stopsound`、WorldEdit 命令或磁石交互。
  不能把 GameTest 通过等同于玩家侧验收。
- `/gamemode` 被误拦的问题已在命令身份过滤后修复，但需要客户端重启后复测。

## 4. 构建 / 测试命令

```powershell
cd D:\Minecraft\codex\neoforge_carpet-integration
powershell -File tools\compile.ps1
powershell -File tools\package.ps1
powershell -File tools\run_gametest.ps1 `
  -JarPath build\libs\neoforge_carpet-1.0.1.jar `
  -ExtraMods D:\Minecraft\.minecraft\versions\CIR-MODPACK-v4.1\mods\worldedit-mod-7.3.8.jar
```

## 5. 部署位置

本地：

```text
D:\Minecraft\.minecraft\versions\CIR-MODPACK-v4.1\mods\neoforge_carpet-1.0.1.jar
```

创造服（当前 stopped，只替换了文件，没有启动）：

```text
/opt/mcdr/instance-creative/server/mods/neoforge_carpet-1.0.1.jar
```

旧 JAR 备份：

```text
本地：_mods_superseded\neoforge_carpet-1.0.1.jar.bak-cleanup-20261206
创造服：mods_disabled/neoforge_carpet-1.0.1.jar.bak-cleanup-20261206
```

生存服未部署 1.0.1，仍是 `neoforge_carpet-1.0.0.jar`。

## 6. 已知限制与待办

1. **未提交/未发布**：工作区存在未提交改动；1.0.1 没有 tag、Release 或远端推送。
2. **命令树未隐藏**：为避免创造模式切模式后出现“未知命令”，已撤掉
   Brigadier `requires` 隐藏；生存模式能看到 WorldEdit 命令，但执行会被拦。
3. **命令权限只匹配根命令**：`/execute ... run tp` 等嵌套形式不在这 6 条规则内。
4. **`/stopsound self`** 只认 `@s` 或自己的名字；`@p` 也会被拒。
5. **WorldEdit 权限包装**依赖 WorldEdit 的
   `NeoForgePermissionsProvider`；如果其他模组替换该 provider，需要复查。
6. **未实机验收**：玩家权限、磁石交互、左右键导航、`/gamemode` 恢复正常
   都要在重启后的客户端/服务器上确认。
7. **GameTest flake**：`commandsandhoppertransfer` 仍需观察是否与本次改动有关。
