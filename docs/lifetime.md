# Lifetime tracking / 寿命追踪

`/lifetime` records how entities enter and leave the world, how long they lived, and why they were removed. This guide covers the command surface and the expanded spawn/removal categories.

`/lifetime` 记录实体如何进入和离开世界、存活多久以及被移除的原因。本文介绍指令用法和扩展后的生成/移除分类。

## Start and stop / 启停

```text
/lifetime
/lifetime tracking start
/lifetime tracking stop
/lifetime tracking restart
/lifetime realtime
```

- `/lifetime` shows the current dimension summary or starts a session if none is active.
- `tracking start` begins a new session.
- `tracking stop` ends recording.
- `tracking restart` clears the current session and starts again.
- `realtime` uses real time instead of game time for rates.

- `/lifetime` 显示当前维度摘要；没有会话时开始一个会话。
- `tracking start` 开始新会话。
- `tracking stop` 结束记录。
- `tracking restart` 清空当前会话并重新开始。
- `realtime` 用实际时间而不是游戏时间计算速率。

## Entity reports / 实体报告

```text
/lifetime <entity_type>
/lifetime <entity_type> life_time
/lifetime <entity_type> spawning
/lifetime <entity_type> removal
/lifetime <entity_type> removal realtime
```

The report distinguishes started, ended and unfinished samples. `life_time` shows shortest/average/longest lifetime in ticks; `spawning` and `removal` group by cause. Unfinished samples are entities still present when the report is generated.

报告区分开始、结束和未结束样本。`life_time` 显示最短/平均/最长寿命（游戏刻）；`spawning` 和 `removal` 按原因分组。未结束样本是生成报告时仍存在的实体。

## Item reports / 物品报告

```text
/lifetime minecraft:item <item_id>
/lifetime minecraft:item <item_id> spawning
/lifetime minecraft:item <item_id> removal
/lifetime minecraft:item <item_id> removal realtime
```

Item entities are counted by the item ID they carried when they entered the world. For example, `/lifetime minecraft:item minecraft:iron_ingot removal` shows why iron ingot drops disappeared. Multiple item types remain separate.

掉落物按实体加入时携带的物品 ID 统计。例如 `/lifetime minecraft:item minecraft:iron_ingot removal` 查看铁锭掉落消失的原因。不同物品类型不会混在一起。

## Filters and recorder / 筛选与记录

```text
/lifetime filter global set @e[type=minecraft:zombie]
/lifetime filter global clear
/lifetime filter minecraft:item set @e[type=minecraft:item]
/lifetime recorder status
/lifetime recorder enable
/lifetime recorder disable
```

Filters select newly observed entities with a normal `@e` selector. The recorder writes event CSV files under the world folder.

筛选器用普通 `@e` 选择器筛选新观测的实体。记录器会把事件 CSV 写入存档目录。

## Create and Sable / 机械动力与 Sable

```text
/lifetime create
/lifetime createTrains
/lifetime sable
```

- `create` reports ordinary contraptions; `createTrains` reports registered trains separately.
- `sable` reports loaded and existing Sable physics structures and session additions/removals.
- Chunk reloads are not counted as new structures.

- `create` 统计普通动态结构，`createTrains` 单独统计已注册列车。
- `sable` 统计已加载和现存的 Sable 物理结构，以及本次会话的实际新增/移除。
- 区块重载不计为新建结构。

## Spawn categories / 生成来源

Besides vanilla spawn types, the tracker distinguishes:

- breeding, egg hatching, frogspawn hatching and tadpole growth;
- slime, magma cube and DeeperDarker sludge splitting;
- oozing and infested potion spawns;
- villager infection into a zombie villager;
- Create super glue, contraption entities and captured/restored entities;
- Apotheosis bosses, elites and invaders;
- Create, Create Crafts & Additions, CEI, AE2, AE2LT and other recognized producers.

除原版生成类型外，追踪器还区分：

- 生物繁殖、鸡蛋孵化、青蛙卵孵化、蝌蚪成长；
- 史莱姆、岩浆怪、DeeperDarker 污泥分裂；
- 渗浆、寄生药水生成；
- 村民被感染成僵尸村民；
- 机械动力强力胶、动态结构实体、结构捕获/还原实体；
- 神化 Boss、精英和入侵者；
- 机械动力、创想附加、附魔工业、AE2、AE2LT 等已识别来源。

Entities without a recognized source appear as an unspecified spawn. Use a more specific report or add the missing integration rather than assuming the entity had no cause.

没有识别来源的实体会显示为“未细分生成”。请用更具体的报告或补上缺失的联动，不要把它当作没有原因。

## Removal categories / 移除原因

The main groups are:

- player kill, command kill (`genericKill` only), other death;
- creeper explosion;
- struck by lightning for items destroyed or mobs killed by a direct strike, as well as villager and pig transformations. A later fire that destroys an item counts as fire.
- experience orb pickup/merge, despawn, conversion, hopper collection;
- Create machine inputs, millstone/saw/fan/crusher processing, contraption capture;
- Create/CEI/AE2/AE2LT cleanup and processing;
- item expiry, unload, dimension change, explosion, fire, lava, cactus and void;
- lightning strike end and other fallbacks.

主要分组：

- 玩家击杀、指令击杀（仅 `genericKill`）、其他死亡；
- 苦力怕爆炸；
- 闪电击中（掉落物被闪电直接摧毁、生物被闪电击杀，或村民和猪被雷击转化）。掉落物若在雷击后才被火烧毁，仍归为火焰；
- 经验球拾取/合并、自然消失、转化、漏斗收集；
- 机械动力机器输入、石磨/锯/风扇/粉碎轮处理、结构捕获；
- 机械动力/附魔工业/AE2/AE2LT 清理与加工；
- 物品超时、卸载、跨维度、爆炸、火、岩浆、仙人掌、虚空；
- 雷击事件结束和其他兜底原因。

Some reasons require the relevant mod. Missing Create, Apotheosis, AE2, AE2LT or CEI only disables the related classification; it does not enable a feature or crash the server.

部分原因依赖对应模组。未安装 Create、神化、AE2、AE2LT 或附魔工业时只会关闭相关分类，不会启动功能或导致服务器崩溃。

## Tips / 使用建议

- Start tracking before building or breaking the setup you want to measure.
- Use a filter to exclude unrelated mobs or items.
- Check `realtime` when comparing wall-clock rates; leave it off for game-time rates.
- Use `create`/`sable` reports before removing a structure to record its position.
- Reset a report with `tracking restart` when changing the test area.

- 在搭建或拆除要测试的结构前开始追踪。
- 用筛选器排除无关生物或物品。
- 比较实际速率时用 `realtime`，按游戏时间比较时不要加。
- 移除结构前用 `create`/`sable` 报告记录坐标。
- 更换测试区域时用 `tracking restart` 重新开始。
