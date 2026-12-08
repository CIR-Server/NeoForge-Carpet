# Hopper counters and yield calculator / 漏斗计数器与产率计算器

`/counter` measures items that pass through a hopper into vanilla wool. It also contains a yield calculator that compares a Create transfer counter or a manually entered input total with a wool output total.

`/counter` 用于统计漏斗送入原版羊毛的物品，并提供产率计算器：输入可以来自机械动力传输计数器或手动填写的总数量，输出读取羊毛计数器。

## Requirements / 前提

- Set `hopperCounters` to `true` for wool counting and `/counter yield`.
- For `/counter yield create`, also set `createTransferCounters` to `true`, install Create, and register a brass funnel or smart chute with `/counter create <pos> add`.
- Optional mods are checked before use. A missing Create or Apotheosis installation disables the related feature instead of starting it.

- 羊毛计数和 `/counter yield` 需要把 `hopperCounters` 设为 `true`。
- `/counter yield create` 还需要把 `createTransferCounters` 设为 `true`、安装机械动力，并用 `/counter create <坐标> add` 注册黄铜漏斗或智能溜槽。
- 可选模组会先检查是否安装；缺少 Create 或 Apotheosis 时只关闭对应功能，不会启动功能或崩溃。

## Wool channels / 羊毛通道

Place wool where a hopper points. Each dye colour is a separate channel; the hopper consumes the counted items. Green carpet on the wool queries that channel and red carpet resets it.

把羊毛放在漏斗朝向的位置。每种染料颜色是一个独立通道，漏斗会消耗被计数的物品。羊毛上放绿色地毯查询该通道，红色地毯重置。

```text
/counter
/counter list
/counter red
/counter red realtime
/counter red reset
/counter reset
```

- `/counter` without arguments shows the tutorial.
- `/counter list` lists every non-empty channel.
- `/counter <color>` shows totals and hourly rates.
- `/counter <color> reset` clears one channel; `/counter reset` clears all wool channels (permission level 2).
- Counts are in memory and reset when the server restarts.

- `/counter` 不带参数显示教程。
- `/counter list` 列出所有非空通道。
- `/counter <颜色>` 显示总数和每小时速率。
- `/counter <颜色> reset` 清空一个通道；`/counter reset` 清空全部羊毛通道（需要 2 级权限）。
- 计数保存在内存中，服务器重启后清零。

## Item colours / 物品颜色

The item name is coloured by its item ID; the count and rate stay white. Apotheosis items with different loot rarities are shown as separate rows.

物品名按 item ID 上色，数量和速率保持白色。神化物品如果稀有度不同，会拆成多行。

Material families include iron (raw iron colour, industrial iron excluded), copper oxidation stages, gold, netherite, diamond, emerald, redstone, lapis, amethyst, coal, quartz, andesite, zinc, aluminium, tungsten and the absent-in-this-pack tin/lead/silver/uranium colours. AE2 `fluix`/`certus`, AE2LT `overload`/`pigmee`, Apotheosis gem dust, all `rose_quartz` items and all `leaf` items have dedicated colours.

材料包括铁（粗铁色，工业铁除外）、铜的氧化阶段、金、下界合金、钻石、绿宝石、红石、青金石、紫水晶、煤炭、石英、安山、锌、铝、钨，以及本包没有的锡/铅/银/铀配色。AE2 的 `fluix`/`certus`、AE2LT 的 `overload`/`pigmee`、神化宝石粉、所有 `rose_quartz` 物品和所有 `leaf` 物品都有专用颜色。

When an item has no material or special match, its name is white.

物品没有匹配到材料或特殊系列时使用白色。

## Yield calculator / 产率计算器

```text
/counter yield create <pos> <output wool color> [multiplier]
/counter yield manual <input total> <output wool color> [multiplier]
```

- `create` reads the input total from a registered Create transfer counter at `<pos>`.
- `manual` uses the input total you type.
- The output total always comes from the named wool counter.
- `multiplier` is output items per input item. It accepts decimals and fractions: `9`, `0.5`, `1/3`, `4/25`.
- The calculator uses totals only; use `/counter` for totals and hourly rates.

- `create` 读取 `<坐标>` 已注册的机械动力传输计数器总输入。
- `manual` 使用你手动输入的输入总数。
- 输出总数始终来自指定颜色的羊毛计数器。
- `multiplier` 是每个输入物品对应的输出数量，支持小数和分数：`9`、`0.5`、`1/3`、`4/25`。
- 计算器只用总数量；总数和速率请用 `/counter` 查看。

Formula / 公式：

```text
yield = output total / (input total × multiplier) × 100%
```

Examples / 示例：

```text
# 1 iron block -> 9 iron ingots, 9 output items
/counter yield manual 1 red 9
# Result: 100.00%

# A fractional multiplier
/counter yield manual 1 red 1/3
# Result: 2700.00%

# Input from a registered Create counter
/counter yield create 100 64 200 blue 9
```

`/counter yield` without arguments shows the tutorial and the same formula. Errors are reported when the input total, output total, colour or multiplier is missing or invalid.

`/counter yield` 不带参数会显示教程和同样的公式。输入总数、输出总数、颜色或乘数缺失或无效时会给出错误提示。

## Reset / 重置

- `/counter reset` only resets wool channels.
- `/counter create <pos> reset` resets one Create transfer counter.
- Create counting points persist across restarts; their counts reset with the server.
- Yield results use the current totals, so resetting a counter also resets the next calculation.

- `/counter reset` 只重置羊毛通道。
- `/counter create <坐标> reset` 重置单个机械动力计数器。
- 机械动力计数点会跨重启保留，计数本身随服务器重启清零。
- 产率使用当前总数，重置计数器后下一次计算也会归零。
