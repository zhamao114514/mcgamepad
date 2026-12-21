# Gamepad Support（mcgamepad）

一个面向 **Minecraft Java 版 1.20.1 / Forge 47.x / Java 17** 的**纯客户端**手柄支持 Mod。  
它让 Xbox 布局手柄及其他标准布局手柄完成移动、视角、战斗、交互、背包/容器操作，并提供键鼠与手柄之间的自动提示切换、震动反馈、键盘按键映射和辅助瞄准。

- **modId**：`mcgamepad`
- **包名**：`com.mcgamepad`
- **当前版本**：1.9.1
- **可安装文件**：[dist/mcgamepad-1.9.1.jar](dist/mcgamepad-1.9.1.jar)
- **许可证**：MIT（SDL3 采用 zlib 许可证，见 [native/LICENSE-SDL3.txt](native/LICENSE-SDL3.txt)）
- **开发与交接文档**：[HANDOFF.md](HANDOFF.md)

> 只安装在客户端即可，不需要服务器安装，也不修改服务端逻辑或伪造网络数据包。

## 支持的版本

| 项目 | 要求 |
| --- | --- |
| Minecraft | Java 版 1.20.1 |
| Forge | 47.x（工程基于 Forge 47.2.0 构建） |
| Java | 17 |
| 运行环境 | 客户端 |
| 手柄 | Xbox 布局及大多数 SDL/GLFW 标准映射手柄 |

## 功能概览

- **SDL3 优先驱动，GLFW 自动回退**：Windows x64 的 jar 内已内嵌 SDL3 3.2.10 静态链接原生桥；原生库不可用时自动回退到 Minecraft 自带的 GLFW 手柄 API。
- **组件化设计**：输入、震动、陀螺仪、触摸板能力拆分为独立组件，设备组合需要的组件。
- **游戏内操作**：左摇杆移动、右摇杆视角、RT 攻击、LT 使用、A 跳跃、B 潜行、X 背包、Y 丢弃、L3 冲刺开关、LB/RB 快捷栏、Back 聊天、Start 暂停。
- **界面与容器操作**：普通界面焦点导航、确认/返回；容器槽位移动、拿取/放置、快速转移、丢弃、关闭；容器/背包界面 LB/RB 翻页与右摇杆上下滚动。
- **输入模式自动切换**：推动手柄进入手柄模式；使用键盘、鼠标或滚轮回到键鼠模式。手柄模式显示纯文字按键提示。
- **游戏内设置界面**：灵敏度、死区、菜单重复延迟、反转 Y 轴、震动强度、目标吸附类别、**辅助瞄准强度（0%–300%）**、动作按键重绑、手柄按键映射键盘按键。
- **辅助瞄准（开关切换 + 乘性输入减速）**：按 R3 切换开/关并弹出提示；只在玩家推动右摇杆时降低视角速度，绝不自动转向。
- **手柄 → 键盘映射**：手柄按钮/扳机可以映射为任意 Minecraft 键盘按键，用于触发原版和 Mod 的键盘快捷键。
- **震动反馈**：握柄震动、扳机震动、测试震动、整体震动强度倍率（0%–200%）、扣血/高空落地/入水/出水环境震动。
- **纯客户端**：只调用原版客户端入口；不新增方块、物品、实体，不发送自定义数据包。

## 安装

### 使用发布包

1. 安装 Minecraft Java 版 **1.20.1** 和对应版本的 **Forge 47.x**客户端。
2. 将 [dist/mcgamepad-1.9.1.jar](dist/mcgamepad-1.9.1.jar) 放入游戏目录的 `mods/` 文件夹。
3. 启动游戏并连接手柄（Xbox、PlayStation、Switch Pro 等有标准映射的手柄均可）。
4. 推动手柄即可进入手柄模式；按键盘或移动鼠标会切回键鼠模式。
5. 首次运行会生成 `config/mcgamepad.json`。

模组只在客户端执行逻辑，服务器端不需要安装。

### 从源码构建

需要 JDK 17。工程使用 Gradle 8.1.1 wrapper：

```bash
# 普通桌面环境
./gradlew build

# 文件系统不支持可执行位时
bash gradlew build
```

产物：`build/libs/mcgamepad-1.9.1.jar`。首次构建需要联网下载 Forge/Minecraft 依赖并建立 MCP 环境。

## 默认手柄布局（Xbox 命名）

### 游戏内

| 操作 | 手柄 |
| --- | --- |
| 移动 | 左摇杆 |
| 视角 | 右摇杆 |
| 攻击 / 挖掘（可长按持续攻击） | RT |
| 使用 / 放置 / 交互 | LT |
| 跳跃 | A |
| 潜行（按住） | B |
| 打开背包 | X |
| 丢弃物品 | Y |
| 冲刺开关 | 按下左摇杆（L3） |
| 快捷栏上一格 / 下一格 | LB / RB |
| 辅助瞄准开关（按一下切换开/关） | 按下右摇杆（R3） |
| 打开聊天 | Back（View） |
| 暂停 / 菜单 | Start（Menu） |

所有游戏内动作都可以在设置的“动作按键”页面重新绑定，也可以清空绑定。

### 界面与容器

| 操作 | 手柄 |
| --- | --- |
| 普通界面移动焦点 | 十字键 / 左摇杆 |
| 确认 / 按下按钮 | A（合成 Enter） |
| 返回 / 关闭界面 | B 或 Start（合成 Esc；不可 Esc 时调用 `onClose`） |
| 调节滑条 | 焦点在滑条上时左 / 右 |
| 容器内移动槽位光标 | 十字键 / 左摇杆 |
| 拿取 / 放置（PICKUP） | A |
| 快速转移（QUICK_MOVE） | X |
| 丢弃（THROW） | Y |
| 容器/背包翻页 | LB 上一页 / RB 下一页 |
| 容器/背包上下滚动 | 右摇杆上 / 下 |
| 暂停界面打开手柄设置 | Back |

聊天界面可以打开、发送和关闭，但输入文字仍需要物理键盘。

## 设置界面

打开方式：

1. 暂停菜单中的“手柄设置”按钮；
2. 手柄模式下在暂停界面按 **Back**；
3. 键盘默认 **F8**（可在原版“控制 → 按键绑定 → 手柄适配”中修改）。

设置界面包含以下页面：

### 参数页

- 视角灵敏度：10–1440，默认 720；数值越大转速越快；
- 摇杆死区：5%–80%，默认 18%；
- 界面死区：5%–95%，默认 40%；
- 菜单重复间隔：30–1000ms，默认 110ms；
- 震动强度：0%–200%，默认 100%；
- 反转 Y 轴：开/关；
- 导航按钮：按键绑定…、键盘映射…、**辅助瞄准…**、测试震动；
- 底部：恢复默认、完成。

滑条修改即时生效并自动保存。

### 辅助瞄准页

从参数页点击“辅助瞄准…”进入：

- **辅助瞄准强度滑块**：0%–300%，默认 100%，5% 步进；
  - 100% 为基准强度；
  - 0% 不减速；
  - 300% 时准星正对目标最多降低约 90% 的视角速度，并保留最低 10% 输入，避免完全锁死；
- 三个独立的目标类别开关：
  - 辅助瞄准·敌对；
  - 辅助瞄准·玩家；
  - 辅助瞄准·中立（包含被动/非敌对生物）。

辅助瞄准总开关由游戏内默认 **R3** 的动作“辅助瞄准”切换，不在该页面单独放置按钮。

### 动作按键页

- 共 12 个游戏内动作，可逐项重新绑定；
- 点击动作后按手柄按钮或扳机完成绑定；Start 或 Esc 取消；
- “清除”按钮用于留空（不绑定任何手柄按键）；
- 冲突会自动交换绑定；若目标动作原本未绑定，冲突动作也会变为未绑定。

### 键盘映射页

- 17 个手柄来源：ABXY、LB/RB、LT/RT、L3/R3、十字键四向、Back、Start、Guide；
- 点击来源后按物理键盘按键完成映射；“清除”取消映射；
- 映射只在游戏进行中、手柄模式下生效，打开任何界面时不触发，防止卡键；
- 映射不会向聊天框、铁砧等文本输入框输入字符；纯修饰键和未知键不能作为映射目标；
- 多个手柄来源可以映射到同一个键盘键。

## 辅助瞄准说明

辅助瞄准按你的定位是**输入减速型辅助**，不是自动瞄准，也不是硬锁定：

1. 按一下默认 R3（可在动作按键页重绑）开启辅助瞄准，再按一下关闭；
2. 切换时 actionbar 弹出“辅助瞄准：开/关”，HUD 提示同步显示 `[R3] 辅助瞄准：开/关`；
3. 开关状态保存到配置 `aimAssistEnabled`，默认关闭；
4. 只有玩家正在推动右摇杆时才会生效；
5. 目标满足以下条件才会进入辅助窗口：
   - 距离玩家位置（脚底坐标）不超过 **10 格**；
   - 位于屏幕中心 **15° 半角**视角窗口内；
   - 与玩家之间无方块遮挡；
   - 属于已开启的目标类别；
6. 辅助只把当前右摇杆视角输入乘以一个减速系数：
   - 目标正对准星时：100% 强度为 0.6（降低 40% 视角速度）；
   - 15° 窗口边缘：恢复到 1.0；
   - 强度公式：`reduction = 0.4 * strength * closeness`，结果限制在 0.1～1.0；
7. 不改变输入方向、不计算朝向目标的旋转、不调用自动转向；右摇杆没有输入时视角完全不动。

目标分类：

- **敌对生物**：原版 `Enemy` 或 `MobCategory.MONSTER`，但实现 `NeutralMob` 的生物优先归入中立；
- **玩家**：存活且非旁观模式的玩家（不包含自己）；
- **中立生物**：`NeutralMob`（Enderman、狼、蜜蜂、北极熊、铁傀儡等）以及其他非敌对 `Mob`（包括动物、村民等）。

## 配置文件

路径：游戏目录下 `config/mcgamepad.json`。首次加载会创建或补全默认配置；通过设置界面修改会即时写回，手动编辑后需要重启游戏。

完整示例：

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

主要字段：

- `driver`：`auto`（SDL3 优先，失败回退 GLFW）、`sdl3`、`glfw`；
- `deadzone`：0.05–0.8，默认 0.18；摇杆/扳机输入死区，也用于右摇杆滚动死区；
- `lookSensitivity`：10–1440，默认 720；手柄视角转速，不依赖鼠标灵敏度（实际角速度还会经过原版 `Entity.turn` 的 0.15 缩放）；
- `invertLookY`：反转右摇杆垂直视角；
- `aimAssistEnabled`：辅助瞄准总开关，默认 `false`；按 R3 切换并保存；清空“辅助瞄准”动作绑定会同时关闭；
- `aimAssistStrength`：0.0–3.0（0%–300%），默认 1.0；100% 为基准强度：
  - 0% 不减速；
  - 100% 时中心输入乘数 0.6；
  - 300% 时中心最低 0.1；
- `aimAssistHostile` / `aimAssistPlayers` / `aimAssistNeutral`：三个独立目标类别开关，默认均为 `true`；
- `showHints`：是否显示文字按键提示；默认 Page Down 可切换，状态会保存；
- `rumbleStrength`：整体震动强度倍率，0.0–2.0（0%–200%），默认 1.0；所有震动的高低频强度都乘以该值并限制在 0–1，时长不变；
- `uiDeadzone`：0.05–0.95，默认 0.4；界面左摇杆导航死区；
- `uiInitialRepeatDelayMs`：80–2000ms，默认 380；界面长按初始延迟；
- `uiRepeatDelayMs`：30–1000ms，默认 110；界面长按重复间隔及右摇杆滚动重复间隔（最低 50ms）；
- `bindings`：
  - 键名是 `GamepadAction` 的小写名；
  - 值使用 `a,b,x,y,lb,rb,lt,rt,start,back,guide,l3,r3,dpad_up,dpad_down,dpad_left,dpad_right`；
  - 写成 `""`、`none` 或 JSON `null` 表示留空；
  - 如果某个键在 JSON 中完全省略，加载时仍保留默认绑定；
  - 设置界面的“清除”按钮会写出 `""`；
- `keyboardMappings`：键为手柄来源 token，值为 Minecraft 键盘键名称（例如 `key.keyboard.f5`）；加载时会用 `InputConstants` 校验为 `KEYSYM`；非法项会跳过并记录警告。

## 震动反馈

下表是整体震动强度为 100% 时的基础参数；所有震动都会乘以 `rumbleStrength`（0–200%），高低频强度最终限制在 0–1，时长不变。

| 场景 | 低频（左） | 高频（右） | 时长 |
| --- | --- | --- | --- |
| 按下攻击（RT） | 55% | 20% | 140 ms |
| 按下使用/放置（LT） | 30% | 10% | 100 ms |
| 切换冲刺开关（L3） | 25% | 10% | 80 ms |
| 打开背包（X） | 20% | 5% | 80 ms |
| 容器槽位移动 | 12% | 4% | 35 ms |
| 容器点击槽位 | 18% | 6% | 50 ms |
| 扣血（生命值下降） | 60% | 35% | 150 ms |
| 高空落地（下落约 3 格及以上） | 50% | 30% | 140 ms |
| 进入水中 | 25% | 15% | 90 ms |
| 浮出水面（头部离开水下且仍在水中） | 30% | 15% | 90 ms |
| 设置页“测试震动”按钮 | 60% | 40% | 400 ms |

环境震动（扣血、落地、入水、出水）只会在手柄模式下触发；创造飞行、鞘翅飞行、攀爬、旁观模式和水中下落不会误触发高空落地震动。长按攻击或使用只在初始按下时震动一次。

## SDL3 原生桥

- 源码：[native/sdl3_bridge.c](native/sdl3_bridge.c)
- 构建说明：[native/README.md](native/README.md)
- jar 已内嵌 Windows x64 的 [native/prebuilt/windows-x86_64/gamepadsdl3.dll](native/prebuilt/windows-x86_64/gamepadsdl3.dll)，静态链接 SDL3 3.2.10，不依赖额外的 `SDL3.dll`；
- Linux、macOS 等其他平台当前默认没有内嵌 SDL3 库，会回退到 GLFW（无震动、陀螺仪、触摸板）；可自行构建原生桥，并通过 `-Dmcgamepad.sdl3.bridge=/绝对路径/库文件` 指定；
- 运行时查找顺序：`mcgamepad.sdl3.bridge` 系统属性 → jar 内 `assets/mcgamepad/natives/<platform>/`（解压到 `config/mcgamepad/natives/<platform>/`）→ 系统库 `gamepadsdl3`；
- Windows 下默认禁用 SDL RawInput 手柄后端，以修复 Xbox 布局手柄震动问题；设置环境变量 `MCGAMEPAD_SDL_RAWINPUT=1` 可恢复 RawInput 做对比诊断；
- 连接设备和震动能力会记录在 `latest.log` 的 `mcgamepad` 日志中。

GLFW 回退使用 Minecraft 已初始化的 GLFW，不调用 `glfwInit`/`glfwTerminate`；只提供输入组件，震动为空实现。

## 项目结构

```text
.
├─ README.md                         使用说明（本文件）
├─ HANDOFF.md                        给开发者和 AI 的开发/交接文档
├─ LICENSE                           MIT 许可证
├─ build.gradle                      ForgeGradle + MixinGradle 构建脚本
├─ gradle.properties                 版本、Minecraft/Forge 属性
├─ settings.gradle                   插件仓库配置
├─ gradlew / gradlew.bat             Gradle wrapper
├─ gradle/wrapper/                   Gradle 8.1.1 wrapper 文件
├─ dist/
│  └─ mcgamepad-1.9.1.jar            最终可安装 jar
├─ native/
│  ├─ sdl3_bridge.c                  JNI 桥：SDL3 Gamepad API → JNI
│  ├─ CMakeLists.txt / build.sh      原生库构建配置和脚本
│  ├─ README.md                      原生桥构建说明
│  ├─ LICENSE-SDL3.txt               SDL3 许可证
│  └─ prebuilt/windows-x86_64/
│     └─ gamepadsdl3.dll             预编译 Windows x64 SDL3 静态链接桥
└─ src/main/
   ├─ java/com/mcgamepad/
   │  ├─ MCGamepadMod.java           @Mod 入口，仅客户端注册
   │  ├─ api/                        组件、按钮/轴、绑定、设备、驱动接口
   │  ├─ config/                     GamepadConfig、GamepadAction
   │  ├─ driver/
   │  │  ├─ GamepadDriverManager.java 驱动优先级与回退
   │  │  ├─ sdl3/                    SDL3 驱动、组件、JNI 和原生库加载
   │  │  └─ glfw/                    GLFW 回退驱动与空震动组件
   │  ├─ input/                      GamepadService、InputMode、StickMath
   │  ├─ client/                     运行时、游戏/界面控制、设置、HUD、键盘映射、辅助瞄准
   │  └─ mixin/                      KeyboardInput / MouseHandler / LocalPlayer Mixin
   └─ resources/
      ├─ META-INF/mods.toml          Forge 元数据
      ├─ META-INF/accesstransformer.cfg  访问转换器（SRG 名称）
      ├─ mcgamepad.mixins.json       Mixin 配置
      ├─ pack.mcmeta                 资源包元数据
      └─ assets/mcgamepad/lang/      中英文语言文件
```

更详细的类职责、运行流程和修改指南见 [HANDOFF.md](HANDOFF.md)。

## 已知限制与兼容性

- 当前目标版本严格为 Minecraft 1.20.1 / Forge 47.x / Java 17；其他版本未验证。
- Windows x64 默认带有 SDL3 原生桥；其他平台默认回退 GLFW，没有震动、陀螺仪和触摸板。
- 聊天、铁砧等文本输入仍需要物理键盘；手柄只负责打开、发送和关闭聊天等操作。
- 键盘映射只产生按下/松开事件，不产生 `charTyped` 字符；纯修饰键单独按下不能作为映射目标；部分依赖系统按键状态的组合键可能不触发。
- 动作捕获中 Start 保留为取消，不能直接把 Start 绑定为动作键；界面导航键位固定，不在重绑页面中。
- 容器翻页优先点击界面上的 `<` / `>` 按钮，否则发送 PageUp/PageDown；上下滚动通过 `Screen.mouseScrolled`。不响应这些标准机制的第三方界面可能需要专门适配。
- 辅助瞄准的 15° 半角窗口、10 格距离和 10% 输入下限是固定常量；减速幅度可通过强度滑块调整。
- 辅助瞄准只做减速，不提供自动跟踪或自动转向。中立类别包含被动/非敌对生物（动物、村民等）；混合生物按原版 `Enemy` 类型归入敌对。目标需要与玩家之间无方块遮挡。
- 设置界面的恢复默认会重置参数、动作绑定、辅助瞄准开关和键盘映射；不会修改驱动选择。
- 本仓库功能说明主要来自源码开发与静态检查；不同手柄、操作系统、Forge 小版本或其他 Mod 组合下的实际表现可能存在差异，欢迎提交反馈。

## 开发与贡献

开发环境要求 JDK 17；构建命令：

```bash
bash gradlew --no-daemon build
```

修改原生桥后需要重新编译对应平台的动态库并重新打包 jar，具体见 [native/README.md](native/README.md)。  
把新版本的 jar 复制到 `dist/`，并同步更新 `gradle.properties`、README、HANDOFF 中的版本号和校验值时，请保持文档与实际源码一致。

提交问题或改动前，建议先阅读 [HANDOFF.md](HANDOFF.md) 中的运行流程、验证清单和已知限制。

## 许可

本项目使用 **MIT** 许可证，详见 [LICENSE](LICENSE)。  
SDL3 采用 **zlib** 许可证，详见 [native/LICENSE-SDL3.txt](native/LICENSE-SDL3.txt)。  
Minecraft 与 Forge 相关代码遵循各自许可证；本仓库不包含 Mojang 的资源文件。
