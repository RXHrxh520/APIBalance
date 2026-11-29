#!/usr/bin/env python3
# Copyright (c) 2026, 软小寒
# SPDX-License-Identifier: BSD-3-Clause
"""Lint 预算门禁：现有告警不阻塞合入，但新增告警必须被拦住。

用法：check-lint-budget.py <lint-results.xml> [--max-warnings N]
退出码 0 表示未超预算；1 表示超预算；2 表示报告不可读。
"""

import argparse
import sys
import xml.etree.ElementTree as ET
from collections import Counter


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("report")
    parser.add_argument("--max-warnings", type=int, default=606)
    args = parser.parse_args()

    try:
        root = ET.parse(args.report).getroot()
    except (OSError, ET.ParseError) as exc:
        print(f"无法读取 Lint 报告: {exc}", file=sys.stderr)
        return 2

    issues = list(root) if root.tag == "issues" else root.findall(".//issue")
    warnings = [i for i in issues if i.get("severity") == "Warning"]
    errors = [i for i in issues if i.get("severity") == "Error"]
    counts = Counter(i.get("id", "?") for i in warnings)

    print(f"Lint: {len(warnings)} warnings / {len(errors)} errors（预算 {args.max_warnings}）")
    for issue_id, count in counts.most_common(8):
        print(f"  {issue_id}: {count}")

    if len(warnings) > args.max_warnings:
        print(f"::error::Lint warnings 超出预算：{len(warnings)} > {args.max_warnings}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
