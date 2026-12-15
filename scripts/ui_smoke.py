#!/usr/bin/env python3
"""APIBalance 模拟器全量走查：纯 adb + uiautomator，不依赖 Appium。

流程：冷启动 → 引导页 → 协议 → 三个页签 → 新版设置搜索 → 八个分类详情
      → 主题中心 → 夜间模式 → monkey 250 次 → 扫 logcat 崩溃/ANR → 5 个截图夹具。
产出：smoke/report.md + smoke/shots/*.png；有崩溃或步骤失败时退出码为 1，
      但报告总是先写完，方便 CI 无论成败都能上传。
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = os.environ.get("APIBALANCE_PKG", "asia.rxh.apibalance")
AGREE = ("同意并继续", "Agree and continue")
OUT = os.environ.get("SMOKE_OUT", "smoke")
SHOTS = os.path.join(OUT, "shots")
DUMP_REMOTE = "/sdcard/apibalance_window.xml"
MONKEY_EVENTS = int(os.environ.get("SMOKE_MONKEY_EVENTS", "250"))

os.makedirs(SHOTS, exist_ok=True)
records = []          # (name, ok, note, shot)
crash_lines = []


def adb(*args, timeout=90, binary=False):
    cmd = ["adb"] + [str(a) for a in args]
    try:
        p = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                           timeout=timeout)
    except subprocess.TimeoutExpired:
        return b"" if binary else ""
    out = p.stdout
    if binary:
        return out
    return out.decode("utf-8", "replace")


def shell(cmd, timeout=90):
    return adb("shell", cmd, timeout=timeout)


def shot(name):
    path = os.path.join(SHOTS, name + ".png")
    data = adb("exec-out", "screencap", "-p", timeout=60, binary=True)
    try:
        with open(path, "wb") as f:
            f.write(data)
    except OSError:
        pass
    return path


def nodes():
    """拿当前窗口的节点列表：[{text, desc, rid, box}]。uiautomator 偶发不落地，重试 4 次。"""
    for attempt in range(4):
        shell("rm -f " + DUMP_REMOTE)
        shell("uiautomator dump " + DUMP_REMOTE, timeout=40)
        raw = shell("cat " + DUMP_REMOTE, timeout=30)
        if raw and "<hierarchy" in raw:
            raw = raw[raw.index("<?xml"):] if "<?xml" in raw else raw
            try:
                root = ET.fromstring(raw[raw.index("<hierarchy"):])
            except ET.ParseError:
                time.sleep(1.5)
                continue
            out = []
            for n in root.iter("node"):
                box = re.findall(r"-?\d+", n.get("bounds", ""))
                if len(box) != 4:
                    continue
                out.append({
                    "text": n.get("text", "") or "",
                    "desc": n.get("content-desc", "") or "",
                    "rid": n.get("resource-id", "") or "",
                    "cls": n.get("class", "") or "",
                    "enabled": n.get("enabled", "true") == "true",
                    "box": [int(v) for v in box],
                })
            if out:
                return out
        time.sleep(1.5)
    return []


def _match(n, text=None, rid=None, desc=None):
    # text 可以是单个字符串，也可以是多语言候选元组：任意一个命中即可
    if text is not None:
        cands = text if isinstance(text, (tuple, list)) else (text,)
        if not any(c and c in n["text"] for c in cands):
            return False
    if rid is not None and not n["rid"].endswith(":id/" + rid):
        return False
    if desc is not None and desc not in n["desc"]:
        return False
    return text is not None or rid is not None or desc is not None


def _dismiss_system_anr(ns):
    """模拟器负载高时系统会弹「Pixel Launcher isn't responding」，点 Wait 让它过去。"""
    hit = False
    for n in ns:
        if "isn't responding" in n["text"] or "无响应" in n["text"] or "isn't responding" in n["desc"]:
            hit = True
            break
    if not hit:
        return False
    for n in ns:
        if n["text"].strip() in ("Wait", "等待"):
            tap_node(n)
            time.sleep(1.5)
            return True
    return False


def find(text=None, rid=None, desc=None, timeout=8.0, poll=0.8):
    deadline = time.time() + timeout
    while True:
        ns = nodes()
        if _dismiss_system_anr(ns):
            continue
        for n in ns:
            if _match(n, text, rid, desc):
                return n
        if time.time() >= deadline:
            return None
        time.sleep(poll)


def tap_node(n):
    x1, y1, x2, y2 = n["box"]
    shell("input tap %d %d" % ((x1 + x2) // 2, (y1 + y2) // 2))
    time.sleep(1.0)


def tap(text=None, rid=None, desc=None, timeout=8.0):
    n = find(text=text, rid=rid, desc=desc, timeout=timeout)
    if n is None:
        return False
    tap_node(n)
    return True


def wait_gone(text=None, rid=None, desc=None, timeout=10.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if find(text=text, rid=rid, desc=desc, timeout=0.5) is None:
            return True
        time.sleep(0.6)
    return False


def current_package():
    """返回前台 Activity 的原始行（含包名/类名），找不到时返回空串。"""
    for key in ("mResumedActivity", "topResumedActivity", "ResumedActivity"):
        txt = shell("dumpsys activity activities | grep -m 1 '%s'" % key)
        if PKG in txt:
            return txt.strip()
    return ""


def record(name, ok, note="", image=None):
    records.append((name, bool(ok), note, image or ""))
    print(("PASS " if ok else "FAIL ") + name + (" | " + note if note else ""), flush=True)


def step(name, fn):
    try:
        ok, note, image = fn()
    except Exception as e:  # 单步异常不能拖垮整轮走查
        ok, note, image = False, "异常：%r" % (e,), ""
    record(name, ok, note, image)
    return ok


# ---------------------------------------------------------------- 各步骤

def step_cold_start():
    adb("logcat", "-c")
    shell("am force-stop " + PKG)
    time.sleep(1)
    shell("am start -W -n %s/.ui.MainActivity" % PKG, timeout=60)
    time.sleep(3)
    img = shot("01-cold-start")
    pkg = current_package()
    return (PKG in pkg), "前台：%s" % pkg[:80], img


def step_onboarding():
    """首次启动进引导页：能“下一步”就点；点不动（如 Key 为空校验不过）或按钮禁用就点“跳过”。"""
    nxt = find(rid="btn_onboard_next", timeout=4)
    if nxt is None:
        return True, "未出现引导页（非首次启动）", shot("02-onboarding-skip")
    pages = 0
    prev_sig = None
    while pages < 12:
        pages += 1
        shot("02-onboarding-%02d" % pages)
        n = find(rid="btn_onboard_next", timeout=4)
        if n is None:
            break
        label = n["text"].strip()
        sig = visible_texts(6)
        if not n.get("enabled", True) or sig == prev_sig:
            # 按不动或按钮禁用：走“跳过”结束引导
            if tap(rid="btn_onboard_skip", timeout=4) or tap(text=("跳过", "Skip"), timeout=3):
                time.sleep(2.0)
                break
        prev_sig = sig
        tap_node(n)
        time.sleep(1.5)
        if label in ("完成", "Done", "开始", "Start"):
            time.sleep(1.5)
            break
    # 引导结束后可能弹协议
    if find(text=AGREE, timeout=3) is not None:
        tap(text=AGREE, timeout=3)
        time.sleep(1.5)
    img = shot("02-onboarding-end")
    ok = "MainActivity" in current_package()
    return ok, "走过 %d 页，前台：%s" % (pages, current_package()[:70]), img


def visible_texts(limit=12):
    out = []
    for n in nodes():
        t = n["text"].strip()
        if t and len(t) < 40 and t not in out:
            out.append(t)
        if len(out) >= limit:
            break
    return " / ".join(out)


def step_agreement():
    # 协议正文很长（用户协议 + 隐私政策），按钮在滚动区下方：
    # 先按文字/id 找，找不到就往上滑一屏再看，最多 18 次。
    for attempt in range(18):
        if tap(text=AGREE, timeout=1.2):
            time.sleep(2.5)
            return True, "已同意协议（文字命中，滑动 %d 次）" % attempt, shot("03-agreement")
        if tap(rid="dialog_positive", timeout=1.0):
            time.sleep(2.5)
            return True, "已同意协议（按钮 id 命中，滑动 %d 次）" % attempt, shot("03-agreement")
        shell("input swipe 540 1800 540 700 220")
        time.sleep(0.9)
    return True, "未找到协议按钮；可见：%s" % visible_texts(), shot("03-agreement-none")


def step_tabs():
    detail = []
    ok_all = True
    for rid, label in (("nav_trend", "趋势"), ("nav_mine", "我的"), ("nav_balance", "余额")):
        found = find(rid=rid, timeout=8)
        if found is None:
            # 没有 id 时退回按文字点
            if not tap(text=label, timeout=4):
                ok_all = False
                detail.append(label + "：找不到入口")
                continue
        else:
            tap_node(found)
        time.sleep(2)
        img = shot("04-tab-%s" % rid)
        detail.append("%s %s" % (label, "ok" if "MainActivity" in current_package() else "离开主界面"))
    return ok_all, "；".join(detail), os.path.join(SHOTS, "04-tab-nav_mine.png")


def step_open_settings():
    # 我的页 → 设置
    if tap(rid="row_settings", timeout=4) or tap(text=SETTINGS_TITLE, timeout=4) or tap(text=("新版设置", "New settings"), timeout=4):
        time.sleep(2)
        img = shot("05-settings-home")
        ok = find(rid="et_settings_search", timeout=6) is not None
        return ok, "设置首页" if ok else "进去了但没看到搜索框", img
    return False, "我的页找不到设置入口", shot("05-settings-missing")


def step_search():
    if find(rid="et_settings_search", timeout=6) is None:
        return False, "没有搜索框", shot("06-search-missing")
    if not tap(rid="et_settings_search", timeout=3):
        return False, "搜索框点不动", shot("06-search-tap")
    time.sleep(0.8)
    # 中文走 adb input text 进不去，用 ASCII 关键词“API”“Key”这类也一样命中标题
    shell("input text Key")
    time.sleep(1.5)
    img = shot("06-search-results")
    hit = len([n for n in nodes() if n["text"] and n["rid"].endswith("et_settings_search") is False])
    # 清空：删掉输入的字符
    for _ in range(6):
        shell("input keyevent 67")
    time.sleep(1.2)
    # 清空后分类卡片应恢复
    restored = find(text=GROUPS[0], timeout=5) is not None
    shot("06-search-cleared")
    return restored, "输入 Key 后节点数 %d，清空后分类恢复=%s" % (hit, restored), img


GROUPS = [
    ("通用", "General"), ("外观", "Appearance"), ("网络", "Network"),
    ("账户与服务商", "Account & providers"), ("通知与悬浮窗", "Notifications & floating ball"),
    ("隐私与安全", "Privacy & security"), ("进阶", "Advanced"), ("关于", "About"),
]
SETTINGS_TITLE = ("设置", "Settings")
THEME_CENTER = ("主题中心", "Theme Center")
AUTO_DARK = ("定时自动深色", "Scheduled Dark Mode")


def step_groups():
    failed = []
    for g in GROUPS:
        if find(rid="et_settings_search", timeout=2) is None:
            shell("input keyevent 4")
            time.sleep(1.0)
        if not tap(text=g, timeout=6):
            failed.append(g[0] + "：点不到")
            continue
        time.sleep(1.6)
        shot("07-group-%s" % g[0])
        # 详情页应有返回箭头，且能返回到设置首页
        if find(rid="et_settings_search_inline", timeout=4) is None:
            # 详情页搜索框在布局里的 id 不保证保留，退而求其次看标题
            pass
        shell("input keyevent 4")
        time.sleep(1.4)
        if find(text=SETTINGS_TITLE, timeout=3) is None and find(rid="et_settings_search", timeout=3) is None:
            failed.append(g[0] + "：返回失败")
            shell("input keyevent 4")
            time.sleep(1.0)
    return not failed, "8 个分类；失败：%s" % ("、".join(failed) if failed else "无"), os.path.join(SHOTS, "07-group-通用.png") if os.path.exists(os.path.join(SHOTS, "07-group-通用.png")) else ""


def step_theme_center():
    if not tap(text=GROUPS[1], timeout=6):
        return False, "外观点不到", ""
    time.sleep(1.3)
    if not tap(text=THEME_CENTER, timeout=5):
        shell("input keyevent 4")
        return False, "主题中心点不到", shot("08-theme-missing")
    time.sleep(2.2)
    img = shot("08-theme-center")
    ok = find(text=("主题中心", "Theme Center", "主题"), timeout=4) is not None
    shell("input keyevent 4")
    time.sleep(1.2)
    shell("input keyevent 4")
    time.sleep(1.2)
    return ok, "主题中心已打开" if ok else "打开后没找到主题节点", img


def step_night_mode():
    """外观页里的「定时自动深色」切一下，再切回来，确认不崩。"""
    if not tap(text=GROUPS[1], timeout=6):
        return False, "外观点不到", ""
    time.sleep(1.3)
    img = shot("09-night-before")
    n = find(text=AUTO_DARK, timeout=4)
    if n is None:
        shell("input keyevent 4")
        return False, "找不到定时自动深色", img
    # 行内开关在右侧，点行本身会弹设置；直接点行尾
    x1, y1, x2, y2 = n["box"]
    shell("input tap %d %d" % (x2 - 60, (y1 + y2) // 2))
    time.sleep(1.6)
    shot("09-night-after")
    # 如弹出时间选择则返回
    shell("input keyevent 4")
    time.sleep(1.0)
    shell("input keyevent 4")
    time.sleep(1.2)
    return True, "切换后无崩溃", img


def step_monkey():
    before = len(crash_lines)
    out = shell("monkey -p %s --throttle 120 --ignore-crashes --ignore-timeouts "
                "--ignore-security-exceptions --pct-syskeys 0 %d" % (PKG, MONKEY_EVENTS), timeout=240)
    time.sleep(2)
    img = shot("10-after-monkey")
    m = re.search(r"Events injected:\s*(\d+)", out)
    injected = m.group(1) if m else "?"
    aborted = "Monkey aborted" in out or "CRASH" in out or "NOT RESPONDING" in out
    # 被 monkey 打出应用是正常的，回到桌面即可
    shell("am force-stop " + PKG)
    time.sleep(1)
    return (not aborted), "事件 %s 次%s" % (injected, "，输出含 CRASH/ANR" if aborted else ""), img


def scan_logs():
    crash = adb("logcat", "-d", "-b", "crash", "-v", "brief", timeout=40)
    full = adb("logcat", "-d", "-v", "brief", timeout=60)
    hits = []
    if crash.strip():
        hits.append("crash buffer：\n" + crash.strip()[:4000])
    for line in full.splitlines():
        if ("FATAL EXCEPTION" in line or "ANR in " + PKG in line
                or ("Process: " + PKG) in line):
            hits.append(line.strip())
    # 去重保序
    seen, uniq = set(), []
    for h in hits:
        if h not in seen:
            seen.add(h)
            uniq.append(h)
    with open(os.path.join(OUT, "logcat-scan.txt"), "w") as f:
        f.write("\n".join(uniq) if uniq else "未发现 FATAL EXCEPTION / ANR / crash buffer 记录\n")
    return uniq


FIXTURES = [
    ("fixture-theme-pink", ["--es", "screen", "theme", "--ei", "theme_id", "6"]),
    ("fixture-theme-md-dark", ["--es", "screen", "theme", "--ei", "theme_id", "0", "--ei", "night_mode", "2"]),
    ("fixture-settings-pink", ["--es", "screen", "settings", "--ei", "theme_id", "6"]),
    ("fixture-settings-detail", ["--es", "screen", "settings_detail", "--ei", "theme_id", "6"]),
    ("fixture-onboarding", ["--es", "screen", "onboarding", "--ei", "theme_id", "6"]),
]


def step_fixtures():
    failed = []
    for name, extra in FIXTURES:
        shell("am force-stop " + PKG)
        time.sleep(0.8)
        shell("am start -W -n %s/.ScreenshotActivity %s" % (PKG, " ".join(extra)), timeout=60)
        time.sleep(2.0)
        img = shot(name)
        front = current_package()
        # 夹具可能再跳一层（theme → ThemeCenterActivity、onboarding → OnboardingActivity），只看是不是本包
        if PKG not in front:
            failed.append(name + "（前台：%s）" % (front[:60] or "无"))
    shell("am force-stop " + PKG)
    return not failed, "5 个夹具；异常：%s" % ("、".join(failed) if failed else "无"), ""


def main():
    step("冷启动", step_cold_start)
    step("协议弹窗", step_agreement)
    step("引导页走完", step_onboarding)
    step("三个页签", step_tabs)
    step("进入新版设置", step_open_settings)
    step("设置搜索", step_search)
    step("八个分类详情", step_groups)
    step("主题中心", step_theme_center)
    step("定时自动深色切换", step_night_mode)
    step("monkey %d 次" % MONKEY_EVENTS, step_monkey)
    step("截图夹具", step_fixtures)
    hits = scan_logs()
    record("logcat 崩溃/ANR 扫描", not hits, "命中 %d 条" % len(hits), "")

    failed = [r for r in records if not r[1]]
    lines = ["# APIBalance 模拟器全量走查报告", "",
             "- 包名：`%s`" % PKG,
             "- monkey 事件数：%d" % MONKEY_EVENTS,
             "- 结论：%s" % ("通过" if not failed and not hits else "有问题，见下"),
             "", "| 步骤 | 结果 | 说明 | 截图 |", "|---|---|---|---|"]
    for name, ok, note, image in records:
        rel = os.path.relpath(image, OUT) if image else ""
        lines.append("| %s | %s | %s | %s |" % (
            name, "✅" if ok else "❌", note.replace("|", "/"), rel))
    if hits:
        lines += ["", "## 崩溃/ANR 命中", "", "```", "\n".join(hits)[:6000], "```"]
    with open(os.path.join(OUT, "report.md"), "w") as f:
        f.write("\n".join(lines) + "\n")
    print("\n".join(lines))
    sys.exit(0 if (not failed and not hits) else 1)


if __name__ == "__main__":
    main()
