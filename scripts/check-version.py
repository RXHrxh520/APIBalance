#!/usr/bin/env python3
"""检查版本号一致性：build.gradle 与 README、docs、脚本示例、Issue 模板、CHANGELOG 不能各写一套版本。"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / "app/build.gradle"
text = BUILD.read_text(encoding="utf-8")
code = re.search(r"versionCode\s+(\d+)", text)
name = re.search(r'versionName\s+[\'"]([^\'"]+)[\'"]', text)
if not code or not name:
    sys.exit("app/build.gradle 缺少 versionCode / versionName")

version = name.group(1)
vc = code.group(1)
failures = []
print(f"versionName={version} versionCode={vc}")


def read(rel):
    path = ROOT / rel
    if not path.exists():
        failures.append(f"{rel}: 文件不存在")
        return ""
    return path.read_text(encoding="utf-8")


def require(rel, needle, desc):
    body = read(rel)
    if needle not in body:
        failures.append(f"{rel}: 没有出现{desc}（{needle}）")


require("README.md", f"源码-v{version}", "当前源码版本徽章")
require("docs/roadmap.md", f"当前源码版本：v{version}（versionCode {vc}", "源码版本说明")
require("docs/releases.md", f"当前源码版本：v{version}（versionCode {vc}", "源码版本说明")
require(".github/ISSUE_TEMPLATE/bug_report.yml", f"例如 v{version}", "Issue 版本示例")

checklist = read("docs/release-checklist.md")
require("docs/release-checklist.md", f"`{version}`", "当前版本示例")
for found in re.findall(r"\b1\.\d+\.\d+\b", checklist):
    if found != version:
        failures.append(f"docs/release-checklist.md: 出现过期版本 {found}（当前 {version}）")
for found in re.findall(r"源码-v(\d+\.\d+\.\d+)", checklist):
    if found != version:
        failures.append(f"docs/release-checklist.md: 源码徽章版本 {found}（当前 {version}）")

scripts_readme = read("scripts/README.md")
for kind in ("patch", "minor", "major"):
    m = re.search(
        rf"^\./scripts/bump-version\.sh {kind}\s+#\s+(\d+\.\d+\.\d+) -> (\d+\.\d+\.\d+)",
        scripts_readme,
        flags=re.M,
    )
    if not m:
        failures.append(f"scripts/README.md: 缺少 {kind} 升位示例")
    elif m.group(1) != version:
        failures.append(
            f"scripts/README.md: {kind} 示例起点是 {m.group(1)}，应为当前版本 {version}"
        )

changelog = read("CHANGELOG.md")
if not re.search(rf"^\[未发布\]:\s*https://github\.com/RXHrxh520/APIBalance/compare/v{re.escape(version)}\.\.\.HEAD\s*$", changelog, flags=re.M):
    failures.append(f"CHANGELOG.md: [未发布] 链接应指向 compare/v{version}...HEAD")

# 不要在 XML 资源里硬编码 1.x.y 版本号。
for path in (ROOT / "app/src/main/res").glob("values*/strings.xml"):
    body = path.read_text(encoding="utf-8")
    for found in re.findall(r"\b1\.\d+\.\d+\b", body):
        if found != version:
            failures.append(f"{path.relative_to(ROOT)}: 硬编码版本 {found}（当前 {version}）")

if failures:
    print("版本一致性检查失败：")
    for item in sorted(set(failures)):
        print(" -", item)
    sys.exit(1)
print("版本一致性检查通过")