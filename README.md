# 我的世界手柄适配 Mod（mcgamepad）

Minecraft Java 版 **1.20.1 / Forge 47.x / Java 17** 的**纯客户端**手柄输入层。
在不改服务端、不伪造数据包的前提下，让 Xbox 布局手柄（以及大多数使用标准布局的手柄）
完成移动、视角、攻击/使用、跳跃/潜行、背包与界面导航，并在手柄和键鼠之间自动切换 UI 提示。

## 功能

- **SDL3 优先驱动**：通过 JNI 桥调用 SDL3 手柄 API，支持输入、握柄双马达震动、扳机震动、
  陀螺仪、触摸板等高级能力；jar 已内嵌 Windows x64 的 SDL3 3.2.10 静态链接桥，
  其它平台可在构建原生桥后使用；内嵌库不可用时回退 GLFW。
- **GLFW 回退驱动**：SDL3 不可用时自动回退到 Minecraft 自带的 GLFW 手柄 API，
  仍可使用 Xbox 标准布局输入；回退实现不支持震动。
- **组件化抽象**：`InputComponent`（按钮/轴）与 `RumbleComponent`（震动）是独立接口，
  另设可选的 `GyroComponent`、`TouchpadComponent`；设备可以组合任意受支持的组件。
- **自动输入模式**：推动手柄会进入手柄模式；按键盘、点鼠标或移动鼠标会切回键鼠模式。
  手柄模式下显示带手柄按键图标的提示，切回键鼠后提示自动隐藏。
- **游戏内操作**：左摇杆移动、右摇杆视角、RT 攻击、LT 使用、A 跳跃、B 潜行、
  X 打开背包、Y 丢弃、L3 冲刺开关、LB/RB 快捷栏、Back 聊天、Start 暂停。
- **界面导航**：容器界面用方向键/左摇杆移动槽位，支持拿取/放置、快速移动、丢弃、关闭；
  设置等普通界面复用原版焦点导航，滑条支持左右调节；聊天可打开、发送与关闭。
- **游戏内设置界面**：暂停菜单中的“手柄设置”按钮、手柄 Back 键（暂停界面）或键盘 F8 打开；
  可调节灵敏度、死区、反转 Y、菜单重复延迟，并逐项重绑游戏动作按键；修改即时生效并自动保存。
- **纯客户端**：没有服务端逻辑、没有自定义网络包；只调用原版客户端入口执行正常动作。

## 构建

需要 Java 17。工程基于 Forge MDK 1.20.1-47.2.0，使用 Gradle 8.1.1 wrapper。

```bash
# 普通桌面环境
./gradlew build

# 如果文件系统不支持可执行位（如部分 Android 共享目录）
bash gradlew build
```

产物：`build/libs/mcgamepad-1.1.0.jar`。
首次构建需要联网下载 Forge/Minecraft 依赖并建立 MCP 环境，耗时较长。

## 安装

1. 将 `build/libs/mcgamepad-1.1.0.jar` 放入客户端 `mods/`（Forge 1.20.1）。
2. 连接手柄（Xbox、PlayStation、Switch Pro 等有标准映射的手柄）。
3. 推动手柄即进入手柄模式；按键盘或移动鼠标会切回键鼠模式。
4. 首次运行生成 `config/mcgamepad.json`。

本 Mod 只在客户端生效；装在服务端也不会改变游戏逻辑。

## 默认手柄布局（Xbox 命名）

| 操作 | 手柄 |
| --- | --- |
| 移动 | 左摇杆 |
| 视角 | 右摇杆 |
| 攻击 / 挖掘（长按连续攻击） | RT |
| 使用 / 放置 | LT |
| 跳跃 | A |
| 潜行（按住） | B |
| 打开背包 | X |
| 丢弃物品 | Y |
| 冲刺开关 | 按下左摇杆（L3） |
| 快捷栏上一格 / 下一格 | LB / RB |
| 打开聊天 | Back（View） |
| 暂停 / 菜单 | Start（Menu） |

### 界面操作

| 操作 | 手柄 |
| --- | --- |
| 容器内移动槽位光标 | 十字键 / 左摇杆 |
| 拿取 / 放置（PICKUP） | A |
| 快速转移（QUICK_MOVE） | X |
| 丢弃物品（THROW） | Y |
| 关闭容器 / 返回 | B 或 Start |
| 普通界面移动焦点 | 十字键 / 左摇杆 |
| 确认按钮 / 开关 | A（合成 Enter） |
| 调节滑条 | 焦点在滑条上时按左 / 右 |
| 返回上一级 | B / Start（合成 Esc） |
| 打开手柄设置 | 暂停界面按 Back |

## 游戏内设置界面与配置文件

打开方式：

- 游戏中打开暂停菜单，点击“手柄设置”按钮；
- 手柄模式下在暂停界面按 Back（View）键；
- 默认按键盘 **F8**（可在原版“控制 → 按键绑定 → 手柄适配”中修改）。

参数页可以调节视角灵敏度、摇杆死区、界面死区、菜单重复间隔和反转 Y 轴；按键页可以逐项重新绑定游戏动作键。点击某个动作后按下新手柄按键即可绑定；与已有动作冲突时会自动交换两者绑定。按 Start 或 Esc 取消绑定，按 B 或 Esc 返回上一层。

所有修改会立即生效并自动写入 `config/mcgamepad.json`。

配置文件完整示例：

```json
{
  "driver": "auto",
  "deadzone": 0.18,
  "lookSensitivity": 160.0,
  "invertLookY": false,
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
    "hotbar_next": "rb"
  }
}
```

- `driver`：`auto`（默认，SDL3 优先、失败回退 GLFW）、`sdl3`、`glfw`。
- `lookSensitivity`：视角最大转速（度/秒）；手柄视角不依赖鼠标灵敏度。
- 绑定值：`a,b,x,y,lb,rb,lt,rt,start,back,guide,l3,r3,dpad_up,dpad_down,dpad_left,dpad_right`。
- 手动编辑配置文件后需要重启客户端；通过游戏内设置界面修改则即时生效。

## SDL3 原生桥

SDL3 驱动与 JNI 桥源码位于 `native/`（`sdl3_bridge.c`、`CMakeLists.txt`、`build.sh`）。
jar 已包含 `native/prebuilt/windows-x86_64/gamepadsdl3.dll`（静态链接 SDL3 3.2.10）；
Linux、macOS 等其它平台需要按下面的步骤自行构建，或直接使用 GLFW 回退。

构建 SDL3 桥（需要 JDK 17、CMake、C 编译器和 SDL3 3.2+ 开发包）：

```bash
cd native
bash build.sh
cd ..
bash gradlew build
```

`build.sh` 会把产物复制到 `native/prebuilt/<platform>/`，打 jar 时 `build.gradle`
会自动复制到 `assets/mcgamepad/natives/<platform>/`。
也可以不内嵌：构建出 `libgamepadsdl3.so` / `gamepadsdl3.dll` / `libgamepadsdl3.dylib` 后，
启动 JVM 时加 `-Dmcgamepad.sdl3.bridge=/绝对路径/<库文件>`，并确保 SDL3 运行时
（`libSDL3.so` / `SDL3.dll` / `libSDL3.dylib`）可加载。如果 CMake 找到 `SDL3::SDL3-static`，
桥会优先静态链接 SDL3，无需单独安装运行时。

当前 JNI 桥暴露的能力：

- `nativeGetState`：15 个按钮 + 6 个轴；
- `nativeRumble` / `nativeRumbleTriggers`：握柄与扳机震动；
- `nativeHasGyro` / `nativeSetGyroEnabled` / `nativeReadGyro`：陀螺仪（手柄支持时）；
- 触摸板数量与触控点查询（PS4/PS5 等手柄）。

GLFW 回退只提供输入组件和空的震动组件。

## 代码结构

```
src/main/java/com/mcgamepad/
├── MCGamepadMod.java                  @Mod 入口（仅 Dist.CLIENT 注册客户端逻辑）
├── api/
│   ├── Button.java / Axis.java        标准化按钮与轴（顺序对齐 SDL3）
│   ├── InputComponent.java            输入能力组件
│   ├── RumbleComponent.java           震动能力组件
│   ├── GyroComponent.java / TouchpadComponent.java  可选的扩展能力
│   ├── GamepadDevice.java             组合各能力的设备
│   ├── GamepadDriver.java             后端驱动接口
│   ├── InputState.java / ButtonBinding.java  合并状态与可配置绑定
├── driver/
│   ├── GamepadDriverManager.java      SDL3 优先、失败回退 GLFW
│   ├── sdl3/                          SDL3 驱动、组件、JNI 声明与本地库加载
│   └── glfw/                          GLFW 回退驱动与空震动组件
├── input/                             GamepadService、输入模式、死区工具
├── config/                            JSON 配置与动作枚举
├── client/
│   ├── ClientRuntime.java             模式切换、每 tick / 每帧分发
│   ├── GameplayController.java        游戏内动作
│   ├── ScreenNavigator.java           容器与通用界面导航
│   ├── HintRenderer.java / GamepadHudOverlay.java  图标提示与高亮
│   ├── ClientForgeEvents.java / ClientBootstrap.java
├── mixin/
│   ├── KeyboardInputMixin.java        手柄模式下覆盖键盘移动输入
│   ├── MouseHandlerMixin.java         每帧视角与鼠标活动检测
│   └── LocalPlayerMixin.java          手柄冲刺判断

src/main/resources/
├── META-INF/mods.toml
├── META-INF/accesstransformer.cfg     只放开必要的私有客户端入口
├── mcgamepad.mixins.json
└── assets/mcgamepad/                  语言与手柄按键图标
```

## 设计说明

- **不依赖 KeyMapping 处理手柄输入**：移动由 `KeyboardInputMixin` 覆盖 `Input`，
  视角直接转 `LocalPlayer`，攻击/使用调用 Minecraft 的私有入口（经访问转换器放开），
  界面导航直接向 `Screen` 发送合成按键事件。唯一与 KeyMapping 交互的地方是
  `LocalPlayer.aiStep` 中的冲刺键判断，手柄模式下由 Mixin 替换。
- **组件化**：新增能力（例如背键、灯效）只需新增组件接口并在设备上暴露，
  不需要修改现有输入/震动实现；SDL3 与 GLFW 是 `GamepadDriver` 的两种实现。
- **纯客户端**：没有服务端修改、没有自定义数据包、没有新增方块/物品/实体。
- **模式检测**：手柄按钮或轴超过死区即进入手柄模式；键盘按键、鼠标按键、滚轮、
  以及位移超过 2 像素的鼠标移动会切回键鼠模式。

## 已知限制

- jar 只内嵌 Windows x86_64 的 SDL3 原生桥；其它平台默认没有 SDL3 库（会回退 GLFW）。
  GLFW 回退可以使用输入，但没有震动、陀螺仪与触摸板。Linux / macOS 可按 `native/README.md` 中的说明构建。
- 手柄模式下聊天输入文字仍需要键盘；手柄可以打开、发送、关闭聊天。
- 容器界面目前只支持槽位导航；部分界面的额外按钮（如配方书、创造物品栏分页）没有映射，
  这些界面可用键鼠操作。
- 打开背包使用原版 `InventoryScreen`；服务器控制背包时走原版 `sendOpenInventory()` 流程。
- 冲刺是 L3 开关；切换输入模式或打开界面时会重置。
- 设置界面的按键捕获中 Start 用于取消，不能直接选择 Start 作为绑定键；界面导航键位目前仍固定，设置界面只重绑游戏内动作键。

## 许可

MIT。Minecraft 与 Forge 相关代码遵循各自的许可。
