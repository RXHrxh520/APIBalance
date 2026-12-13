#!/usr/bin/env sh
# 校验 APK：签名证书（与官方指纹比对）、zipalign、版本号、SHA-256。
# 用法：scripts/verify-apk.sh [apk路径] [--any-cert]
#   --any-cert 只打印证书信息、不比对官方指纹（debug 包或贡献者自签包用）。
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
APK="${1:-app/build/outputs/apk/release/app-release.apk}"
[ -f "$APK" ] || { echo "找不到 APK：$APK" >&2; exit 1; }

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f "$ROOT/local.properties" ]; then
  SDK=$(sed -n 's/^sdk\.dir=//p' "$ROOT/local.properties" | tr -d '\r' | tail -1)
fi
BT="$SDK/build-tools/37.0.0"
[ -d "$BT" ] || { echo "找不到 build-tools：$BT" >&2; exit 1; }

APKSIGNER="$BT/apksigner"
[ -x "$APKSIGNER" ] || { echo "找不到 apksigner：$APKSIGNER" >&2; exit 1; }
CERT_OUT=$("$APKSIGNER" verify --print-certs "$APK")
printf '%s\n' "$CERT_OUT"
ACTUAL=$(printf '%s\n' "$CERT_OUT" | sed -n 's/.*certificate SHA-256 digest: //p' | head -1 | tr -d ': \r' | tr 'A-F' 'a-f')

if [ "${2:-}" != "--any-cert" ]; then
  ENV_CHECKER="$ROOT/app/src/main/java/asia/rxh/apibalance/util/EnvChecker.java"
  [ -f "$ENV_CHECKER" ] || { echo "找不到 EnvChecker.java：$ENV_CHECKER" >&2; exit 1; }
  EXPECTED=$(grep -oE '"([0-9A-Fa-f]{2}:){31}[0-9A-Fa-f]{2}"' "$ENV_CHECKER" | head -1 | tr -d '"' | tr -d ': ' | tr 'A-F' 'a-f')
  [ -n "$EXPECTED" ] || { echo "无法从 EnvChecker.java 读取官方证书指纹" >&2; exit 1; }
  if [ -z "$ACTUAL" ] || [ "$ACTUAL" != "$EXPECTED" ]; then
    echo "签名证书不匹配：" >&2
    echo "  实际  ${ACTUAL:-<解析失败>}" >&2
    echo "  期望  $EXPECTED" >&2
    echo "当前 APK 不是官方证书签的，禁止作为发布包使用。" >&2
    exit 1
  fi
  echo "证书指纹与官方常量一致"
fi

ZIPALIGN="$BT/zipalign"
[ -x "$ZIPALIGN" ] || { echo "找不到 zipalign：$ZIPALIGN" >&2; exit 1; }
"$ZIPALIGN" -c -v 4 "$APK" >/dev/null
echo "zipalign: OK"

AAPT2="$BT/aapt2"
if [ -x "$AAPT2" ]; then
  "$AAPT2" dump badging "$APK" | sed -n '1,3p'
fi

if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$APK"
else
  shasum -a 256 "$APK"
fi
