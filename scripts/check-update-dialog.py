#!/usr/bin/env python3
# Copyright (c) 2026, 软小寒
# SPDX-License-Identifier: BSD-3-Clause
"""检查 Android 12 上更新弹窗的真实窗口尺寸与关键文案。

用法：check-update-dialog.py window.xml --screen-size 1080x2340 --density-dpi 440
退出码 0 通过，1 不通过，2 报告不可读。
"""

import argparse
import re
import sys
import xml.etree.ElementTree as ET

BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")
SIZE = re.compile(r"(\d+)x(\d+)")


def parse_bounds(value):
    m = BOUNDS.fullmatch((value or "").strip())
    if not m:
        return None
    x1, y1, x2, y2 = (int(v) for v in m.groups())
    return x1, y1, x2, y2


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("xml")
    parser.add_argument("--screen-size", required=True, help="adb shell wm size 的物理分辨率，如 1080x2340")
    parser.add_argument("--density-dpi", type=int, default=420)
    parser.add_argument("--min-ratio", type=float, default=0.85)
    parser.add_argument("--max-ratio", type=float, default=0.97)
    args = parser.parse_args()

    size_match = SIZE.fullmatch(args.screen_size.strip())
    if not size_match:
        print(f"无法解析屏幕分辨率: {args.screen_size}", file=sys.stderr)
        return 2
    screen_w, screen_h = (int(v) for v in size_match.groups())

    try:
        root = ET.parse(args.xml).getroot()
    except (OSError, ET.ParseError) as exc:
        print(f"无法读取 uiautomator 报告: {exc}", file=sys.stderr)
        return 2

    # uiautomator 的 hierarchy 根节点通常不带 bounds，屏幕尺寸由 --screen-size 提供。
    screen = parse_bounds(root.get("bounds"))
    if screen:
        screen_w = screen[2] - screen[0]
        screen_h = screen[3] - screen[1]

    nodes = list(root.iter("node"))
    parent = {}
    for p in nodes:
        for c in p:
            parent[c] = p

    title = next((n for n in nodes if n.get("text") == "发现新版本"), None)
    if title is None:
        print("未找到弹窗标题「发现新版本」：弹窗可能没有正常弹出", file=sys.stderr)
        return 1

    dialog = next(
        (n for n in nodes if (n.get("resource-id") or "").endswith(":id/dialog_root")),
        None,
    )
    if dialog is None:
        dialog = parent.get(title)
    dialog_bounds = parse_bounds(dialog.get("bounds")) if dialog is not None else None
    if not dialog_bounds:
        print("无法解析弹窗根节点尺寸", file=sys.stderr)
        return 1

    width = dialog_bounds[2] - dialog_bounds[0]
    height = dialog_bounds[3] - dialog_bounds[1]
    ratio = width / screen_w
    min_height = int(160 * args.density_dpi / 160)

    texts = {n.get("text") for n in nodes}
    required = {"发现新版本", "下载并安装", "以后再说"}
    missing = required - texts

    print(f"屏幕 {screen_w}x{screen_h}，弹窗 {width}x{height}，宽度占比 {ratio:.1%}")
    print(f"关键文案: {'齐全' if not missing else '缺少 ' + ', '.join(sorted(missing))}")

    if missing:
        print(f"::error::更新弹窗缺少文案: {', '.join(sorted(missing))}", file=sys.stderr)
        return 1
    if not (args.min_ratio <= ratio <= args.max_ratio):
        print(
            f"::error::更新弹窗宽度异常: {ratio:.1%}，预期 {args.min_ratio:.0%}–{args.max_ratio:.0%}",
            file=sys.stderr,
        )
        return 1
    if height < min_height:
        print(f"::error::更新弹窗高度异常: {height}px < {min_height}px", file=sys.stderr)
        return 1

    print("PASS: 更新弹窗宽度/高度/文案均正常")
    return 0


if __name__ == "__main__":
    sys.exit(main())
