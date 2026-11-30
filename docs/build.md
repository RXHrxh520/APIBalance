---
layout: default
title: 构建与源码结构 · APIBalance
description: APIBalance 自行编译环境、签名配置与源码目录结构说明。
permalink: /build.html
---

# 构建、签名与源码结构

> 面向想自己编译的开发者。由原说明书原样迁移。

## 构建

### 环境要求
- Android SDK 37（platform android-37，build-tools 37.0.0）
- JDK 27（运行 Gradle 的 JVM；Android 字节码语言级别由 AGP/D8 支持范围决定，不是 JDK 版本）
- Gradle 9.8.2（AGP 9.4.0）

### 构建命令
```bash
./gradlew assembleRelease
```
产出：`app/build/outputs/apk/release/app-release.apk`

仓库自带 Gradle Wrapper 与三套 release 入口脚本，效果等同于上面的命令：

| 环境 | 命令 |
|---|---|
| Linux / macOS | `./build-release.sh` |
| Windows cmd | `build-release.bat` |
| Windows PowerShell | `powershell -ExecutionPolicy Bypass -File build-release.ps1` |

脚本会先检查 JDK 主版本 ≥ 27、SDK 路径、`platforms/android-37`、`build-tools/37.0.0`、
`keystore.properties` 与密钥库文件，再调用 `gradlew`。在 ARM64 / aarch64 机器上，
脚本会自动追加 `-Pandroid.aapt2FromMavenOverride=<SDK>/build-tools/37.0.0/aapt2`，
不需要手工传参。首次构建前确认 `JAVA_HOME` 指向 JDK 27、`ANDROID_HOME`
指向已安装 `android-37` 与 `build-tools 37.0.0` 的 SDK；也可以先运行
`scripts/check-env.sh --release` 或 `scripts/check-env.ps1 --release` 做环境体检。

> 说明：工程已显式开启 `buildConfig`，并默认 `android.builder.sdkDownload=false`，
> 不会在构建时偷偷下载缺失的 SDK 组件。

### 签名
签名信息不保存在仓库中。构建时按 keystore.properties、环境变量、`-P` 参数的顺序读取
RXH_STORE_FILE / RXH_STORE_PASS / RXH_KEY_ALIAS / RXH_KEY_PASS。只有这四项齐全且密钥库文件
真实存在时，release 签名配置才会注册；缺签名时 `assembleDebug`、`tasks`、`clean` 仍可正常执行，
而一旦任务图里出现 `assembleRelease` / `bundleRelease` / `packageRelease` / `installRelease`，
Gradle 会明确报错终止，不会产出未签名或错误签名的包。开源分发时请使用你自己的密钥库。

## 用你自己的证书签名，怎么让应用认这个包

自编译出来的 APK 用的是**你自己的证书**，而应用内有两处地方按「官方证书指纹」做判断：

| 位置 | 作用 |
|---|---|
| `EnvChecker.java` 里的 `OFFICIAL_CERT_SHA256` | 安全中心判断「当前安装包是不是官方签名」，不匹配会提示被重新打包 |
| `UpdateChecker.java` 的 `verifySignature()` | 应用内更新下载完 APK 后校验签名，不匹配直接拒绝安装 |

**所以自编译包要改的只有一处**——`EnvChecker.java` 第 41–43 行附近那个常量：

```java
static final String OFFICIAL_CERT_SHA256 =
        "AA:BB:CC:...";   // 换成你自己证书的 SHA-256
```

### 怎么拿到自己证书的 SHA-256

用 JDK 自带的 `keytool`（把路径换成你的 keystore）：

```bash
keytool -list -v -keystore my-release.jks -alias mykey -storepass 你的口令
```

输出里找 `Certificate fingerprints:` 下面的 `SHA256:` 那一行，格式是
`AA:BB:CC:...`（32 组、每组两位十六进制、大写、冒号分隔）。

也可以直接查已编译出来的包：

```bash
apksigner verify --print-certs app-release.apk
```

### 改完之后会发生什么

- 你自己的包：安全中心显示「官方签名」，应用内更新可以装**用同一证书签的**新版本；
- 官方包：用你的证书签的包会被应用内更新拒绝——**这是预期行为**，不是 bug；
- 想同时接受官方与自己的两个证书：把 `verifySignature()` 里的比较逻辑改成「命中任一指纹即通过」。
  当前代码已支持多签名（遍历 `sigs`），只需再补一个常量数组即可。

### 两个容易踩的坑

1. **debug 与 release 签名已分离**。debug 构建使用 AGP 自动生成的 debug keystore，不需要
   `keystore.properties`；release 构建才要求 release 证书。两套证书不同，不能互相覆盖安装。
2. **证书换了就不能覆盖安装**。Android 只允许同证书升级；从官方版换到自编译版必须先卸载，
   卸载会清掉应用私有目录里的密钥与历史，装之前先做一次备份。

## 目录结构

```
app/src/main/java/asia/rxh/apibalance/
├── 入口与导航
│   ├── MainActivity.java            # 主入口：底部导航/网络/主题/隐私/定时刷新
│   ├── Navigator.java               # 页面跳转与返回栈
│   ├── NavAnim.java                 # 页面切换动画参数
│   └── OnboardingActivity.java      # 首次引导（分步 + 专业模式答题）
│
├── 业务页面
│   ├── LoginFragment.java           # 登录：服务商选择 + 人机验证
│   ├── BalanceFragment.java         # 余额页：查询/汇率/涨跌/峰谷/分享入口
│   ├── HistoryFragment.java         # 历史：趋势图/柱状图/筛选/统计/导出
│   ├── ShareFragment.java           # 余额分享：品牌格式卡片图生成
│   ├── SettingsFragment.java        # 设置：主题/隐私/网络/账户/工具/语言
│   ├── SettingsHomeFragment.java    # 设置首页（分类入口）
│   ├── SettingsCatalog.java         # 设置项清单与分组
│   ├── AboutFragment.java           # 关于：联系方式/检查更新/协议查看
│   ├── MineFragment.java            # 我的：个人信息/贡献者/开发人员/彩蛋
│   ├── DevelopersFragment.java      # 开发人员页（GitHub 资料按天缓存）
│   ├── ContributorsFragment.java    # 贡献者页（接口响应按天缓存）
│   ├── DependenciesFragment.java    # 第三方依赖统计
│   ├── DonateFragment.java          # 捐赠支持
│   ├── ExperimentalFragment.java    # 实验性功能开关
│   ├── DebugFragment.java           # 调试工具
│   └── LockFragment.java            # 密码锁 / 指纹锁
│
├── 独立界面
│   ├── ThemeCenterActivity.java     # 主题中心：风格/强调色/个性化
│   ├── SecurityCenterActivity.java  # 安全中心（20 项体检）
│   ├── BackupActivity.java          # 备份与恢复（BIN/ZIP + 密码加密）
│   ├── FloatBgPickerActivity.java   # 悬浮球背景选择
│   ├── UninstallActivity.java       # 卸载引导（跳转应用详情）
│   ├── CrashActivity.java           # 崩溃提示页
│
├── 服务商与网络
│   ├── ProviderConfig.java          # 服务商表 + 各接口解析
│   ├── NetworkClient.java           # 统一网络层（代理/超时/重试/TLS）
│   ├── RemoteConfig.java            # 远程配置拉取
│   ├── FxRateFetcher.java           # 自定义汇率拉取（URL + JSON）
│   ├── GhCache.java                 # GitHub 接口按天缓存
│   ├── CryptoManager.java           # API Key 加密存储
│   ├── AccountManager.java          # 多账户管理
│   └── EnvChecker.java              # 环境与安全检查项
│
├── 数据与存储
│   ├── BalanceHistoryStore.java     # 历史记录存储 + 去重
│   ├── TokenUsageStore.java         # Token 用量记账
│   ├── AppPrefs.java                # 通用设置
│   ├── ThemePrefs.java              # 主题中心设置
│   ├── PrivacyPrefs.java            # 隐私设置
│   ├── EmergencyBackup.java         # 紧急备份
│   └── Exporter.java                # 导出到「下载」目录（MediaStore）
│
├── 界面与主题
│   ├── UiDialog.java                # 自定义弹窗（自适应宽度/取消/动画）
│   ├── ThemeUtils.java              # 主题应用（深色全覆盖 + 强调色）
│   ├── AndroidThemeManager.java     # 系统栏与主题同步
│   ├── AppIconManager.java          # 应用图标切换
│   ├── ShimmerView.java             # 骨架屏微光效果
│   ├── TrendChartView.java          # 趋势折线图（Canvas）
│   └── TrendBarChartView.java       # 月度柱状图（Canvas）
│
├── 系统能力
│   ├── FloatingWindowService.java   # 悬浮球
│   ├── BalanceWidgetProvider.java   # 桌面小组件
│   ├── AutoRefreshReceiver.java     # 定时刷新
│   ├── Notifier.java                # 通知
│   ├── UpdateChecker.java           # 检查更新 + 应用内安装
│   ├── UpdateNotice.java            # 更新提示弹窗
│   ├── UpdateFileProvider.java      # 安装包 FileProvider
│   ├── CrashHandler.java            # 崩溃捕获
│   └── AppExecutors.java            # 线程池
│
└── 工具与彩蛋
    ├── ErrorText.java               # 错误码转人话
    ├── TokenEstimator.java          # Token 估算
    ├── PeakOffpeak.java             # 峰谷价
    ├── ProQuiz.java                 # 专业模式答题
    └── EggChat.java                 # 彩蛋对话
```

## 开发者调试面板（Dev）

设置首页右上角有一个方形的 `Dev` 按钮，默认 `GONE`。它不是给普通用户看的，也不会在正常启动时出现：
`MainActivity.onCreate()` 会先读启动 Intent 的 `dev_key`，只有值等于 `rxh-dev-2026` 时，
才把当前进程的 `DevGate` 打开；`SettingsHomeFragment` 再根据 `DevGate.isEnabled()` 决定是否显示按钮。
`DevGate` 只保存在内存里，杀进程即失效，不会写入 SharedPreferences。

启动方式（debug 或 release 均可，release 需要自己控制谁能拿到参数）：

```bash
adb shell am start -n asia.rxh.apibalance/.MainActivity --es dev_key rxh-dev-2026
```

打开后：设置 → 右上角 `Dev` → 调试面板。面板里目前有 30 多项：

- 主题：当前主题/色板 dump、8 套主题对比度自检、强制切换 8 套主题、强调色循环、重置主题、打开主题中心；
- 显示：明暗模式循环、字体缩放循环、屏幕/密度、语言与字体、系统开发者选项；
- 运行环境：设备构建信息、内存、权限状态、SharedPreferences dump、缓存大小/清理、View 树 dump、Intent/任务栈；
- 网络：连通性探测、DNS 解析、检查更新；
- 回归：更新弹窗宽度测试、测试崩溃、查看/清除崩溃记录、解锁/锁定粉色与崩坏主题、重置彩蛋、打开安全中心/备份/引导页。

面板本身没有做防截屏或密码，因为它只在带参数启动的进程里可见；**不要把 `dev_key` 写进 README、
应用内说明书或公开聊天记录**。需要长期关闭时，杀进程重开即可；也可以在面板底部点「退出 Dev」。
`DevPanelActivity` 在 Manifest 里是 `exported=false`，外部应用不能直接拉起。

> 注意：`DevGate` 只做“隐藏入口”，不是安全边界。真正敏感的调试能力不要依赖它做权限控制。

---

返回：[GitHub 仓库](https://github.com/RXHrxh520/APIBalance) · [完整功能清单](features.html)
