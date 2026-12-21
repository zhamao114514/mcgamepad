# mcgamepad 开发交接文档（HANDOFF）

> 当前版本：**1.9.1**  
> 目标环境：Minecraft Java 版 1.20.1 / Forge 47.x / Java 17  
> 最终安装包：`dist/mcgamepad-1.9.1.jar`  
> 安装包 SHA-256：`919bf72ab1a73e334cfc1e8c40f1c338a5f39bf79868a3426ebce99ea078ad1f`

本文档面向后续开发者和 AI 编码代理，记录当前实现、代码结构、行为细节、构建方式、已知限制和修改约定。  
**文档与源码不一致时以源码为准**；如果修改了行为或配置，请同步更新本文件和 `README.md`。

---

## 0. 先看这里

- 这是一个**纯客户端**手柄输入 Mod：不修改服务端逻辑、不伪造网络数据包、不新增方块/物品/实体。
- 手柄输入不通过原版 `KeyMapping`：游戏动作通过 Mixin 和客户端入口接管；唯一例外是“手柄按键映射键盘按键”，它通过合成键盘事件复用原版 `KeyboardHandler`。
- 驱动优先级：`auto` 时 **SDL3 → GLFW 回退**；当前 jar 只内嵌 Windows x64 的 SDL3 桥。
- 保持组件化：`InputComponent`、`RumbleComponent`、可选 `GyroComponent` / `TouchpadComponent` 相互独立。
- 当前仓库内的开发环境只完成了编译、打包和静态/字节码校验，没有图形 Minecraft 客户端，**不能替代真实客户端回归测试**。实机验证清单见第 10 节。
- 当前版本最终 jar 已放在 `dist/`；修改原生桥时必须重新编译对应平台的库并重新打包 jar。

---

## 1. 项目概览

| 项目 | 值 |
| --- | --- |
| modId | `mcgamepad` |
| 包名 | `com.mcgamepad` |
| Minecraft | Java 版 1.20.1 |
| Forge | 47.x（工程基于 47.2.0） |
| Java | 17 |
| 映射 | official 1.20.1 |
| 许可证 | MIT |
| 原生桥许可证 | SDL3 zlib（`native/LICENSE-SDL3.txt`） |
| 源码规模 | 43 个 Java 文件、6 个资源文件、1 个 C 原生桥文件 |

工程基于 Forge MDK 1.20.1-47.2.0，通过 `DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)` 只在客户端注册逻辑。

---

## 2. 构建与发布

### 2.1 构建

需要 JDK 17：

```bash
bash gradlew --no-daemon build
```

如果文件系统支持可执行位，也可以使用 `./gradlew build`。

- 产物：`build/libs/mcgamepad-<version>.jar`
- 当前版本产出的文件：`build/libs/mcgamepad-1.9.1.jar`
- 构建完成后，将产物复制到 `dist/mcgamepad-1.9.1.jar`，并更新本文档和 README 中的版本号/哈希。
- 首次构建需要联网下载 Forge/Minecraft 依赖、MCP 环境和 Gradle 插件；依赖仓库包括 MinecraftForge Maven、Maven Central、Minecraft Libraries 和 SpongePowered Maven。
- 如果构建时出现下载超时或网络错误，先解决网络再重试，不要通过修改依赖版本来绕过。
- 构建日志中的 `MixinGradle did not locate the diffplug APT plugin` 是已知提示，当前不影响构建和 refmap 生成。

### 2.2 版本发布约定

版本升级时至少同步：

1. `gradle.properties` 的 `mod_version`；
2. 重新构建并复制 `dist/mcgamepad-<version>.jar`；
3. `README.md` 的当前版本、安装包路径和构建产物说明；
4. 本文档的版本号、jar 哈希、版本历史和验证状态；
5. 如有原生桥改动，重新编译 `native/prebuilt/<platform>/` 下的库。

---

## 3. 目录结构

```text
.
├─ README.md                          使用说明
├─ HANDOFF.md                         本开发交接文档
├─ LICENSE                            MIT 许可证
├─ build.gradle                       ForgeGradle + MixinGradle 构建脚本
├─ gradle.properties                  版本、MC/Forge 和 mod 属性
├─ settings.gradle                    插件仓库配置
├─ gradlew / gradlew.bat              Gradle wrapper
├─ gradle/wrapper/                    Gradle 8.1.1 wrapper
├─ dist/
│  └─ mcgamepad-1.9.1.jar             当前可安装 jar
├─ native/
│  ├─ sdl3_bridge.c                   SDL3 Gamepad API 的 JNI 桥
│  ├─ CMakeLists.txt                  原生库构建配置
│  ├─ build.sh                        Linux/macOS 构建脚本
│  ├─ README.md                       原生桥构建说明
│  ├─ LICENSE-SDL3.txt                SDL3 许可证
│  └─ prebuilt/windows-x86_64/
│     └─ gamepadsdl3.dll              预编译 Windows x64 静态链接 SDL3 桥
└─ src/main/
   ├─ java/com/mcgamepad/
   │  ├─ MCGamepadMod.java            @Mod 入口
   │  ├─ api/                         组件、按钮/轴、绑定、设备、驱动接口
   │  ├─ config/                      GamepadConfig、GamepadAction
   │  ├─ driver/
   │  │  ├─ GamepadDriverManager.java 驱动选择和回退
   │  │  ├─ sdl3/                     SDL3 驱动、组件、JNI、原生库加载
   │  │  └─ glfw/                     GLFW 回退驱动和空震动组件
   │  ├─ input/                       GamepadService、InputMode、StickMath
   │  ├─ client/                      运行时、游戏/界面控制、设置、HUD、键盘映射、辅助瞄准
   │  └─ mixin/                       KeyboardInput / MouseHandler / LocalPlayer Mixin
   └─ resources/
      ├─ META-INF/mods.toml           Forge 元数据
      ├─ META-INF/accesstransformer.cfg
      ├─ mcgamepad.mixins.json
      ├─ pack.mcmeta
      └─ assets/mcgamepad/lang/{en_us.json,zh_cn.json}
```

---

## 4. 总体运行流程

1. `MCGamepadMod`（`@Mod`）只在客户端调用 `ClientBootstrap.register()`。
2. `ClientBootstrap.register()`：
   - 注册 `RegisterGuiOverlaysEvent`（HUD 叠加层）；
   - 注册 `RegisterKeyMappingsEvent`，添加默认 **F8** 的 `key.mcgamepad.settings`；
   - 把 `ClientForgeEvents` 注册到 Forge 主事件总线。
3. 客户端首次 tick 时 `ClientRuntime` 懒初始化：
   - `GamepadConfig.load(config/mcgamepad.json)`；
   - `GamepadService.init(config)`，`GamepadDriverManager` 按优先级启动 SDL3/GLFW；
   - 创建 `GameplayController`、`ScreenNavigator`、`KeyboardMappingController`、`EnvironmentRumbleController`、`AimAssistController`。
4. 每 tick（`ClientTickEvent.Start`）：
   - `ClientRuntime.onClientTick()` 轮询设备、检测输入模式、更新环境震动、在游戏进行中检测辅助瞄准开关切换，然后分发游戏动作/界面导航/键盘映射；
   - 保存上一 tick 的 `processedState`；
   - `ClientForgeEvents` 同时消费 F8 打开设置。
5. 每帧 `MouseHandler.turnPlayer()` 的 Mixin 调用 `ClientRuntime.onTurnPlayer()`：
   - 轮询手柄、应用自动模式切换；
   - 只有在玩家推动右摇杆时，才把本帧 yaw/pitch 增量乘以辅助瞄准返回的减速乘数；
   - 右摇杆无输入时直接返回，辅助瞄准不会移动视角。
6. 原版输入接管点：
   - `KeyboardInputMixin`：`KeyboardInput.tick` 末尾把摇杆输入与键盘输入合并；
   - `MouseHandlerMixin`：每帧视角和鼠标移动/模式切换检测；
   - `LocalPlayerMixin`：重定向 `aiStep` 中两处 `KeyMapping.isDown()`，把冲刺开关接入原版冲刺判断。

输入模式：

- 手柄按钮/轴超过 `deadzone` → 切到 `GAMEPAD`；
- 真实键盘按键、鼠标按键、滚轮、位移超过 2px 的鼠标移动 → 切到 `KEYBOARD_MOUSE`；
- 合成键盘映射按键不会触发模式切换（`ClientRuntime.syntheticKeyboardDepth` 保护）。

---

## 5. 功能与行为

### 5.1 游戏内动作

默认 Xbox 布局：

| 动作（`GamepadAction`） | 默认绑定 | 行为 |
| --- | --- | --- |
| 跳跃 `JUMP` | A | 与键盘跳跃合并 |
| 潜行 `SNEAK` | B | 按住，与原版潜行合并 |
| 攻击/挖掘 `ATTACK` | RT | 点按调用 `mc.startAttack()`；长按对实体在攻击冷却完成后自动继续攻击，方块持续挖掘；初始按下震动 |
| 使用/放置 `USE` | LT | 调用 `mc.startUseItem()`，有 `useDelay = 4` 节流；按住使用、松开 `releaseUsingItem` |
| 打开背包 `INVENTORY` | X | `InventoryScreen` 或服务器控制背包时 `sendOpenInventory()` |
| 丢弃 `DROP` | Y | `player.drop(false)` + 挥手 |
| 冲刺开关 `SPRINT` | L3 | 切换 `sprintToggled`；切换时震动 |
| 暂停 `PAUSE` | Start | `mc.pauseGame(false)` |
| 聊天 `CHAT` | Back | `mc.openChatScreen("")` |
| 上一格 `HOTBAR_PREV` | LB | 循环修改 `inventory.selected` |
| 下一格 `HOTBAR_NEXT` | RB | 循环修改 `inventory.selected` |
| 辅助瞄准开关 `AIM_ASSIST` | R3 | 切换辅助瞄准总开关并弹出 actionbar 提示 |

- 动作绑定在配置 `bindings` 中，用按钮/扳机 token 表示；可以留空。
- 游戏视角：右摇杆输入经径向死区缩放后，通过 `LocalPlayer.turn` 应用；`lookSensitivity` 控制转速，默认 720，范围 10–1440。注意 1.20.1 的 `Entity.turn(double, double)` 内部会对传入值乘以 0.15，调整代码时不要假设传入值就是最终角度。
- 输入模式切换和打开界面会调用 `GameplayController.onModeChanged/onScreenOpen`，重置冲刺并释放攻击/使用状态。

### 5.2 界面与容器

- **普通界面**（设置、暂停、标题等）：
  - 十字键/左摇杆 → 方向键焦点导航，带初始延迟和重复间隔；
  - A → 合成 Enter；
  - B / Start → 合成 Esc；`shouldCloseOnEsc()` 为 false 时直接 `onClose()`；
  - 聚焦滑条时会设置 `AbstractSliderButton.canChangeValue = true`（通过 AT 放开），左右键可调节；
  - 自动为首个可用控件补焦点；
  - 界面打开时按 LB/RB 尝试翻页，右摇杆上下发送 `mouseScrolled`。
- **容器/背包界面**：
  - 方向键/左摇杆用空间就近算法移动槽位光标，`selectedSlotIndex()` 供 overlay 高亮；
  - A → `PICKUP`，X → `QUICK_MOVE`，Y → `THROW`，通过 `mc.gameMode.handleInventoryMouseClick(...)` 执行；
  - B / Start 关闭；
  - **LB/RB 翻页**：在 `screen.children()` 中查找标签为 `<` / `>` 的可见可用 `AbstractButton`，调用 `onPress()`；找不到时发送 PageUp/PageDown 合成键；
  - **右摇杆滚动**：调用 `screen.mouseScrolled(mouseX, mouseY, ±1)`；容器用 GUI 中心坐标，普通界面用屏幕中心；重复间隔为 `max(50, uiRepeatDelayMs)`。
- **聊天界面**：可打开、发送、关闭；聊天文本输入仍需要物理键盘。
- 容器槽位移动/点击、访问界面时会给震动（见 5.7）。
- 只有检测到 `<`/`>` 按钮才显示翻页提示，只有界面重写 `mouseScrolled` 才显示滚动提示。
- 不响应 `<`/`>`、PageUp/PageDown 或 `mouseScrolled` 的第三方 Mod 界面需要单独适配。

### 5.3 设置界面（`GamepadSettingsScreen`）

打开方式：

1. 暂停菜单中的“手柄设置”按钮；
2. 手柄模式下暂停界面按 **Back**；
3. 键盘默认 **F8**（可在原版按键设置中修改，分类“手柄适配”）；
4. 设置界面可从参数页切换到动作绑定页、键盘映射页和辅助瞄准页。

页面（`GamepadSettingsScreen.Page`）：

- **参数页 `PARAMS`**
  - 视角灵敏度：10–1440，默认 720；
  - 摇杆死区：5%–80%，默认 18%；
  - 界面死区：5%–95%，默认 40%；
  - 菜单重复间隔：30–1000ms，默认 110ms；
  - 震动强度：0%–200%，默认 100%；
  - 反转 Y 轴：开/关；
  - 导航按钮：按键绑定… / 键盘映射… / 辅助瞄准… / 测试震动（400ms，0.6/0.4）；
  - 底部：恢复默认 / 完成。
  - 滑条修改即时生效并自动保存。
- **辅助瞄准页 `AIM`**
  - 从参数页的“辅助瞄准…”按钮进入；
  - 辅助瞄准强度滑块：0%–300%，默认 100%，5% 步进；
  - 三个独立类别开关：辅助瞄准·敌对 / 辅助瞄准·玩家 / 辅助瞄准·中立，默认全开；
  - 总开关由游戏内 R3 切换，不在本页提供独立按钮；
  - 底部：返回（回参数页）/ 完成。
- **动作按键页 `BINDINGS`**
  - 12 个动作，两列布局，每行“动作绑定按钮 + 清除按钮”；
  - 点击动作后进入捕获，按手柄按钮/扳机绑定；Start/Esc 取消；
  - 冲突自动交换；如果目标动作原本未绑定，冲突动作也变为未绑定；
  - 清除按钮写空绑定；未绑定显示“未绑定”。
- **键盘映射页 `KEYBOARD`**
  - 17 个手柄来源：ABXY、LB/RB、LT/RT、L3/R3、十字键四向、Back、Start、Guide；
  - 点击来源后按物理键盘按键完成映射；Esc 取消，纯修饰键/未知键忽略；
  - 映射保存在 `keyboardMappings`，通过 `KeyboardHandler.keyPress(windowHandle, keyCode, scanCode, action, 0)` 合成按下/松开；
  - 只在界面未打开、游戏进行中、mode=GAMEPAD 时生效；打开界面/切回键鼠/离开游戏会 `releaseAll`，防止卡键；
  - 多个来源可映射到同一键盘键（运行时按键集合按 GLFW key code 去重）；
  - 若映射键打开了界面，中断本轮并下一 tick 释放；
  - 不产生 `charTyped`，不向聊天框插入字符。
- 设置界面自带焦点高亮和文字提示；不显示 HUD 提示覆盖层；Esc 在非参数页返回参数页。
- 恢复默认会重置参数、默认动作绑定、辅助瞄准开关/类别/强度并清空键盘映射，但保留 `driver` 选择。

### 5.4 辅助瞄准（`AimAssistController`）

设计目标：**输入减速辅助，不是自动瞄准/硬锁定**。只对玩家原始右摇杆视角输入做乘法修正，绝不朝目标自动旋转。

开关：

- 默认绑定 R3（`GamepadAction.AIM_ASSIST`），可在动作绑定页重绑或清空；
- `AimAssistController.tick()` 在 `ClientRuntime.onClientTick()` 的游戏进行中分支里检测按下边沿；
- 每次按下切换 `config.aimAssistEnabled`，保存配置，并通过 `Gui.setOverlayMessage` 显示 actionbar 提示 `mcgamepad.aim_assist.on/off`（“辅助瞄准：开/关”）；
- 长按不会重复切换，需要松开再按；容器/设置界面打开时不会切换；
- 清空“辅助瞄准”绑定时 `GamepadConfig.setBinding` 会把 `aimAssistEnabled` 置为 `false`；
- `aimAssistEnabled` 默认 `false`，保存在配置中；HUD 提示显示当前开/关，三个类别全关时隐藏该提示。

目标筛选（仅在总开关开启、强度 > 0 时）：

1. `player.hasLineOfSight(entity)`：与玩家之间无方块遮挡；
2. 距离：`entity.position()` 到 `player.position()` 的平方距离 <= `10 * 10`，即以玩家位置为中心半径 **10 格**；超过 10 格直接跳过；
3. 视角：从玩家眼睛到目标碰撞箱中心的方向与视线方向的夹角在 **15° 半角**内（通过 dot >= cos 15° 判断）；
4. 存活且非自己；玩家目标排除旁观模式；死亡目标排除；
5. 目标类别：
   - 玩家：`Player`，`aimAssistPlayers` 控制；
   - 中立：`NeutralMob`（Enderman、狼、蜜蜂、北极熊、铁傀儡、僵尸猪灵等）以及其余非敌对 `Mob`（包含动物、村民等被动生物），`aimAssistNeutral` 控制；
   - 敌对：`Enemy` 或 `MobCategory.MONSTER`，`aimAssistHostile` 控制；
   - `NeutralMob` 在敌对判断之前处理，所以 Enderman 等归入中立；
6. 多个目标时选择最接近屏幕中心的（最大 dot）。

减速公式（`lookInputMultiplier`）：

```text
closeness = clamp((dot - cos15°) / (1 - cos15°), 0, 1)
reduction = 0.4 * aimAssistStrength * closeness
multiplier = clamp(1 - reduction, 0.1, 1.0)
```

- `aimAssistStrength` 范围 0.0–3.0（0%–300%），默认 1.0；
- 100% 时目标正对准星的中心乘数为 0.6（降低 40%）；15° 窗口边缘恢复 1.0；
- 0% 不减速；300% 时中心最多降到 0.1（降低 90%，硬下限 0.1 防止完全锁死）；
- 乘数只乘以 `ClientRuntime.onTurnPlayer()` 中玩家原本的 yaw/pitch 增量，不改变方向、不计算目标方向角、不调用 `player.turn`、不直接改 yaw/pitch；
- 右摇杆无输入时 `StickMath.deadzoneScale` 为 0，`onTurnPlayer` 在调用辅助瞄准前直接返回，所以不会自行移动视角；
- 辅助瞄准不会发送数据包，也不会触发震动。

已知取舍：

- 15° 窗口、10 格距离、0.1 最低乘数是固定常量，没有设置项；强度滑块可调。
- 中立类别包含被动/非敌对生物，不需要时可单独关闭。
- 混合生物（例如白天不主动攻击的蜘蛛）仍按原版 `Enemy` 类型归入敌对，不按当天攻击性动态分类。

### 5.5 文字提示与 HUD

- HUD 提示全部为纯文字（`HintRenderer`），例如 `[A] 跳跃`、`[RT] 攻击`；无图标图片。
- 只有 `mode == GAMEPAD` 时显示；切回键鼠后自动隐藏；由 `config.showHints` 控制。
- 默认 **Page Down** 切换 `showHints`，状态保存，actionbar 显示“按键提示：开/关”。
- 游戏内提示包含 `[R3] 辅助瞄准：开/关`；三个目标类别开关全关时不显示该项。
- 容器界面提示包含 A 拿取/放置、X 快速转移、Y 丢弃、B 返回、十字键移动、条件性的 `[LB/RB] 翻页`、`[右摇杆] 上下滑动`。
- 普通界面显示焦点高亮、确认/返回提示；暂停界面额外显示 Back 打开设置。
- 参数页“测试震动”按钮始终触发（无论是否手柄模式），强度经过 `rumbleStrength` 缩放。
- 设置界面自己绘制焦点高亮，不使用 HUD 覆盖层。

### 5.6 震动反馈

统一入口：`ClientRuntime.rumble(mc, low, high, durationMs)`。

- 乘以 `config.rumbleStrength`（0–2，默认 1）；
- 缩放后高低频限制在 0–1；
- 时长不随强度变化；
- 强度为 0 时发送 `(0,0,0)` 停止请求。

基础参数（100% 强度时）：

| 场景 | 低频 | 高频 | 时长 |
| --- | --- | --- | --- |
| 按下攻击 RT | 55% | 20% | 140 ms |
| 按下使用/放置 LT | 30% | 10% | 100 ms |
| 切换冲刺开关 L3 | 25% | 10% | 80 ms |
| 打开背包 X | 20% | 5% | 80 ms |
| 容器槽位移动 | 12% | 4% | 35 ms |
| 容器点击槽位 | 18% | 6% | 50 ms |
| 扣血（生命值下降） | 60% | 35% | 150 ms |
| 高空落地（约 >= 3 格下落） | 50% | 30% | 140 ms |
| 进入水中 | 25% | 15% | 90 ms |
| 浮出水面 | 30% | 15% | 90 ms |
| 设置页“测试震动” | 60% | 40% | 400 ms |

`EnvironmentRumbleController`：

- 只在 `mode == GAMEPAD` 时 tick，否则 reset；
- 扣血：每 tick 比较 `getHealth()`，下降超过 0.01 触发；
- 高空落地：离地期间累计 `player.fallDistance` 最大值（水中、鞘翅、旁观、创造飞行、攀爬时不累计），落地且 `maxAirFallDistance >= 3.0` 时触发；
- 入水：`isInWater()` false→true；
- 出水：`isUnderWater()` true→false 且 `isInWater()` 仍为 true；
- 长按攻击/使用只在初始按下触发；自动连续攻击不重复震动；
- 扣血检测覆盖所有生命值下降（包括命令、药水等），不仅是生物伤害；
- `Sdl3RumbleComponent` 构造时调用 `nativeHasRumble()` 查询 `SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN`，不支持时 `isSupported()==false`；`GamepadService.rumble` 只对支持震动的设备调用；失败日志（`mcgamepad-rumble`）每个设备只记录一次。

### 5.7 轴/按钮映射

- `Button` 顺序与 SDL_GamepadButton 前 15 项对齐：
  `SOUTH/EAST/WEST/NORTH/BACK/GUIDE/START/LEFT_STICK/RIGHT_STICK/LEFT_BUMPER/RIGHT_BUMPER/DPAD_UP/DPAD_DOWN/DPAD_LEFT/DPAD_RIGHT`
- `Axis` 顺序与 SDL_GamepadAxis 前 6 项对齐：
  `LEFT_X/LEFT_Y/RIGHT_X/RIGHT_Y/LEFT_TRIGGER/RIGHT_TRIGGER`
- 摇杆归一化到 `[-1, 1]`，扳机归一化到 `[0, 1]`；驱动内部完成归一化。
- `ButtonBinding` token：`a,b,x,y,lb,rb,lt,rt,start,back,guide,l3,r3,dpad_up,dpad_down,dpad_left,dpad_right`；同时接受别名（cross/circle/square/triangle、l1/r1、l2/r2 等）；
- `parseOrNull` 把空串/`none`/`unbound` 解析为 null；非法 token 抛 `IllegalArgumentException`。

---

## 6. 配置文件

路径：游戏目录 `config/mcgamepad.json`（`FMLPaths.CONFIGDIR`）。首次加载会创建/补全并保存；设置界面修改即时写回；手工编辑后需重启客户端。

完整字段：

```json
{
  "driver": "auto",
  "deadzone": 0.18,
  "lookSensitivity": 720.0,
  "invertLookY": false,
  "aimAssistEnabled": false,
  "aimAssistStrength": 1.0,
  "aimAssistHostile": true,
  "aimAssistPlayers": true,
  "aimAssistNeutral": true,
  "showHints": true,
  "rumbleStrength": 1.0,
  "uiDeadzone": 0.4,
  "uiInitialRepeatDelayMs": 380,
  "uiRepeatDelayMs": 110,
  "bindings": {
    "jump": "a",
    "sneak": "b",
    "attack": "rt",
    "use": "lt",
    "inventory": "x",
    "drop": "y",
    "sprint": "l3",
    "pause": "start",
    "chat": "back",
    "hotbar_prev": "lb",
    "hotbar_next": "rb",
    "aim_assist": "r3"
  },
  "keyboardMappings": {
  }
}
```

语义：

- `driver`：`auto`（SDL3 优先，失败回退 GLFW）、`sdl3`、`glfw`（配置 `sdl3` 时不会自动回退，需要 `auto` 才回退）。
- `deadzone`：0.05–0.8，默认 0.18；摇杆/扳机输入死区，也用于右摇杆滚动死区。
- `lookSensitivity`：10–1440，默认 720；右摇杆视角转速，不依赖鼠标灵敏度。实际角度还会经过原版 `Entity.turn` 的 0.15 缩放。
- `invertLookY`：反转右摇杆垂直视角。
- `aimAssistEnabled`：辅助瞄准总开关，默认 `false`；R3 切换并保存，actionbar 提示；清除动作绑定会关闭。
- `aimAssistStrength`：0.0–3.0（0%–300%），默认 1.0；100% 为基准，0% 不减速，300% 中心最低 0.1。
- `aimAssistHostile` / `aimAssistPlayers` / `aimAssistNeutral`：三个独立类别开关，默认全开。
- `showHints`：文字按键提示开关；Page Down 可切换并保存。
- `rumbleStrength`：0–2（0%–200%），默认 1；只缩放震动强度，不改变时长。
- `uiDeadzone`：0.05–0.95，默认 0.4；界面左摇杆导航死区。
- `uiInitialRepeatDelayMs`：80–2000ms，默认 380；界面长按初始延迟。
- `uiRepeatDelayMs`：30–1000ms，默认 110；界面长按重复间隔及右摇杆滚动重复间隔（最低 50ms）。
- `bindings`：
  - 键名对应 `GamepadAction` 小写名；
  - 值 token 见 5.7；
  - `""`、`none`、JSON `null` 表示留空；
  - **某个键从 JSON 中完全省略时，加载时仍保留默认绑定**（`GamepadConfig.load` 先 `resetBindings()` 再逐项覆盖）；
  - 非法 token 会记录警告并使用默认绑定；
  - 设置界面“清除”按钮写出 `""`；
  - 加载与保存都会写出全部 12 个动作。
- `keyboardMappings`：键为手柄 token，值为 Minecraft `InputConstants` 键盘键名称（如 `key.keyboard.f5`）；加载时通过 `InputConstants.getKey` 校验为 `KEYSYM`；非法项跳过并记录警告；同一个键盘键可被多个来源映射；空值跳过。

`GamepadConfig.sanitize()` 会对数值做 clamp，非有限浮点数使用 fallback；如果 `AIM_ASSIST` 绑定为空，会强制 `aimAssistEnabled = false`。

---

## 7. 源码职责速查

### 根包

- `MCGamepadMod`：`@Mod` 入口，仅客户端调 `ClientBootstrap.register()`。

### `api/`

- `Axis` / `Button`：品牌无关的轴/按钮枚举，顺序对齐 SDL。
- `ButtonBinding`：绑定解析/序列化、按钮/扳机阈值判断。
- `InputComponent`：输入能力组件接口（按钮/轴）。
- `RumbleComponent`：震动能力组件接口。
- `GyroComponent` / `TouchpadComponent`：可选扩展能力接口。
- `GamepadDevice`：组合各组件的基础设备类。
- `GamepadDriver`：驱动接口。
- `InputState`：合并后的按钮/轴快照；`hasActivity` 检测模式切换，`isActive` 空值安全。

### `config/`

- `GamepadAction`：12 个可绑动作及默认 token/语言键。
- `GamepadConfig`：加载/保存 JSON、校验键盘映射、默认值、`setBinding`、`setKeyboardMapping`/`clearKeyboardMapping`、`resetDefaults`、`save()`、`anyAimAssistEnabled()`。

### `input/`

- `GamepadService`：管理 `GamepadDriverManager`，轮询设备、合并 `InputState`、转发震动；`activeDriver()` 日志信息。
- `InputMode`：`KEYBOARD_MOUSE` / `GAMEPAD`。
- `StickMath`：径向死区缩放（`deadzoneScale`）、单轴死区（`applyDeadzone`）、clamp。

### `driver/`

- `GamepadDriverManager`：按优先级尝试候选驱动；默认 SDL3 → GLFW；配置 `glfw` 只尝试 GLFW；`sdl3` 只尝试 SDL3。
- `sdl3/Sdl3Driver`：SDL 初始化、`nativeUpdate` 枚举/热插拔、打开设备、轮询、记录 `rumbleSupported`。
- `sdl3/Sdl3Device`：组合输入/震动/陀螺仪/触摸板组件。
- `sdl3/Sdl3InputComponent`：缓存 `nativeGetState` 结果。
- `sdl3/Sdl3RumbleComponent`：查询能力、调用 `nativeRumble`/`nativeRumbleTriggers`、失败日志一次。
- `sdl3/Sdl3GyroComponent` / `Sdl3TouchpadComponent`：可选能力封装。
- `sdl3/Sdl3Native`：JNI 方法声明。
- `sdl3/NativeLoader`：平台目录判断、系统属性/内嵌资源/系统库加载顺序、解压 DLL 到 `config/mcgamepad/natives`。
- `glfw/GlfwDriver`、`GlfwDevice`、`GlfwInputComponent`、`GlfwRumbleComponent`：GLFW 回退输入，不调用 `glfwInit`/`glfwTerminate`，震动为空实现。

### `client/`

- `ClientBootstrap`：客户端注册入口；F8 KeyMapping（默认 F8，分类 `mcgamepad`）；HUD overlay 注册。
- `ClientForgeEvents`：ClientTickEvent（先 `ClientRuntime.onClientTick`，再消费 F8）、键鼠活动事件、ScreenEvent 渲染/按键/鼠标事件、PauseScreen Init.Post 插入“手柄设置”按钮（尝试底部/顶部空位，避免与已有控件重叠）。
- `ClientRuntime`：
  - 字段/初始化：config、service、gameplay、navigator、keyboardMappings、environmentRumble、aimAssist、mode、processedState；
  - `onClientTick()`：轮询、模式切换、环境震动、辅助瞄准开关切换（游戏进行中）、屏幕/游戏分发、键盘映射分发/释放；
  - `onTurnPlayer()`：帧率右摇杆视角（`player.turn`，限制 delta <= 0.1s；`mouseHandler.isMouseGrabbed` 判断）；仅在右摇杆有原始输入时，把 `AimAssistController.lookInputMultiplier()` 返回的 0.1–1.0 乘数乘以本次 yaw/pitch 增量；
  - `applyMovement()`：手柄摇杆与原版键盘输入合并（键盘脉冲 + 摇杆，jumping/shiftKeyDown/方向布尔 OR）；
  - `gamepadSprintActive()`：`LocalPlayerMixin` 重定向调用点；
  - `rumble()`：统一倍率缩放；
  - `beginSyntheticKeyboard`/`endSyntheticKeyboard`/`isInjectingKeyboard`：阻止合成按键切回键鼠；
  - `toggleHints()`：PageDown 开关并保存。
- `GameplayController`：屏幕为空时的游戏动作；攻击、使用、背包、丢弃、暂停、聊天、快捷栏、冲刺开关。
- `ScreenNavigator`：容器槽位选择/点击；通用界面合成键导航；PauseScreen Back 打开设置；设置捕获分支；LB/RB 翻页和右摇杆滚动；槽位索引供 overlay 使用。
- `KeyboardMappingController`：每个 tick 根据 `keyboardMappings` + 当前 `InputState` 计算按下的键盘键集合；`keyPress` 合成按下/松开；`releaseAll` 在屏幕打开/键鼠模式/离开游戏时释放；按 GLFW key code 去重。
- `EnvironmentRumbleController`：扣血/落地/入水/出水检测；`lastPlayer`/`lastLevel` 用于切世界或换玩家时重置。
- `AimAssistController`：`tick()` 检测 R3 按下边沿并切换总开关/保存/显示 actionbar 提示；`lookInputMultiplier()` 按 5.4 节规则筛选目标并返回 0.1–1.0 的输入乘数；不修改玩家朝向，不调用 `turn`。
- `GamepadSettingsScreen`：四页设置界面（`PARAMS/BINDINGS/KEYBOARD/AIM`），`OptionSlider` 自定义滑条；参数页导航栏四个按钮；页面切换/恢复默认通过 `setScreen` 替换界面；动作捕获/键盘捕获状态；焦点高亮/提示绘制。
- `GamepadHudOverlay`：HUD（`screenHeight - 44` 处）+ `ScreenEvent.Render.Post` 屏幕提示/焦点高亮/容器槽位高亮；设置界面跳过 overlay；PauseScreen 追加 Back 设置提示；容器界面按能力追加翻页/滚动提示；检查 `showHints`。
- `HintRenderer`：纯文字排版 `[键名] 动作`，自动换行，半透明背景。

### `mixin/`

- `KeyboardInputMixin`：`@Inject` 到 `KeyboardInput.tick(ZF)V` TAIL → `ClientRuntime.applyMovement`。
- `MouseHandlerMixin`：`@Inject` 到 `turnPlayer` HEAD → `onTurnPlayer`；`onMove` HEAD → 鼠标位移阈值 > 2px 触发 `onMouseActivity`，阈值以下不切换输入模式。
- `LocalPlayerMixin`：两处 `@Redirect` `KeyMapping.isDown()`（ordinal 0/1）→ `ClientRuntime.gamepadSprintActive`。

### `resources/`

- `mods.toml`：Forge 元数据；forge/minecraft 依赖 side=BOTH（客户端逻辑由 DistExecutor 隔离）。
- `accesstransformer.cfg`：使用 **SRG 名称**（不是官方名）放开：
  - `Minecraft.startAttack` (`m_202354_`)、`startUseItem` (`m_91277_`)、`continueAttack` (`m_91386_`)、`openChatScreen` (`m_91326_`)；
  - `AbstractSliderButton.canChangeValue` (`f_263772_`)。
- `mcgamepad.mixins.json`：required，refmap `mcgamepad.refmap.json`，client mixins 三个。
- `pack.mcmeta`：资源包版本 15。
- `assets/mcgamepad/lang/en_us.json` / `zh_cn.json`：界面、动作、按键、提示、设置文本。新增文本时两边都要补。

---

## 8. 原生 SDL3 桥

- 源码：`native/sdl3_bridge.c`；JNI 符号与 `Sdl3Native` 一一对应。
- 关键函数：
  - `nativeInit`：Windows 在 `SDL_InitSubSystem(SDL_INIT_GAMEPAD)` 前默认设置 `SDL_HINT_JOYSTICK_RAWINPUT=0`（环境变量 `MCGAMEPAD_SDL_RAWINPUT=1` 时跳过）；初始化 Gamepad 子系统；
  - `nativeUpdate`：`SDL_PumpEvents()` + `SDL_UpdateGamepads()` + `SDL_GetGamepads`，维护设备列表、热插拔、打开新设备并尝试启用陀螺仪；
  - `nativeGetState`：15 按钮 + 6 轴（归一化）；
  - `nativeRumble` / `nativeRumbleTriggers`：调用 SDL 对应 API，输入 0..1 → 0..65535；
  - `nativeHasRumble`：`SDL_GetGamepadProperties` + `SDL_GetBooleanProperty(SDL_PROP_GAMEPAD_CAP_RUMBLE_BOOLEAN)`；
  - `nativeHasGyro`/`nativeSetGyroEnabled`/`nativeReadGyro`、触摸板查询/读取；
  - `nativeGetError`：返回 SDL 最近错误。
- Windows 预编译 DLL：`native/prebuilt/windows-x86_64/gamepadsdl3.dll`
  - 大小：4,509,047 字节；
  - SHA-256：`d6707d9c951da7a86e87106f24b1a88cef8fb7e55b261d9ea71864dd6b8269f4`；
  - MinGW-w64 x86_64 交叉编译，静态链接 SDL3 3.2.10 的 `libSDL3.a`、`-static-libgcc`；仅依赖系统 DLL；导出含 `Java_com_mcgamepad_driver_sdl3_Sdl3Native_nativeHasRumble` 等；
  - 重新编译需要重新准备 SDL3 3.2.10 源码/静态库、MinGW 和 Windows 版 `jni_md.h`；`native/README.md` 提供常规平台和 Windows 构建说明。
- 原生库查找顺序（`NativeLoader`）：
  1. 系统属性 `mcgamepad.sdl3.bridge` 指向的库路径；
  2. jar 内 `/assets/mcgamepad/natives/<platform>/<lib>`，解压到 `config/mcgamepad/natives/<platform>/`；
  3. 系统库 `gamepadsdl3`。
- 平台目录：`linux-x86_64`、`linux-aarch64`、`windows-x86_64`、`windows-aarch64`、`macos-x86_64`、`macos-aarch64`（由 `os.name` / `os.arch` 归一化）。
- 当前 jar 只内嵌 Windows x64 库；其他平台回退 GLFW（无震动、陀螺仪、触摸板）。
- `build.gradle` 的 `processResources` 会把 `native/prebuilt/<platform>/` 复制到 jar 的 `assets/mcgamepad/natives/<platform>/`。修改 C 源码后必须重新编译并重新打包，不能只改 Java。

---

## 9. 已知限制与风险

- 所有游戏内行为（设置界面、键鼠/手柄模式切换、键盘映射、震动、环境震动、容器翻页/滚动、辅助瞄准、Mixin 实际注入）都应在真实 Forge 1.20.1 客户端中按第 10 节清单复测；仓库环境只能做编译和静态校验。
- Xbox 震动修复基于 SDL 后端切换；若 `rumbleSupported=false` 或 `mcgamepad-rumble` 日志有失败，需要检查 SDL 驱动/HIDAPI Xbox 设置，或考虑 XInput 回退。
- 非 Windows 平台默认没有内嵌 SDL3，只能用 GLFW 输入；需要震动时需要自行构建原生库。
- 键盘映射只作用于手柄模式且无界面时；不产生字符输入；纯修饰键不能作为目标；部分依赖系统级按键状态的组合键可能不触发。
- 动作捕获中 Start 为取消保留，不能直接设为绑定键（可通过冲突交换间接指派）；界面导航键固定。
- 容器翻页/滚动依赖 `<`/`>` 按钮、PageUp/PageDown 或 `mouseScrolled` 标准机制；不响应这些的自定义 Mod 背包 UI 需要定向实现。
- 环境震动“扣血”按生命值下降判定，任何减血原因都会触发；高空落地使用客户端 `fallDistance` 最大值（>= 3 格），排除创造飞行/鞘翅/旁观/水中/攀爬；阈值/强度可按手感调整。
- 辅助瞄准：
  - 15° 半角窗口、以玩家位置为中心半径 10 格、0.1 最低输入乘数均为固定常量，未提供设置项；
  - 强度滑块 0%–300%，100% 为原基准（中心乘数 0.6），300% 最多降到 0.1；
  - 只做乘性减速，没有自动跟踪或自动转向；右摇杆无输入绝不移动视角；
  - 中立类别包含被动/非敌对生物；混合生物按 `Enemy` 类型归入敌对；
  - 目标需要无方块遮挡；
  - R3 默认绑定辅助瞄准，冲突时可在动作绑定页重绑或清空；清空绑定会关闭总开关。
- 高版本/旧版本 Forge 兼容性未验证；当前目标严格为 1.20.1 / 47.x / Java 17。
- 设置界面在非常矮的窗口高度下可能控件拥挤（参数页使用自适应行距，其他页按固定位置）。

---

## 10. 真实客户端验证清单

### 必须先验证

1. 将 `dist/mcgamepad-1.9.1.jar` 放入 `mods/`，启动 Forge 1.20.1；查看 `logs/latest.log`：
   - `Gamepad driver selected: sdl3` 或 `glfw`；
   - `SDL3 gamepad connected: ... rumbleSupported=...`（Xbox 手柄观察该值）；
   - `mcgamepad initialized: driver=..., devices=...`。
2. 手柄/键鼠模式自动切换是否正常；注意打开界面后按手柄唤醒可能同时触发界面动作（历史实现未做唤醒抑制）。
3. 设置界面（Pause 按钮 / Back / F8）能否打开；参数页各滑条、反转 Y、恢复默认、完成；辅助瞄准…子页面能否用方向键/左摇杆进入并调节强度/类别；动作绑定页清除与冲突交换；键盘映射页捕获与清除；页面切换焦点。
4. 手柄操作：移动/视角/攻击/使用/跳跃/潜行/背包/丢弃/冲刺/快捷栏/聊天/暂停；长按攻击行为。
5. 键盘映射：如 LB→F5、某键→E、某键→W/Space；确认不切回键鼠、界面中不触发、退出时无卡键。
6. 震动：设置页“测试震动”；Xbox 布局与 PS5 分别测试；查看能力日志与 `mcgamepad-rumble` 告警；必要时用 `MCGAMEPAD_SDL_RAWINPUT=1` 对比。
7. 环境震动：受伤/扣血、从高处落地、进入水中、浮出水面。
8. 背包翻页/滚动：
   - 创造模式物品栏：LB/RB 翻分页，右摇杆上下滚动物品列表；
   - 第三方背包 Mod：确认 `<`/`>` 按钮或 PageUp/PageDown、是否实现 `mouseScrolled`；不响应时需适配其 Screen。
9. 辅助瞄准：
   - 初始默认关闭；按一下 R3 弹出“辅助瞄准：开”，HUD 变为 `[R3] 辅助瞄准：开`；再按弹出“辅助瞄准：关”；长按不反复切换；重启后开关保持；
   - 容器/设置界面打开时按 R3 不切换；
   - 开启后完全松开右摇杆，把准星停在敌对/玩家/中立生物附近：视角完全不动；
   - 开启并推动右摇杆靠近目标（10 格内）：15° 窗口内灵敏度逐渐降低；100% 中心约 60%；0% 不减速；300% 中心约 10% 但仍能移开；离开窗口、超过 10 格或隔方块立即恢复 100%；
   - 参数页“辅助瞄准…”子页面用方向键/左摇杆进入，滑块按 5% 步进显示 0%–300%，修改后重启保持；三个类别开关分别只影响对应类别；
   - 动作绑定页把“辅助瞄准”改到其他按键或清空后，确认新按键/默认 R3 与新绑定状态一致；清空绑定同时关闭总开关；
   - 目标被击杀/消失/换世界后乘数恢复 1.0；旁观玩家、自己、死亡目标不被计入。

---

## 11. 修改指南

- **新增 Java 类/资源**：沿用 `api/driver/input/config/client/mixin` 分层，不要破坏纯客户端边界。
- **新增游戏动作**：
  1. 在 `GamepadAction` 添加枚举项（默认 token、语言键）；
  2. 在 `GameplayController` 处理动作（或新增独立控制器）；
  3. 在 `GamepadHudOverlay.GAMEPLAY_ACTIONS` 加入 HUD 提示（如需要）；
  4. 在 `en_us.json` / `zh_cn.json` 添加动作标签；
  5. 更新 README/HANDOFF 和默认配置示例。
- **新增配置字段**：
  1. 在 `GamepadConfig` 添加字段和默认值；
  2. 在 `load`/`save`/`resetDefaults`/`sanitize` 中同步；
  3. 在设置界面增加控件，即时保存；
  4. 更新 README/HANDOFF 的配置示例和字段说明；
  5. 考虑旧配置缺失字段时的默认值（布尔/数值 fallback）。
- **新增设置页面**：在 `GamepadSettingsScreen.Page` 添加枚举、`init()` 分支、`initXxx()`、`render()` hint 分支和导航按钮；注意 GUI 高度较小时的布局。
- **新增震动**：统一走 `ClientRuntime.rumble(mc, low, high, durationMs)`，这样自动获得整体强度缩放；不要直接调用驱动。
- **新增输入能力**：新增独立组件接口，在 `GamepadDevice` 上暴露，不为单个驱动修改公共接口。
- **修改 Mixin/AT**：AT 使用 SRG 名称；改 Mixin 目标前核对 1.20.1 官方映射并验证 refmap；Mixin 的 `defaultRequire: 1` 意味着目标不匹配会报错。
- **修改原生桥**：
  1. 改 `native/sdl3_bridge.c`；
  2. 同步 `Sdl3Native.java` 方法声明；
  3. 按 `native/README.md` 重新编译对应平台库到 `native/prebuilt/<platform>/`；
  4. 重新执行 Gradle 构建，检查 jar 内 `assets/mcgamepad/natives/` 已更新；
  5. 更新 handoff 中的 DLL 大小/哈希（如记录）。
- **不要做的事**：
  - 不要让游戏动作通过 KeyMapping 接管手柄输入（只有键盘映射例外）；
  - 不要伪造数据包或添加服务端逻辑；
  - 不要在右摇杆无输入时移动玩家视角（辅助瞄准当前硬性约束）；
  - 不要把辅助瞄准实现成朝向目标的旋转、硬锁定或每帧插值朝向目标；
  - 不要删除或覆盖用户备份文件（如果仓库外仍有个人备份）。
- 每次版本升级按第 2.2 节同步版本号、jar、哈希和文档。

---

## 12. 版本历史

- **1.0.0**：基础手柄层（SDL3 + GLFW 回退、组件化、模式切换、HUD、游戏/界面控制、图标提示）。
- **1.1.0**：游戏内设置界面（参数 + 动作绑定捕获）。
- **1.2.0**：灵敏度上限/默认值调整，提示改纯文字，Page Down 开关提示，删除图片图标资源。
- **1.3.0**：动作绑定可留空；键盘映射页与合成键盘事件；Xbox 布局手柄震动修复（Windows 默认禁用 SDL RawInput、能力查询、日志、测试按钮）、加长震动时长。
- **1.4.0**：整体震动强度倍率 `rumbleStrength`（0–200%）与参数页滑块。
- **1.5.0**：环境震动（扣血、高空落地、入水、出水）。
- **1.6.0**：容器/背包界面 LB/RB 翻页与右摇杆上下滚动。
- **1.7.0**：辅助瞄准初版（直接朝向目标吸附/锁定，行为不正确，后来被取代）。
- **1.7.1**：辅助瞄准重构为乘性输入减速辅助（按住 R3；不自动转向、无输入不移动）。
- **1.8.0**：辅助瞄准由长按改为 R3 开关切换，切换时 actionbar 提示，开关状态保存。
- **1.9.0**：设置界面新增“辅助瞄准…”子页面，提供 0%–300% 强度滑块（100% 为原基准）与三个目标类别开关；强度保存到 `aimAssistStrength`。
- **1.9.1**：辅助瞄准距离限制改为以玩家位置为中心半径 10 格，超过 10 格的目标不触发。
