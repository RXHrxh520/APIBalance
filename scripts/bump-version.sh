#!/usr/bin/env bash
# 版本号升位工具：同步 versionCode/versionName，并同步所有「当前版本」文档引用。
# 用法：./scripts/bump-version.sh [patch|minor|major] [gradle文件路径]
set -euo pipefail

TYPE="${1:-patch}"
if [[ "$TYPE" != "patch" && "$TYPE" != "minor" && "$TYPE" != "major" ]]; then
  echo "用法：$0 [patch|minor|major] [gradle文件路径]" >&2
  exit 2
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
GRADLE_FILE="${2:-$REPO_ROOT/app/build.gradle}"

if [ ! -f "$GRADLE_FILE" ]; then
  echo "找不到 $GRADLE_FILE，请在仓库根目录执行本脚本" >&2
  exit 1
fi

python3 - "$GRADLE_FILE" "$TYPE" "$REPO_ROOT" <<'PY'
import datetime
import re
import sys
from pathlib import Path

path = Path(sys.argv[1])
kind = sys.argv[2]
root = Path(sys.argv[3])
text = path.read_text(encoding="utf-8")

m_code = re.search(r"versionCode\s+(\d+)", text)
m_name = re.search(r'''versionName\s+([\'"])([^\'"]+)\1''', text)
if not m_code or not m_name:
    sys.exit(f"未能在 {path} 中找到 versionCode / versionName")

old_code = int(m_code.group(1))
quote = m_name.group(1)
old_name = m_name.group(2)
parts = [int(p) if p.isdigit() else 0 for p in old_name.replace("-", ".").split(".")]
while len(parts) < 3:
    parts.append(0)
if kind == "major":
    parts = [parts[0] + 1, 0, 0]
elif kind == "minor":
    parts = [parts[0], parts[1] + 1, 0]
else:
    parts = [parts[0], parts[1], parts[2] + 1]
new_code = old_code + 1
new_name = ".".join(str(p) for p in parts)

text = text[: m_code.start()] + f"versionCode {new_code}" + text[m_code.end():]
text = text[: m_name.start()] + f'versionName {quote}{new_name}{quote}' + text[m_name.end():]
path.write_text(text, encoding="utf-8")

changed = []

def sync_file(rel, fn):
    target = root / rel
    if not target.exists():
        sys.exit(f"同步版本号失败：缺少 {rel}")
    before = target.read_text(encoding="utf-8")
    after = fn(before)
    if after == before:
        sys.exit(f"同步版本号失败：{rel} 中没有找到可更新的版本标记")
    target.write_text(after, encoding="utf-8")
    changed.append(rel)

def replace_required(pattern, repl, flags=0):
    def _fn(body):
        updated, count = re.subn(pattern, repl, body, flags=flags)
        if count == 0:
            sys.exit(f"没有匹配到 {pattern!r}")
        return updated
    return _fn

sync_file("README.md", replace_required(r"(源码-v)[0-9]+\.[0-9]+\.[0-9]+", rf"\g<1>{new_name}"))
def sync_checklist(body):
    body, count1 = re.subn(
        r"(versionName` 改成对外版本号，如 `)[0-9]+\.[0-9]+\.[0-9]+(`)",
        rf"\g<1>{new_name}\g<2>",
        body,
    )
    body, count2 = re.subn(r"(源码-v)[0-9]+\.[0-9]+\.[0-9]+", rf"\g<1>{new_name}", body)
    if count1 != 1 or count2 != 1:
        sys.exit("docs/release-checklist.md 中版本示例标记数量不正确")
    return body

sync_file("docs/release-checklist.md", sync_checklist)
sync_file(
    "docs/roadmap.md",
    lambda body: re.sub(
        r"最后更新：\d{4}-\d{2}-\d{2}",
        f"最后更新：{datetime.date.today().isoformat()}",
        replace_required(
            r"(当前源码版本：v)[0-9]+\.[0-9]+\.[0-9]+(（versionCode )\d+(，[^）]*）)",
            rf"\g<1>{new_name}\g<2>{new_code}\g<3>",
        )(body),
    ),
)

def sync_releases(body):
    body = re.sub(
        r"(当前源码版本：v)[0-9]+\.[0-9]+\.[0-9]+(（versionCode )\d+(，[^）]*）)",
        rf"\g<1>{new_name}\g<2>{new_code}\g<3>",
        body,
    )
    if f"当前源码版本：v{new_name}" not in body:
        sys.exit("docs/releases.md 中没有找到当前源码版本标记")
    return body

sync_file("docs/releases.md", sync_releases)

targets = {
    "patch": ".".join(str(p) for p in [parts[0], parts[1], parts[2] + 1]),
    "minor": ".".join(str(p) for p in [parts[0], parts[1] + 1, 0]),
    "major": ".".join(str(p) for p in [parts[0] + 1, 0, 0]),
}

def sync_scripts_readme(body):
    updated_lines = []
    hits = 0
    for line in body.splitlines(keepends=True):
        m = re.match(r"(\./scripts/bump-version\.sh (patch|minor|major)\s+# )[0-9]+\.[0-9]+\.[0-9]+( -> )[0-9]+\.[0-9]+\.[0-9]+", line)
        if m:
            hits += 1
            line = f"{m.group(1)}{new_name}{m.group(3)}{targets[m.group(2)]}" + (line[m.end():])
        updated_lines.append(line)
    if hits != 3:
        sys.exit(f"scripts/README.md 中应找到 3 条 bump-version 示例，实际 {hits} 条")
    return "".join(updated_lines)

sync_file("scripts/README.md", sync_scripts_readme)
sync_file(
    ".github/ISSUE_TEMPLATE/bug_report.yml",
    replace_required(r"(例如 v)[0-9]+\.[0-9]+\.[0-9]+", rf"\g<1>{new_name}"),
)

def sync_changelog(body):
    m = re.search(r"^\[未发布\]:\s*(\S+)\s*$", body, flags=re.M)
    if not m:
        sys.exit("CHANGELOG.md 中没有找到 [未发布] 链接")
    old_url = m.group(1)
    new_url = re.sub(r"/compare/v[^/]+\.\.\.HEAD$", f"/compare/v{new_name}...HEAD", old_url)
    if new_url == old_url:
        sys.exit("CHANGELOG.md 的 [未发布] 链接不是 compare/vX...HEAD 格式")
    body = body[: m.start(1)] + new_url + body[m.end(1):]
    link_label = f"[{new_name}]:"
    if link_label not in body:
        new_link = f"[{new_name}]: https://github.com/RXHrxh520/APIBalance/compare/v{old_name}...v{new_name}\n"
        insertion = re.search(r"^\[未发布\]:.*\n", body, flags=re.M)
        body = body[: insertion.end()] + new_link + body[insertion.end():]
    return body

sync_file("CHANGELOG.md", sync_changelog)

print(f"versionCode : {old_code} -> {new_code}")
print(f"versionName : {old_name} -> {new_name}")
print("已同步文档 : " + ", ".join(changed))
PY

echo
echo "下一步：./gradlew assembleRelease，发布后把 APK 与签名信息发到 Release"
echo "提示：Release 发布满 12 小时仍没有讨论区公告时，release-discussion 工作流会自动补发 Release 正文。"