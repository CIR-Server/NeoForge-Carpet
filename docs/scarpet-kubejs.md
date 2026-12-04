# Scarpet with KubeJS / 使用 KubeJS 编写 Scarpet 脚本

Scarpet apps use `.sc` files in the world’s `scripts/` directory. With KubeJS 7 or later for Minecraft 1.21.1 and its Rhino dependency installed on the server, scripts can also use JavaScript in `kubejs/server_scripts/`. The client needs only its usual modpack dependencies.

原生 Scarpet 应用继续使用世界存档 `scripts/` 里的 `.sc` 文件。服务端安装适用于 Minecraft 1.21.1 的 KubeJS 7 或更高版本及其 Rhino 依赖后，也可以在 `kubejs/server_scripts/` 用 JavaScript 编写可供 Scarpet 调用的函数。

When the server detects KubeJS, the single-player world owner and server operators receive a login message announcing JavaScript support.

服务端检测到 KubeJS 联动后，单人存档主人与服务器 OP 登录时会收到明文提示 `[Carpet]KubeJS已安装，允许JavaScript脚本替代Scarpet`。

## Write a JavaScript function / 编写 JavaScript 函数

Save this as `kubejs/server_scripts/carpet_bot_turn.js`. Start the server or run `/kubejs reload server-scripts` after saving.

将示例保存为 `kubejs/server_scripts/carpet_bot_turn.js`。保存后启动服务器，或运行 `/kubejs reload server-scripts` 重载脚本。

```js
ScarpetEvents.call('my_pack:turn_bot', event => {
  const [name, yaw] = event.args()
  event.exit(CarpetBots.turn(event.server, name, yaw, 0))
})
```

With `bot_demo` online, run `/script run kubejs_call('my_pack:turn_bot', 'bot_demo', 90)`. This turns the bot 90° to the right and returns whether the action was accepted. A Scarpet app can also call `kubejs_call('my_pack:turn_bot', name, 90)` from one of its own functions.

`bot_demo` 在线时，执行 `/script run kubejs_call('my_pack:turn_bot', 'bot_demo', 90)`。它会尝试让假人右转 90°，并返回操作是否成功。也可在 `.sc` 的自定义函数中调用 `kubejs_call('my_pack:turn_bot', name, 90)`。

| API | Usage / 用法 |
| --- | --- |
| `event.args()` | Array of arguments after the function ID. Strings, numbers, booleans, nulls, lists and string-keyed maps cross the bridge as JSON values. <br> 返回函数 ID 后面的参数数组。桥接支持字符串、数字、布尔值、空值、列表和字符串键对象。 |
| `event.exit(value)` | Ends the call and returns a JSON-compatible value to Scarpet. A handler that finishes without returning a value yields Scarpet `null`. <br> 结束调用并把 JSON 可表示的值返回给 Scarpet。未返回值时得到 `null`。 |
| `event.evaluate(expression)` | Evaluates a Scarpet expression in the caller’s app, dimension and permissions, and returns a JavaScript value. For example, `event.evaluate('current_dimension()')`. <br> 在调用者的应用、维度与权限下执行一段 Scarpet 表达式并取得 JavaScript 值，例如 `event.evaluate('current_dimension()')`。 |
| `event.server`, `event.level`, `event.player` | Server, level and calling player. A console call has a null player. <br> 服务端、维度和发起调用的玩家。控制台调用时玩家为空。 |

`kubejs_call` uses `commandScript` and `commandScriptACE`. Only server scripts can register handlers. Use the event inside the synchronous callback. For delayed actions, capture the server and needed arguments and use `server.scheduleInTicks`, as in the [bot scripting examples](bot-scripting.md).

`kubejs_call` 遵循 `commandScript` 和 `commandScriptACE` 权限。处理函数在 KubeJS 服务端脚本中注册，事件在同步回调内使用。需要延时动作时，可保存 `server` 和所需参数，再使用 `server.scheduleInTicks`，见[假人脚本示例](bot-scripting.md)。

The bundled selection includes camera, overlay, chunk display and AI tracking tools, along with the helper libraries. Write and maintain additional apps in your world or modpack. [KubeJS server scripts](https://kubejs.com/wiki/folder-structure/server-scripts)

随包提供相机、叠层、区块显示、AI 追踪等工具及其辅助库。其他应用可以按自己存档或整合包的需求编写和维护。
