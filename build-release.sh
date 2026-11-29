#!/usr/bin/env sh
# Linux / macOS 发布构建入口。
# 依赖：JDK 27、Android SDK（compileSdk 37、build-tools 37.0.0）。
set -eu
cd "$(dirname "$0")"

# 环境与签名检查统一走 scripts/check-env.sh，避免两份逻辑各改各的。
./scripts/check-env.sh --release

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f local.properties ]; then
  SDK=$(sed -n 's/^sdk\.dir=//p' local.properties | tr -d '\r' | tail -1)
fi

# ARM64 主机自动切到 SDK 自带的 aapt2，不再要求手工传 -P 参数。
ARCH=$(uname -m)
if [ "$ARCH" = "arm64" ] || [ "$ARCH" = "aarch64" ]; then
  AAPT2="$SDK/build-tools/37.0.0/aapt2"
  if [ ! -x "$AAPT2" ]; then
    echo "ARM64 主机需要可执行的 aapt2：$AAPT2" >&2
    exit 1
  fi
  set -- "$@" "-Pandroid.aapt2FromMavenOverride=$AAPT2"
fi

./gradlew assembleRelease "$@"
