#!/usr/bin/env python3
"""APIBalance 模拟器全量走查：纯 adb + uiautomator，不依赖 Appium。

流程：冷启动 → 协议弹窗 → 引导页 → 登录页校验 → 新版设置搜索 → 八个分类详情
      → 主题中心 → 定时深色弹窗 → monkey 250 次 → 扫 logcat 崩溃/ANR → 截图夹具。
不依赖登录成功：设置页走 MainActivity 自带的 open_group 深链（unlocked 默认 true），
三个主标签页与主题/关于/安全中心等页面由 debug 夹具 ScreenshotActivity 覆盖渲染。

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
OUT = os.environ.get("SMOKE_OUT", "smoke")
SHOTS = os.path.join(OUT, "shots")
DUMP_REMOTE = "/sdcard/apibalance_window.xml"
MONKEY_EVENTS = int(os.environ.get("SMOKE_MONKEY_EVENTS", "250"))

AGREE = ("同意并继续", "Agree and continue")
SETTINGS_TITLE = ("设置", "Settings")
THEME_CENTER = ("主题中心", "Theme Center", "Theme center")
AUTO_DARK = ("定时自动深色", "Scheduled Dark Mode")
GROUPS = [
    ("通用", "General"), ("外观", "Appearance"), ("网络", "Network"),
    ("账户与服务商", "Account & providers"), ("通知与悬浮窗", "Notifications & floating ball"),
    ("隐私与安全", "Privacy & security"), ("进阶", "Advanced"), ("关于", "About"),
]

os.makedirs(SHOTS, exist_ok=True)
records = []          # (name, ok, note, shot)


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


def screen_bounds():
    """当前逻辑屏幕宽高：优先 wm size 的 Override，适配小屏/大屏矩阵。"""
    out = shell("wm size")
    m = (re.search(r"Override size:\s*(\d+)x(\d+)", out)
         or re.search(r"Physical size:\s*(\d+)x(\d+)", out))
    if not m:
        return 1080, 2340
    return int(m.group(1)), int(m.group(2))


def swipe_up(top_frac=0.77, bottom_frac=0.30, ms=220):
    w, h = screen_bounds()
    x = w // 2
    shell("input swipe %d %d %d %d %d" % (
        x, int(h * top_frac), x, int(h * bottom_frac), ms))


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
    """当前窗口节点列表：[{text, desc, rid, cls, enabled, box}]。uiautomator 偶发不落地，重试 4 次。"""
    for _ in range(4):
        shell("rm -f " + DUMP_REMOTE)
        shell("uiautomator dump " + DUMP_REMOTE, timeout=40)
        raw = shell("cat " + DUMP_REMOTE, timeout=30)
        if raw and "<hierarchy" in raw:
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


def tap_node(n):
    x1, y1, x2, y2 = n["box"]
    shell("input tap %d %d" % ((x1 + x2) // 2, (y1 + y2) // 2))
    time.sleep(1.0)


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


def tap(text=None, rid=None, desc=None, timeout=8.0):
    n = find(text=text, rid=rid, desc=desc, timeout=timeout)
    if n is None:
        return False
    tap_node(n)
    return True


def current_package():
    """返回前台 Activity 的原始行（含包名/类名），找不到时返回空串。"""
    for key in ("mResumedActivity", "topResumedActivity"):
        txt = shell("dumpsys activity activities | grep -m 1 '%s'" % key)
        if PKG in txt:
            return txt.strip()
    return ""


def visible_texts(limit=12):
    out = []
    for n in nodes():
        t = n["text"].strip()
        if t and len(t) < 40 and t not in out:
            out.append(t)
        if len(out) >= limit:
            break
    return " / ".join(out)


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

def dismiss_update_notice():
    """冷启动可能弹更新公告，检测到就点掉，避免挡后面所有控件。"""
    if find(text=("What's new", "更新公告"), timeout=1.8) is None:
        return False
    for lbl in (("Got it",), ("Cancel",), ("知道了",), ("取消",)):
        if tap(text=lbl, timeout=2.0):
            time.sleep(1.5)
            return True
    shell("input keyevent 4")
    time.sleep(1.0)
    return True


def step_cold_start():
    adb("logcat", "-c")
    shell("am force-stop " + PKG)
    time.sleep(1)
    shell("am start -W -n %s/.ui.MainActivity" % PKG, timeout=60)
    time.sleep(3)
    img = shot("01-cold-start")
    front = current_package()
    return (PKG in front), "前台：%s" % front[:80], img


def step_agreement():
    # 首次装的协议弹窗：按钮在长正文下方（已修限高）。点完要确认弹窗真的消失，没消失就重试。
    for attempt in range(8):
        if find(text=("Terms of Service", "用户协议", "服務協議", "隐私政策"), timeout=0.8) is None:
            return True, "协议弹窗已关闭", shot("03-agreement")
        if tap(text=AGREE, timeout=1.2) or tap(rid="dialog_positive", timeout=1.2):
            time.sleep(1.8)
            continue
        swipe_up(0.77, 0.30, 220)
        time.sleep(0.9)
    gone = find(text=("Terms of Service", "用户协议", "服務協議"), timeout=1.0) is None
    return gone, "已同意协议" if gone else "协议弹窗仍在", shot("03-agreement")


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
    if find(text=AGREE, timeout=3) is not None:
        tap(text=AGREE, timeout=3)
        time.sleep(1.5)
    img = shot("02-onboarding-end")
    ok = "MainActivity" in current_package()
    return ok, "走过 %d 页，前台：%s" % (pages, current_package()[:70]), img


def step_update_notice():
    """首次进主界面会弹「What's new」更新公告：应能点“知道了/Got it”关闭，且关掉后不崩。"""
    title = find(text=("What's new", "更新内容", "更新了啥"), timeout=2)
    if title is None:
        return True, "无更新公告弹窗", shot("03b-notice-none")
    img = shot("03b-update-notice")
    closed = False
    last_box = None
    for _ in range(3):
        if title["text"] not in visible_texts(30) and "What's new" not in " ".join(visible_texts(30)):
            closed = True
            break
        # 必须点正向按钮 dialog_positive；不能用文字元组扫，否则会先匹配到排在前面的 Cancel，
        # Cancel 不会写入 shown_version，下一次冷启动又会弹。
        n = find(rid="dialog_positive", timeout=1.5)
        if n is None:
            n = find(text=("Got it", "知道了"), timeout=1.5)
        if n is not None:
            last_box = n["box"]
            tap_node(n)
        time.sleep(1.8)
        texts = " ".join(visible_texts(30))
        closed = "What's new" not in texts and "更新内容" not in texts and "更新了啥" not in texts
        if closed:
            break
    img2 = shot("03b-update-notice-closed")
    return closed, ("公告弹窗已关闭" if closed else "公告弹窗仍在（最后点击按钮=%s）" % (last_box,)), img2


def step_login_validation():
    """登录页（旧版查余额页）：空 Key 点查询应出错误提示；填假 Key 点查询不能崩。"""
    if find(rid="btn_query", timeout=5) is None:
        return True, "未出现登录页", shot("04-login-skip")
    tap(rid="btn_query", timeout=4)
    time.sleep(1.2)
    err = find(rid="tv_error", timeout=3)
    err_ok = err is not None and err["text"].strip() != ""
    shot("04-login-empty-key")
    if not tap(rid="et_api_key", timeout=3):
        return False, "Key 输入框点不到", ""
    time.sleep(0.5)
    shell("input text sk-1234567890abcdef1234567890abcdef")
    time.sleep(0.8)
    tap(rid="btn_query", timeout=4)
    time.sleep(4.5)
    img = shot("04-login-fake-key")
    front = current_package()
    ok = err_ok and PKG in front
    return ok, "空 Key 校验：%s；假 Key 查询后前台：%s" % (
        "有错误提示" if err_ok else "没看到错误提示", front[:50]), img


def step_open_settings():
    """未登录时用 MainActivity 的 open_group 深链直接打开新版设置首页。"""
    shell("am force-stop " + PKG)
    time.sleep(1)
    shell("am start -W -n %s/.ui.MainActivity --es open_group home" % PKG, timeout=60)
    time.sleep(3)
    dismiss_update_notice()
    img = shot("05-settings-home")
    ok = find(rid="et_settings_search", timeout=8) is not None
    return ok, "设置首页" if ok else "没看到搜索框", img


def step_search():
    if find(rid="et_settings_search", timeout=6) is None:
        return False, "没有搜索框", shot("06-search-missing")
    if not tap(rid="et_settings_search", timeout=3):
        return False, "搜索框点不动", shot("06-search-tap")
    time.sleep(0.8)
    # 中文走 adb input text 进不去，用 ASCII 关键词“Key”命中带 Key 的设置行
    shell("input text Key")
    time.sleep(1.5)
    img = shot("06-search-results")
    # 清空：删掉输入的字符
    for _ in range(6):
        shell("input keyevent 67")
    time.sleep(1.2)
    restored = find(text=GROUPS[0], timeout=5) is not None
    shot("06-search-cleared")
    return restored, "清空后分类恢复=%s" % restored, img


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
        shell("input keyevent 4")
        time.sleep(1.4)
        if find(rid="et_settings_search", timeout=3) is None:
            failed.append(g[0] + "：返回设置首页失败")
            shell("input keyevent 4")
            time.sleep(1.0)
    img = os.path.join(SHOTS, "07-group-%s.png" % GROUPS[0][0])
    return not failed, "8 个分类；失败：%s" % ("、".join(failed) if failed else "无"), img if os.path.exists(img) else ""


def step_theme_center():
    if not tap(text=GROUPS[1], timeout=6):
        return False, "外观点不到", ""
    time.sleep(1.3)
    if not tap(text=THEME_CENTER, timeout=5):
        shell("input keyevent 4")
        return False, "主题中心点不到", shot("08-theme-missing")
    time.sleep(2.2)
    img = shot("08-theme-center")
    ok = find(text=("Theme center", "Theme Center", "主题中心", "Live preview"), timeout=4) is not None
    shell("input keyevent 4")
    time.sleep(1.2)
    shell("input keyevent 4")
    time.sleep(1.2)
    return ok, "主题中心已打开" if ok else "打开后没找到主题节点", img


def step_auto_dark_dialog():
    """外观页的「定时自动深色」：点行弹起点选择器，再按返回，确认弹窗前后的页面不崩。"""
    if not tap(text=GROUPS[1], timeout=6):
        return False, "外观点不到", ""
    time.sleep(1.3)
    img = shot("09-before-auto-dark")
    if not tap(text=AUTO_DARK, timeout=4):
        # 专业模式默认关闭，定时自动深色行按设计隐藏；改用 debug 夹具验证同一个时间选择器。
        shell("am force-stop " + PKG)
        time.sleep(0.8)
        shell("am start -W -n %s/.ScreenshotActivity --es screen time_dialog" % PKG, timeout=55)
        time.sleep(2.0)
        shot("09-auto-dark-dialog")
        dialog_ok = (find(text=("取消", "Cancel"), timeout=3) is not None
                     or "20:00" in visible_texts(30))
        shell("input keyevent 4")
        time.sleep(0.8)
        shell("input keyevent 4")
        time.sleep(1.0)
        return dialog_ok, ("专业模式关闭时用夹具验证时间选择器" if dialog_ok
                           else "时间选择器夹具未弹出"), img
    time.sleep(1.5)
    shot("09-auto-dark-dialog")
    shell("input keyevent 4")
    time.sleep(1.0)
    shell("input keyevent 4")
    time.sleep(1.5)
    shell("input keyevent 4")
    time.sleep(1.2)
    ok = PKG in current_package()
    return ok, "弹窗开关后无崩溃" if ok else "退出应用", img


def step_float_style():
    """悬浮球样式弹窗 + 真实悬浮球：授权悬浮窗→打开开关→回桌面看小球→改形状看效果。"""
    shell("appops set %s SYSTEM_ALERT_WINDOW allow" % PKG)
    shell("am force-stop " + PKG)
    time.sleep(1)
    shell("am start -W -n %s/.ui.MainActivity --es open_group notify" % PKG, timeout=60)
    time.sleep(3)
    # 冷启动可能先弹更新公告，点掉再找控件
    dismiss_update_notice()
    # 打开悬浮窗开关
    sw = find(rid="sw_float", timeout=5)
    if sw is None:
        tap(text=GROUPS[4], timeout=6)
        time.sleep(1.5)
        sw = find(rid="sw_float", timeout=5)
    if sw is None:
        return False, "找不到悬浮窗开关", shot("11-float-missing")
    if not sw.get("enabled", True) or sw["text"].strip() in ("OFF", "关"):
        tap_node(sw)
    else:
        tap_node(sw)
    time.sleep(2.5)
    # 样式入口可能需要滚动
    row = find(text=("悬浮球样式", "Floating ball style"), timeout=4)
    if row is None:
        swipe_up(0.73, 0.30, 260)
        time.sleep(1.0)
        row = find(text=("悬浮球样式", "Floating ball style"), timeout=4)
    if row is None:
        return False, "找不到悬浮球样式入口", shot("11-float-row-missing")
    tap_node(row)
    time.sleep(1.8)
    img = shot("11-float-style-dialog")
    # 切形状：圆形 → 极简玻璃
    for label, name in [(("圆形", "Circle"), "11-float-preview-circle"),
                        (("极简玻璃", "Glass"), "11-float-preview-glass")]:
        if tap(text=label, timeout=4):
            time.sleep(1.0)
            shot(name)
    done = find(text=("完成", "Done"), timeout=3)
    if done is not None:
        tap_node(done)
    time.sleep(1.0)
    # 回桌面看真实小球
    shell("input keyevent 3")
    time.sleep(2.0)
    shot("11-float-ball-home")
    shell("am start -W -n %s/.ui.MainActivity --es open_group notify" % PKG, timeout=60)
    time.sleep(2)
    return True, "悬浮球样式弹窗与桌面小球已截图", img


def step_debug_result():
    """调试页：关于→连点版本号 7 次进入调试页→滚到底点「供应商配置」→结果卡片要出现在最底部并自动滚进视野。"""
    shell("am force-stop " + PKG)
    time.sleep(1)
    shell("am start -W -n %s/.ui.MainActivity --es open_group about" % PKG, timeout=60)
    time.sleep(2.5)
    dismiss_update_notice()
    row = find(text=("Version & contact", "版本信息与联系方式", "版本資訊與聯絡方式"), timeout=5)
    if row is None:
        for _ in range(4):
            swipe_up(0.73, 0.30, 240)
            time.sleep(0.8)
            row = find(text=("Version & contact", "版本信息与联系方式", "版本資訊與聯絡方式"), timeout=2)
            if row is not None:
                break
    if row is None:
        return False, "找不到关于入口", shot("12-debug-no-about")
    tap_node(row)
    time.sleep(1.6)
    ver = find(rid="tv_version", timeout=4)
    if ver is None:
        return False, "关于页没有版本号", shot("12-debug-no-version")
    for _ in range(7):
        x1, y1, x2, y2 = ver["box"]
        shell("input tap %d %d" % ((x1 + x2) // 2, (y1 + y2) // 2))
        time.sleep(0.25)
    time.sleep(1.5)
    if find(rid="btn_debug_close", timeout=4) is None:
        return False, "连点版本号没进调试页", shot("12-debug-not-open")
    # 滚到最底找供应商配置按钮
    target = None
    for _ in range(10):
        target = find(rid="btn_provider_info", timeout=1.5)
        if target is not None:
            break
        swipe_up(0.77, 0.256, 220)
        time.sleep(0.7)
    if target is None:
        return False, "找不到供应商配置按钮", shot("12-debug-no-btn")
    tap_node(target)
    time.sleep(1.5)
    shot("12-debug-result-dialog")
    okbtn = find(text=("好", "OK", "知道了"), timeout=3)
    if okbtn is not None:
        tap_node(okbtn)
    time.sleep(1.2)
    img = shot("12-debug-result")
    tv = find(rid="tv_test_result", timeout=4)
    exp = find(rid="btn_export_diag", timeout=2)
    if tv is None:
        return False, "结果卡片没有出现在可见区域", img
    has_text = ("Provider configuration" in tv["text"] or "供应商配置" in tv["text"]
                or "Agordo" in tv["text"])
    _sw, sh = screen_bounds()
    on_screen = tv["box"][3] <= sh and tv["box"][1] >= 0
    below = exp is None or tv["box"][1] >= exp["box"][3] - 8
    ok = has_text and on_screen and below
    return ok, "结果可见=%s 在最后一个按钮下方=%s 自动滚到底=%s" % (has_text, below, on_screen), img


def step_monkey():
    out = shell("monkey -p %s --throttle 120 --ignore-crashes --ignore-timeouts "
                "--ignore-security-exceptions --pct-syskeys 0 %d" % (PKG, MONKEY_EVENTS), timeout=240)
    time.sleep(2)
    img = shot("10-after-monkey")
    m = re.search(r"Events injected:\s*(\d+)", out)
    injected = m.group(1) if m else "?"
    aborted = "Monkey aborted" in out or "CRASH" in out or "NOT RESPONDING" in out
    shell("am force-stop " + PKG)
    time.sleep(1)
    return (not aborted), "事件 %s 次%s" % (injected, "，输出含 CRASH/ANR" if aborted else ""), img


def step_device_matrix():
    """多屏/旋转/大字体/主题组合专项走查，产物写入 smoke/matrix/report.md。"""
    if os.environ.get("SMOKE_SKIP_MATRIX") == "1":
        return True, "已跳过设备矩阵", ""
    script = os.path.join(os.path.dirname(os.path.abspath(__file__)), "device_matrix_check.py")
    if not os.path.exists(script):
        return False, "缺少 device_matrix_check.py", ""
    env = dict(os.environ)
    env["MATRIX_OUT"] = os.path.join(OUT, "matrix")
    try:
        p = subprocess.run([sys.executable, script], env=env,
                           stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=600)
        tail = p.stdout.decode("utf-8", "replace")[-1500:]
        with open(os.path.join(OUT, "matrix-console.log"), "w") as f:
            f.write(p.stdout.decode("utf-8", "replace"))
        ok = p.returncode == 0
        return ok, ("多屏矩阵通过" if ok else "多屏矩阵有失败项") + "（smoke/matrix/report.md）\n" + tail, ""
    except Exception as e:
        return False, "多屏矩阵执行异常：%r" % (e,), ""


def step_extra_api24():
    """在 API 31 任务里额外启动一台 API 24(Android 7.0) 模拟器，覆盖最低支持版本。

    已有 workflow 的 api_level 下拉只到 31/34/35/37，不能直接传 24；这里用同一台
    GitHub 机器上已开启的 KVM 再起一台 5556 端口模拟器，安装同一个 debug APK 并
    递归执行本走查脚本，报告写入 smoke/api24/report.md。
    """
    if os.environ.get("SMOKE_SKIP_API24") == "1":
        return True, "跳过嵌套 API 24", ""
    sdk = shell("getprop ro.build.version.sdk").strip()
    if sdk != "31":
        return True, "当前 API %s，不嵌套 API 24" % (sdk or "未知"), ""
    sdk_root = (os.environ.get("ANDROID_HOME")
                or os.environ.get("ANDROID_SDK_ROOT")
                or "/usr/local/lib/android/sdk")
    image = "system-images;android-24;google_apis;x86_64"
    sdkmanager = os.path.join(sdk_root, "cmdline-tools", "latest", "bin", "sdkmanager")
    avdmanager = os.path.join(sdk_root, "cmdline-tools", "latest", "bin", "avdmanager")
    emulator = os.path.join(sdk_root, "emulator", "emulator")
    if not os.path.exists(sdkmanager):
        sdkmanager, avdmanager = "sdkmanager", "avdmanager"
    serial = "emulator-5556"
    avd_name = "matrix_api24"
    log_path = os.path.join(OUT, "api24-emulator.log")
    proc = None
    try:
        with open(log_path, "wb") as log:
            subprocess.run([sdkmanager, "--install", image], input=b"y\n",
                           stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=300)
            subprocess.run([avdmanager, "create", "avd", "--force", "--name", avd_name,
                            "--package", image, "--device", "pixel_5"],
                           input=b"no\n", stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, timeout=120)
            proc = subprocess.Popen([
                emulator, "-avd", avd_name, "-port", "5556",
                "-no-window", "-gpu", "swiftshader_indirect", "-no-snapshot",
                "-noaudio", "-no-boot-anim", "-camera-back", "none"],
                stdout=log, stderr=subprocess.STDOUT)
        booted = False
        deadline = time.time() + 240
        while time.time() < deadline:
            out = subprocess.run(["adb", "-s", serial, "shell", "getprop",
                                  "sys.boot_completed"], stdout=subprocess.PIPE,
                                 stderr=subprocess.STDOUT, timeout=15)
            if out.stdout.decode("utf-8", "replace").strip() == "1":
                booted = True
                break
            if proc.poll() is not None:
                break
            time.sleep(3)
        if not booted:
            return False, "API 24 模拟器未启动，见 smoke/api24-emulator.log", ""
        subprocess.run(["adb", "-s", serial, "shell", "settings", "put",
                        "system", "screen_off_timeout", "1800000"],
                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=30)
        apk = os.path.abspath(os.path.join("app", "build", "outputs", "apk",
                                           "debug", "app-debug.apk"))
        ins = subprocess.run(["adb", "-s", serial, "install", "-r", apk],
                             stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=120)
        if ins.returncode != 0:
            return False, "API 24 安装 APK 失败：%s" % ins.stdout.decode("utf-8", "replace")[-300:], ""
        env = dict(os.environ)
        env["ANDROID_SERIAL"] = serial
        env["SMOKE_OUT"] = os.path.join(OUT, "api24")
        env["SMOKE_SKIP_API24"] = "1"
        p = subprocess.run([sys.executable, os.path.abspath(__file__)], env=env,
                           stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=1500)
        tail = p.stdout.decode("utf-8", "replace")[-1200:]
        with open(os.path.join(OUT, "api24-console.log"), "w") as f:
            f.write(p.stdout.decode("utf-8", "replace"))
        ok = p.returncode == 0
        return ok, ("API 24 走查通过" if ok else "API 24 走查有失败项") + "（smoke/api24/report.md）\n" + tail, ""
    except Exception as e:
        return False, "API 24 嵌套走查异常：%r" % (e,), ""
    finally:
        try:
            subprocess.run(["adb", "-s", serial, "emu", "kill"], stdout=subprocess.PIPE,
                           stderr=subprocess.STDOUT, timeout=20)
        except Exception:
            pass
        if proc is not None and proc.poll() is None:
            try:
                proc.terminate()
            except Exception:
                pass


FIXTURES = [
    ("fixture-balance", "balance", []),
    ("fixture-trend", "trend", []),
    ("fixture-trend-zero", "trend", ["--es", "trend_variant", "zero"]),
    ("fixture-mine", "mine", []),
    ("fixture-settings-legacy", "settings", []),
    ("fixture-settings-pink", "settings", ["--ei", "theme_id", "6"]),
    ("fixture-about", "about", []),
    ("fixture-security", "security", []),
    ("fixture-dev", "dev", ["--es", "dev_key", "rxh-dev-2026"]),
    ("fixture-theme-pink", "theme", ["--ei", "theme_id", "6"]),
    ("fixture-settings-detail", "settings_detail", ["--ei", "theme_id", "6", "--es", "open_group", "appearance"]),
    ("fixture-onboarding", "onboarding", ["--ei", "theme_id", "6"]),
]


def step_fixtures():
    failed = []
    for name, screen, extra in FIXTURES:
        shell("am force-stop " + PKG)
        time.sleep(0.8)
        args = ["--es", "screen", screen] + extra
        shell("am start -W -n %s/.ScreenshotActivity %s" % (PKG, " ".join(args)), timeout=60)
        time.sleep(2.0)
        shot(name)
        front = current_package()
        # 夹具可能再跳一层（theme → ThemeCenterActivity、settings_detail → MainActivity 等），只看是不是本包
        if PKG not in front:
            failed.append(name + "（前台：%s）" % (front[:60] or "无"))
    shell("am force-stop " + PKG)
    return not failed, "%d 个夹具；异常：%s" % (len(FIXTURES), "、".join(failed) if failed else "无"), ""


def scan_logs():
    crash = adb("logcat", "-d", "-b", "crash", "-v", "brief", timeout=40)
    full = adb("logcat", "-d", "-v", "brief", timeout=60)
    hits = []
    if crash.strip():
        # 只统计本应用的崩溃；系统 Launcher/SystemUI 的崩溃不能算到应用头上。
        for section in crash.split("--------- beginning of crash"):
            if PKG in section:
                hits.append("crash buffer（本应用）：\n" + section.strip()[:3000])
    for line in full.splitlines():
        if "ANR in " + PKG in line or ("Process: " + PKG) in line:
            hits.append(line.strip())
    seen, uniq = set(), []
    for h in hits:
        if h not in seen:
            seen.add(h)
            uniq.append(h)
    with open(os.path.join(OUT, "logcat-scan.txt"), "w") as f:
        f.write("\n".join(uniq) if uniq else "未发现 FATAL EXCEPTION / ANR / crash buffer 记录\n")
    return uniq


def main():
    step("冷启动", step_cold_start)
    step("协议弹窗", step_agreement)
    step("引导页走完", step_onboarding)
    step("更新公告弹窗", step_update_notice)
    step("登录页校验", step_login_validation)
    step("打开新版设置（深链）", step_open_settings)
    step("设置搜索", step_search)
    step("八个分类详情", step_groups)
    step("主题中心", step_theme_center)
    step("定时自动深色弹窗", step_auto_dark_dialog)
    step("悬浮球样式", step_float_style)
    step("调试页结果卡片", step_debug_result)
    step("monkey %d 次" % MONKEY_EVENTS, step_monkey)
    step("截图夹具", step_fixtures)
    step("多屏/旋转/字体/主题矩阵", step_device_matrix)
    step("额外 API 24（Android 7.0）走查", step_extra_api24)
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