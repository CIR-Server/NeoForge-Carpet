# 用脚本控制假人

## Scarpet

将 `.sc` 放入世界存档的 `scripts/`。使用 `/script load <文件名>` 加载，文件名省略 `.sc`。可用 `player('bot_demo')` 读取在线假人，`query(player('bot_demo'), 'player_type')` 对普通假人返回 `fake`，对 Shadow 返回 `shadow`。动作直接沿用 `/player`，例如 `/script run run('player bot_demo move forward')`。

以下应用可保存为 `scripts/bot_turn.sc`。接着执行 `/script load bot_turn` 和 `/script in bot_turn invoke queue_turn 'bot_demo'`。假人应已在线。

```scarpet
__config() -> {'scope' -> 'global'};
queue_turn(name) -> schedule(20, 'turn_bot', name);
turn_bot(name) -> run('player ' + name + ' turn right');
```

`commandScript` 管理 `/script` 的可见权限。`commandScriptACE` 管理执行任意 Scarpet 代码和加载应用的权限，默认 `ops`。`scriptsAutoload` 控制是否自动加载声明常驻的世界应用。脚本调用游戏命令时仍遵循对应的命令权限。接入的事件包括服务器开始、停止、每刻更新，玩家登录、登出、死亡、重生，以及跳跃、攻击实体、使用物品、点击方块和破坏方块。[原版实体接口](https://github.com/gnembon/fabric-carpet/blob/1.4.147/docs/scarpet/api/Entities.md)

## KubeJS 7+

安装兼容 Minecraft 1.21.1 的 KubeJS 7 或更新版本后，服务端脚本可直接使用全局对象 `CarpetBots`。将示例放到 `kubejs/server_scripts/carpet_bot.js`，按世界情况修改名字、维度和坐标。示例在世界启动后召唤假人，向前走，停下右键一次，再后退、转身并下线。时间单位均为游戏刻。[KubeJS 服务端脚本](https://kubejs.com/wiki/folder-structure/server-scripts)

```js
ServerEvents.loaded(event => {
  const server = event.server
  const name = 'bot_demo'

  server.scheduleInTicks(20, () => {
    if (!CarpetBots.spawn(server, name, 'minecraft:overworld', 0.5, 64, 0.5, 0, 0)) return

    CarpetBots.move(server, name, 'forward')
    server.scheduleInTicks(20, () => {
      CarpetBots.move(server, name, 'stop')
      CarpetBots.use(server, name)
    })
    server.scheduleInTicks(25, () => CarpetBots.move(server, name, 'backward'))
    server.scheduleInTicks(45, () => {
      CarpetBots.move(server, name, 'stop')
      CarpetBots.turn(server, name, 180, 0)
    })
    server.scheduleInTicks(65, () => CarpetBots.disconnect(server, name))
  })
})
```

| 方法 | 功能 |
| --- | --- |
| `spawn(server, name, dimension, x, y, z[, yaw, pitch])` | 以生存模式生成假人，位置使用绝对坐标 |
| `exists(server, name)` | 指定名字的假人当前在线 |
| `move(server, name, direction)` | `forward`、`backward`、`left`、`right` 或 `stop`。保持已有的潜行和冲刺状态 |
| `look(server, name, yaw, pitch)` | 设置绝对水平角与俯仰角，单位为度 |
| `turn(server, name, yaw, pitch)` | 在当前角度上增加给定角度，单位为度 |
| `use(server, name)` | 右键使用一次 |
| `action(server, name, action, mode[, ticks])` | 对 `attack`、`use` 或 `jump` 应用 `once`、`continuous`、`interval` 或 `stop`。间隔为正整数游戏刻 |
| `sneak(server, name, enabled)` | 设置潜行 |
| `stop(server, name)` | 停止全部动作与移动 |
| `disconnect(server, name)` | 让假人正常下线 |

方法返回布尔值。参数无效、目标不在线或权限不足时返回 `false`。脚本通过事件和定时回调在服务端线程执行。召唤沿用 `/player` 的账号、白名单和清空物品栏规则。动作调用按名字读取当前在线的 Carpet 假人。
