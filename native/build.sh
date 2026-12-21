#!/usr/bin/env bash
# 构建 SDL3 JNI 桥，并把产物放进 native/prebuilt/<platform>/。
# 依赖：CMake 3.18+、C 编译器、JDK 17（含 JNI 头）、SDL3 3.2+ 开发包。
# SDL3 CMake 包可通过源码安装或包管理器提供（如 vcpkg install sdl3）。
set -euo pipefail

cd "$(dirname "$0")"

if [ -z "${JAVA_HOME:-}" ] && command -v javac >/dev/null 2>&1; then
  JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
  export JAVA_HOME
fi

cmake -S . -B build -DCMAKE_BUILD_TYPE=Release -DJAVA_HOME="${JAVA_HOME}" "$@"
cmake --build build --config Release

case "$(uname -s)" in
  Linux*)   os=linux; lib=libgamepadsdl3.so ;;
  Darwin*)  os=macos; lib=libgamepadsdl3.dylib ;;
  MINGW*|MSYS*|CYGWIN*) os=windows; lib=gamepadsdl3.dll ;;
  *) echo "Unsupported OS: $(uname -s)"; exit 1 ;;
esac

case "$(uname -m)" in
  x86_64|amd64) arch=x86_64 ;;
  aarch64|arm64) arch=aarch64 ;;
  *) arch="$(uname -m | tr '[:upper:]' '[:lower:]')" ;;
esac

built="$(find build -name "$lib" -type f | head -n 1)"
if [ -z "$built" ]; then
  echo "Build output $lib was not found" >&2
  exit 1
fi

dest="prebuilt/${os}-${arch}"
mkdir -p "$dest"
cp "$built" "$dest/"
echo "Installed $dest/$lib"
echo "Rebuild the mod jar to bundle it. If linked dynamically, place SDL3 runtime DLL/SO next to the mod or on the library path."
