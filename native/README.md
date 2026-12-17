# SDL3 JNI 桥（native）

本目录包含 `mcgamepad` 的 SDL3 手柄桥。

- `sdl3_bridge.c`：把 SDL3 Gamepad API 暴露为 JNI 方法。
- `CMakeLists.txt`：构建名为 `gamepadsdl3` 的动态库。
- `build.sh`：在 Linux/macOS 上构建，并把产物复制到 `prebuilt/<platform>/`。
- `prebuilt/windows-x86_64/gamepadsdl3.dll`：已随仓库提供的 Windows x64 预编译桥，
  静态链接 SDL3 3.2.10，不依赖额外的 `SDL3.dll`。
- `LICENSE-SDL3.txt`：内嵌 SDL3 的许可证。

## 依赖

- JDK 17（含 JNI 头文件，设置 `JAVA_HOME`）
- CMake 3.18+
- C 编译器
- SDL3 3.2+ 开发包（例如 vcpkg 的 `sdl3`）

## Linux / macOS 构建

先准备 SDL3（源码构建示例）：

```bash
cmake -S /path/to/SDL3 -B sdl3-build \
  -DCMAKE_BUILD_TYPE=Release -DCMAKE_INSTALL_PREFIX="$HOME/sdl3" \
  -DSDL_STATIC=ON -DSDL_SHARED=OFF -DSDL_TESTS=OFF -DSDL_EXAMPLES=OFF
cmake --build sdl3-build -j
cmake --install sdl3-build

cd native
JAVA_HOME=/path/to/jdk17 bash build.sh -DSDL3_DIR="$HOME/sdl3/lib/cmake/SDL3"
```

若 CMake 找到静态目标 `SDL3::SDL3-static`，桥会静态链接 SDL3；否则链接动态库。
动态链接时需要让系统能找到 SDL3 运行时（`libSDL3.so` / `libSDL3.dylib`）。

## Windows 构建

可使用带 SDL3 的 vcpkg（静态三元组 `x64-windows-static`）：

```powershell
cmake -S native -B build-win64 -A x64 `
  -DCMAKE_TOOLCHAIN_FILE=$env:VCPKG_ROOT/scripts/buildsystems/vcpkg.cmake `
  -DVCPKG_TARGET_TRIPLET=x64-windows-static `
  -DJAVA_HOME=$env:JAVA_HOME
cmake --build build-win64 --config Release
```

产物位于 `build-win64/Release/gamepadsdl3.dll`，把它复制到
`native/prebuilt/windows-x86_64/` 后重新构建 Mod jar。

## 打包

`build.gradle` 会把 `native/prebuilt/<platform>/` 中的库复制进 jar 的
`assets/mcgamepad/natives/<platform>/`。运行时 `NativeLoader` 按操作系统和架构查找并解压该库。
