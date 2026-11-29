#!/bin/sh
# 导出当前界面的 UI 层级：uiautomator 偶发不落地（尤其切换 dpi 之后），这里重试几次。
# 用法: dump-ui.sh <设备路径> <本地文件>
remote="$1"
out="$2"
attempt=1
while [ "$attempt" -le 5 ]; do
    adb shell rm -f "$remote" >/dev/null 2>&1 || true
    if adb shell uiautomator dump "$remote" >/tmp/uiautomator.log 2>&1 && adb shell test -f "$remote"; then
        adb pull "$remote" "$out" >/dev/null
        exit 0
    fi
    echo "uiautomator dump attempt $attempt failed" >&2
    sleep 3
    attempt=$((attempt + 1))
done
cat /tmp/uiautomator.log >&2 || true
echo "uiautomator dump failed: $remote" >&2
exit 1
