#!/usr/bin/env python3
"""多屏设备矩阵专项检查：小屏/大屏/横竖屏旋转恢复/大字体/主题组合。

只依赖 adb + uiautomator，使用 debug 包里的 ScreenshotActivity 夹具和真实 MainActivity。
每个检查项都会记录实际屏幕尺寸、节点 bounds 与截图，失败时退出码为 1。
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = os.environ.get("APIBALANCE_PKG", "asia.rxh.apibalance")
OUT = os.environ.get("MATRIX_OUT", "device-matrix-report")
SHOTS = os.path.join(OUT, "shots")
DUMP_REMOTE = "/sdcard/apibalance_matrix.xml"
records = []

os.makedirs(SHOTS, exist_ok=True)


def adb(*args, timeout=60, binary=False):
    cmd = ["adb"] + [str(a) for a in args]
    try:
        p = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                           timeout=timeout)
    except subprocess.TimeoutExpired:
        return b"" if binary else ""
    out = p.stdout
    return out if binary else out.decode("utf-8", "replace")


def shell(cmd, timeout=60):
    return adb("shell", cmd, timeout=timeout)


def shot(name):
    path = os.path.join(SHOTS, name + ".png")
    try:
        with open(path, "wb") as f:
            f.write(adb("exec-out", "screencap", "-p", timeout=45, binary=True))
    except OSError:
        pass
    return path


def screen_bounds():
    # 优先用 WindowManager 当前显示尺寸：部分系统（如 API 37）在 wm size 覆盖后
    # screencap / 布局坐标会按旋转后的方向走，而 wm size 仍报未旋转的覆盖值。
    cur = shell("dumpsys window displays | grep -m1 -E 'cur=[0-9]+x[0-9]+'")
    m = re.search(r"cur=(\d+)x(\d+)", cur)
    if m:
        return int(m.group(1)), int(m.group(2))
    out = shell("wm size")
    m = (re.search(r"Override size:\s*(\d+)x(\d+)", out)
         or re.search(r"Physical size:\s*(\d+)x(\d+)", out))
    if not m:
        return 1080, 2340
    return int(m.group(1)), int(m.group(2))


def display_density():
    out = shell("wm density")
    m = re.search(r"Override density:\s*(\d+)", out) or re.search(r"Physical density:\s*(\d+)", out)
    return int(m.group(1)) if m else 440


def set_display(w=None, h=None, density=None):
    """重置后设置逻辑分辨率/密度；传 None 表示恢复默认。等配置真正稳定再继续。"""
    shell("wm size reset")
    shell("wm density reset")
    if w and h:
        shell("wm size %dx%d" % (w, h))
    if density:
        shell("wm density %d" % density)
    time.sleep(2.0)
    # 改分辨率/密度时系统 Launcher 可能自己崩或卡死；先清掉它并隐藏系统错误弹窗，
    # 否则 "Pixel Launcher keeps stopping" 会盖在应用上方挡住 uiautomator。
    shell("settings put global hide_error_dialogs 1")
    shell("am force-stop com.google.android.apps.nexuslauncher")
    collapse_shade()
    time.sleep(1.5)
    # 覆盖尺寸后必须再锁一次方向：API 37 等系统会把横向形状的覆盖尺寸
    # 自动旋转 90°，导致后续“大屏竖屏/中屏”实际按横屏布局，尺寸断言全部错位。
    set_rotation(0)
    time.sleep(1.0)


def set_rotation(rot):
    sdk = int((shell("getprop ro.build.version.sdk").strip() or "30").split(".")[0])
    if sdk >= 30:
        shell("wm user-rotation lock %d" % rot)
    shell("settings put system accelerometer_rotation 0")
    shell("settings put system user_rotation %d" % rot)
    time.sleep(1.5)


def nodes(timeout=8):
    deadline = time.time() + timeout
    while time.time() < deadline:
        shell("rm -f " + DUMP_REMOTE)
        shell("uiautomator dump " + DUMP_REMOTE, timeout=35)
        raw = shell("cat " + DUMP_REMOTE, timeout=25)
        if raw and "<hierarchy" in raw:
            try:
                root = ET.fromstring(raw[raw.index("<hierarchy"):])
            except ET.ParseError:
                time.sleep(1.0)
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
                    "box": [int(v) for v in box],
                })
            if out:
                return out
        time.sleep(0.8)
    return []


def find_node(rid=None, text=None, timeout=8.0):
    deadline = time.time() + timeout
    while True:
        for n in nodes(timeout=5):
            if rid and n["rid"].endswith(":id/" + rid):
                return n
            if text and text in n["text"]:
                return n
        if time.time() >= deadline:
            return None
        time.sleep(0.6)


def current_activity():
    for key in ("mResumedActivity", "topResumedActivity"):
        out = shell("dumpsys activity activities | grep -m 1 '%s'" % key)
        if PKG in out:
            return out.strip()
    return ""


def collapse_shade():
    """收掉可能被 monkey/系统拉下的通知栏，避免遮挡页面导致找不到应用节点。"""
    shell("cmd statusbar collapse")
    time.sleep(0.25)


def swipe_up_screen(top_frac=0.70, bottom_frac=0.32, ms=220):
    w, h = screen_bounds()
    x = w // 2
    shell("input swipe %d %d %d %d %d" % (
        x, int(h * top_frac), x, int(h * bottom_frac), ms))
    time.sleep(0.8)


def launch(screen, extra=None, wait=2.2):
    shell("am force-stop " + PKG)
    collapse_shade()
    time.sleep(0.4)
    args = ["--es", "screen", screen] + (extra or [])
    shell("am start -W -n %s/.ScreenshotActivity %s" % (PKG, " ".join(args)), timeout=55)
    time.sleep(wait)
    collapse_shade()


def record(name, ok, note="", image=""):
    records.append((name, bool(ok), note, image or ""))
    print(("PASS " if ok else "FAIL ") + name + (" | " + note if note else ""), flush=True)


def check_node(name, rid=None, text=None, max_width_px=None, min_width_px=None,
               min_height_px=None, require_visible=True, timeout=8.0):
    try:
        n = find_node(rid=rid, text=text, timeout=timeout)
        if n is None:
            record(name, False, "未找到节点 rid=%s text=%s" % (rid, text), shot("fail-" + name))
            return False
        w, h = screen_bounds()
        x1, y1, x2, y2 = n["box"]
        nw, nh = x2 - x1, y2 - y1
        issues = []
        if nw <= 0 or nh <= 0:
            issues.append("节点尺寸为 0")
        if x1 < -2 or x2 > w + 2:
            issues.append("横向越界 [%d,%d] 屏幕宽 %d" % (x1, x2, w))
        if max_width_px is not None and nw > max_width_px + 4:
            issues.append("宽度 %d 超过上限 %d" % (nw, max_width_px))
        if min_width_px is not None and nw < min_width_px:
            issues.append("宽度 %d 小于下限 %d" % (nw, min_width_px))
        if min_height_px is not None and nh < min_height_px:
            issues.append("高度 %d 小于下限 %d" % (nh, min_height_px))
        if require_visible and (y2 <= 0 or y1 >= h):
            issues.append("纵向不可见 [%d,%d] 屏幕高 %d" % (y1, y2, h))
        img = shot(name.replace("/", "_"))
        note = "bounds=%s 屏幕=%dx%d" % (n["box"], w, h)
        if issues:
            note += "；" + "；".join(issues)
        record(name, not issues, note, img)
        return not issues
    except Exception as e:
        record(name, False, "异常：%r" % (e,), "")
        return False


def check_front(name, expected_activity=None):
    front = current_activity()
    ok = PKG in front and (not expected_activity or expected_activity in front)
    record(name, ok, "前台：%s" % (front[:90] or "无"), shot(name.replace("/", "_")))
    return ok


# ---------------------------------------------------------------- 场景

def small_screen_checks():
    w, h = 320, 640
    set_display(w, h, 160)
    record("小屏 320x640@160 逻辑尺寸", True, "wm size=320x640 density=160")

    launch("settings_detail", ["--es", "open_group", "home"], wait=2.8)
    check_front("小屏设置首页-前台", "MainActivity")
    check_node("小屏设置首页-搜索框", rid="et_settings_search")

    launch("settings_detail", ["--es", "open_group", "appearance"], wait=2.8)
    check_front("小屏设置详情-前台", "MainActivity")
    check_node("小屏设置详情-标题", rid="tv_settings_title")
    check_node("小屏设置详情-主题行", rid="btn_theme", timeout=10.0)

    launch("balance", [], wait=2.5)
    check_front("小屏余额夹具-前台", "ScreenshotActivity")
    # 320x640 上总额卡片可能有一部分落在首屏滚动区下方，先上滑把大数字滚进视口再校验。
    swipe_up_screen(0.68, 0.38)
    check_node("小屏余额-总额数字", rid="tv_total_balance")
    check_node("小屏余额-总额卡片", rid="card_total")

    launch("provider", [], wait=2.5)
    check_front("小屏服务商网格-前台", "ProviderCenterActivity")

    # 小屏横屏（640x320dp）：检查标题与卡片不横向溢出
    set_display(640, 320, 160)
    launch("balance", [], wait=2.5)
    check_front("小屏横屏余额-前台", "ScreenshotActivity")
    # 640x320 高度只有 320px，总额卡片首屏下半截被滚动视口裁掉，上滑后再校验横向不越界。
    swipe_up_screen(0.70, 0.40)
    check_node("小屏横屏余额-总额数字", rid="tv_total_balance")
    check_node("小屏横屏余额-总额卡片", rid="card_total")
    launch("settings_detail", ["--es", "open_group", "appearance"], wait=2.8)
    check_front("小屏横屏设置-前台", "MainActivity")
    check_node("小屏横屏设置-标题", rid="tv_settings_title")


def large_screen_checks():
    # 1600dp 宽：页面应被 Adaptive 限宽到 1120dp 并居中
    set_display(1600, 2560, 160)
    record("大屏 1600x2560@160 逻辑尺寸", True, "wm size=1600x2560 density=160")

    launch("settings_detail", ["--es", "open_group", "home"], wait=3.0)
    check_front("大屏设置首页-前台", "MainActivity")
    ok = check_node("大屏设置首页-搜索框限宽", rid="et_settings_search", max_width_px=1128)
    n = find_node(rid="et_settings_search", timeout=1)
    if n:
        x1, _, x2, _ = n["box"]
        centered = x1 >= 200 and x2 <= 1400
        record("大屏设置首页-居中留白", centered,
               "bounds=%s，期望左右各留约 240px" % (n["box"],), shot("large-settings"))
    else:
        ok = False
        record("大屏设置首页-居中留白", False, "没有搜索框节点", "")

    launch("theme", ["--ei", "theme_id", "0"], wait=2.8)
    check_front("大屏主题中心-前台", "ThemeCenterActivity")
    check_node("大屏主题中心-标题", rid="tc_title")
    check_node("大屏主题中心-返回", rid="tc_back")

    launch("provider", [], wait=2.8)
    check_front("大屏服务商网格-前台", "ProviderCenterActivity")
    n = find_node(rid="pc_title", timeout=4)
    if n:
        x1, y1, x2, y2 = n["box"]
        record("大屏服务商-标题可见", x2 > x1 and (y2 > y1), "bounds=%s" % (n["box"],), shot("large-provider"))
    else:
        record("大屏服务商-标题可见", False, "未找到 pc_title", "")

    # 中等宽度（近似折叠屏展开/小平板）：850dp -> 三列网格 + 限宽
    set_display(850, 1200, 160)
    launch("theme", ["--ei", "theme_id", "4"], wait=2.8)
    check_front("折叠/中屏主题中心-前台", "ThemeCenterActivity")
    check_node("折叠/中屏主题中心-标题", rid="tc_title")
    launch("provider", [], wait=2.5)
    check_front("折叠/中屏服务商-前台", "ProviderCenterActivity")


def rotation_restore_check():
    set_display()  # 恢复模拟器原生分辨率
    set_rotation(0)

    launch("settings_detail", ["--es", "open_group", "appearance"], wait=3.0)
    check_front("旋转前设置页-前台", "MainActivity")
    before = find_node(rid="btn_theme", timeout=8)
    record("旋转前设置页-主题行", before is not None,
           "bounds=%s" % (before["box"] if before else "无"), shot("rotate-before"))

    set_rotation(1)
    time.sleep(2.0)
    orient = shell("dumpsys input | grep -m1 SurfaceOrientation")
    check_front("旋转后设置页-前台", "MainActivity")
    after = find_node(rid="btn_theme", timeout=8)
    record("旋转后设置页-仍在设置页", after is not None,
           "SurfaceOrientation=%s，主题行=%s" % (orient.strip(),
                                                after["box"] if after else "无"),
           shot("rotate-after"))
    if after is not None:
        w, h = screen_bounds()
        x1, y1, x2, y2 = after["box"]
        record("旋转后设置页-主题行不越界", x1 >= -2 and x2 <= max(w, h) + 2 and x2 > x1,
               "bounds=%s 屏幕范围=%dx%d" % (after["box"], w, h), "")
        if before is not None:
            bw = before["box"][2] - before["box"][0]
            aw = x2 - x1
            record("旋转后设置页-确实发生旋转", aw > int(bw * 1.15),
                   "旋转前宽=%d，旋转后宽=%d" % (bw, aw), "")
    else:
        record("旋转后设置页-确实发生旋转", False, "旋转后页面不在设置页", "")

    set_rotation(0)
    time.sleep(1.5)


def font_scale_check():
    set_display()
    shell("settings put system font_scale 1.0")
    time.sleep(1.5)
    launch("settings_detail", ["--es", "open_group", "appearance"], wait=3.0)
    base = find_node(rid="btn_theme", timeout=8)
    base_h = (base["box"][3] - base["box"][1]) if base else 0
    record("字号基准-主题行", base is not None and base_h > 0,
           "height=%d" % base_h, shot("font-base"))

    shell("settings put system font_scale 2.0")
    time.sleep(2.0)
    shell("am force-stop " + PKG)
    launch("settings_detail", ["--es", "open_group", "appearance"], wait=3.0)
    check_front("大字体 2.0-前台", "MainActivity")
    big = find_node(rid="btn_theme", timeout=8)
    big_h = (big["box"][3] - big["box"][1]) if big else 0
    grew = base_h > 0 and big_h > int(base_h * 1.08)
    record("大字体 2.0-主题行自适应增高", big is not None and grew,
           "基准 height=%d，2.0x height=%d" % (base_h, big_h), shot("font-2x"))
    if big is not None:
        w, h = screen_bounds()
        x1, _, x2, _ = big["box"]
        record("大字体 2.0-主题行横向不越界", x1 >= -2 and x2 <= w + 2,
               "bounds=%s 屏幕=%dx%d" % (big["box"], w, h), "")

    # 设置首页搜索框在大字体下也不应横向溢出
    launch("settings_detail", ["--es", "open_group", "home"], wait=2.8)
    check_node("大字体 2.0-设置搜索框", rid="et_settings_search")

    shell("settings put system font_scale 1.0")
    time.sleep(1.5)


def theme_combination_check():
    set_display()
    # 8 套主题都打开主题中心，确认主题切换页不崩、标题可见
    for tid in range(8):
        launch("theme", ["--ei", "theme_id", str(tid)], wait=2.2)
        ok = PKG in current_activity() and find_node(rid="tc_title", timeout=6) is not None
        record("主题 %d-主题中心可用" % tid, ok,
               "前台：%s" % current_activity()[:75], shot("theme-%d" % tid))

    # 8 种手选强调色 × 夜间模式，在主题中心确认切换后不崩
    for ci in range(8):
        launch("theme", ["--ei", "theme_id", "0", "--ei", "color_index", str(ci),
                         "--ei", "night_mode", "2"], wait=2.0)
        ok = "ThemeCenterActivity" in current_activity()
        record("强调色 %d-夜间主题中心" % ci, ok,
               "前台：%s" % current_activity()[:75], "")

    # 粉色主题设置详情 + 引导页（引导页窄分屏/小屏适配回归）
    launch("settings_detail", ["--ei", "theme_id", "6", "--es", "open_group", "appearance"], wait=2.6)
    check_front("粉色主题设置详情-前台", "MainActivity")
    check_node("粉色主题设置详情-标题", rid="tv_settings_title")
    launch("onboarding", ["--ei", "theme_id", "6"], wait=2.6)
    check_front("粉色主题引导页-前台", "OnboardingActivity")


def scan_logs():
    crash = adb("logcat", "-d", "-b", "crash", "-v", "brief", timeout=35)
    full = adb("logcat", "-d", "-v", "brief", timeout=45)
    hits = []
    if crash.strip():
        # 只保留本应用的崩溃段；矩阵改分辨率/旋转时系统 Launcher 可能自己崩，不算本应用问题。
        for section in crash.split("--------- beginning of crash"):
            if PKG in section:
                hits.append("crash buffer (本应用):\n" + section.strip()[:3000])
    for line in full.splitlines():
        if "ANR in " + PKG in line or ("Process: " + PKG) in line:
            hits.append(line.strip())
    uniq = []
    for h in hits:
        if h not in uniq:
            uniq.append(h)
    with open(os.path.join(OUT, "logcat-scan.txt"), "w") as f:
        f.write("\n".join(uniq) if uniq else "未发现 FATAL EXCEPTION / ANR / crash buffer 记录\n")
    record("logcat 崩溃/ANR 扫描", not uniq, "命中 %d 条" % len(uniq))


def main():
    os.makedirs(OUT, exist_ok=True)
    shell("settings put global hide_error_dialogs 1")
    collapse_shade()
    shell("settings put system font_scale 1.0")
    set_rotation(0)
    shell("appops set %s SYSTEM_ALERT_WINDOW allow" % PKG)
    adb("logcat", "-c", timeout=30)
    adb("logcat", "-b", "crash", "-c", timeout=30)
    info = "SDK=%s 机型=%s" % (shell("getprop ro.build.version.sdk").strip(),
                             shell("getprop ro.product.model").strip())
    record("设备信息", True, info)

    small_screen_checks()
    large_screen_checks()
    rotation_restore_check()
    font_scale_check()
    theme_combination_check()
    scan_logs()

    try:
        set_display()
        shell("settings put system font_scale 1.0")
        set_rotation(0)
    except Exception:
        pass

    failed = [r for r in records if not r[1]]
    lines = ["# APIBalance 多设备/多主题矩阵走查报告", "",
             "- 设备：%s" % info,
             "- 结论：%s" % ("通过" if not failed else "有问题，共 %d 项失败" % len(failed)),
             "", "| 检查项 | 结果 | 说明 | 截图 |", "|---|---|---|---|"]
    for name, ok, note, image in records:
        rel = os.path.relpath(image, OUT) if image else ""
        lines.append("| %s | %s | %s | %s |" % (
            name, "✅" if ok else "❌", note.replace("|", "/"), rel))
    with open(os.path.join(OUT, "report.md"), "w") as f:
        f.write("\n".join(lines) + "\n")
    print("\n".join(lines))
    sys.exit(0 if not failed else 1)


if __name__ == "__main__":
    main()
