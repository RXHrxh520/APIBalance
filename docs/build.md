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
| `util/EnvChecker.java` 里的 `OFFICIAL_CERT_SHA256` | 安全中心判断「当前安装包是不是官方签名」，不匹配会提示被重新打包 |
| `net/UpdateChecker.java` 的 `verifySignature()` | 应用内更新下载完 APK 后校验签名，不匹配直接拒绝安装 |

**所以自编译包要改的只有一处**——`util/EnvChecker.java` 第 35 行那个常量：

```java
public static final String OFFICIAL_CERT_SHA256 =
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

`app/` 是唯一 Gradle 模块（`settings.gradle` 只有 `include ':app'`），分层靠包而不是靠子模块。`ui` 只放界面与交互，业务数据在 `data`，网络请求全部走 `net/NetworkClient`，`model` 是纯数据与配置表，`util` 是无状态工具，`service` 是系统组件，`debug` 只在 Debug 构建参与。

```
app/src/main/java/asia/rxh/apibalance/
├── App.java                          # 进程入口：迁移旧配置 + 前后台计数
│
├── ui/                               # 界面层（29）
│   ├── MainActivity.java             # 主入口：底部导航/网络/主题/隐私/定时刷新
│   ├── OnboardingActivity.java       # 首次引导（分步 + 专业模式答题）
│   ├── ProviderCenterActivity.java   # 查余额中心：服务商选择/密钥状态/自定义入口
│   ├── CustomProviderActivity.java   # 自定义服务商表单（单页，避免来回翻）
│   ├── AdvancedNetworkPanel.java     # 高级网络设置面板
│   ├── NetworkSettingsPanel.java     # DNS（系统/DoH）与 IPv4/IPv6 偏好
│   ├── LoginFragment.java            # 登录：服务商选择 + 人机验证
│   ├── BalanceFragment.java          # 余额页：查询/汇率/涨跌/峰谷/分享入口
│   ├── HistoryFragment.java          # 历史：趋势图/柱状图/筛选/统计/导出
│   ├── ShareFragment.java            # 余额分享：品牌格式卡片图生成
│   ├── SettingsFragment.java         # 设置：主题/隐私/网络/账户/工具/语言
│   ├── SettingsHomeFragment.java     # 设置首页（分类入口 + 搜索）
│   ├── AboutFragment.java            # 关于：联系方式/检查更新/协议查看
│   ├── MineFragment.java             # 我的：个人信息/贡献者/开发人员/彩蛋
│   ├── DevelopersFragment.java       # 开发人员页（GitHub 资料按天缓存）
│   ├── ContributorsFragment.java     # 贡献者页（接口响应按天缓存）
│   ├── DependenciesFragment.java     # 第三方依赖统计
│   ├── DonateFragment.java           # 捐赠支持
│   ├── ExperimentalFragment.java     # 实验性功能开关（开启前风险确认）
│   ├── DebugFragment.java            # 调试工具（分级崩溃测试/网络诊断）
│   ├── LockFragment.java             # 密码锁 / 指纹锁
│   ├── ThemeCenterActivity.java      # 主题中心：风格/强调色/个性化
│   ├── SecurityCenterActivity.java   # 安全中心（20 项体检）
│   ├── BackupActivity.java           # 备份与恢复（BIN/ZIP + 密码加密）
│   ├── FloatBgPickerActivity.java    # 悬浮球背景选择
│   ├── UninstallActivity.java        # 卸载引导（跳转应用详情）
│   ├── CrashActivity.java            # 崩溃提示页（脱敏堆栈）
│   ├── DevPanelActivity.java         # 隐藏 Dev 面板（启动带 dev_key 才可见）
│   └── UiDialog.java                 # 自定义弹窗（圆角卡片，替代 AlertDialog）
│
├── ui/view/                          # 自绘 View（4，纯 Canvas 无第三方库）
│   ├── ShimmerView.java              # 骨架屏斜向扫光
│   ├── QrShimmerView.java            # 捐赠页占位二维码波光
│   ├── TrendChartView.java           # 余额趋势折线图
│   └── TrendBarChartView.java        # 月度余额柱状图
│
├── data/                             # 本地存储（10）
│   ├── AppPrefs.java                 # 通用设置：超时/重试/主题/隐私/多币种/汇率
│   ├── BalanceHistoryStore.java      # 余额历史快照 + 去重
│   ├── TokenUsageStore.java          # Token 用量按天记账
│   ├── ThemePrefs.java               # 主题中心设置
│   ├── PrivacyPrefs.java             # 锁屏密码、恢复代码、隐私开关（加盐慢哈希）
│   ├── PrefsMigrator.java            # ds_ 前缀旧配置迁移
│   ├── ImageStore.java               # 用户图片复制进私有目录
│   ├── GhCache.java                  # GitHub 公开接口按天缓存
│   ├── EmergencyBackup.java          # 崩溃页紧急备份（一次性口令）
│   └── Exporter.java                 # 统一「保存到下载目录」（MediaStore）
│
├── net/                              # 网络与外部接口（6）
│   ├── NetworkClient.java            # 统一网络层（代理/超时/重试/TLS/UA）
│   ├── NetworkDns.java               # DNS（系统/DoH）与 IPv4/IPv6 策略
│   ├── FxRateFetcher.java            # 自定义汇率（URL + JSON）
│   ├── OneApiBilling.java            # One-API / 中转的两段式余额查询
│   ├── GlmAuth.java                  # 智谱鉴权（新旧两套密钥）
│   └── UpdateChecker.java            # 检查更新（GitHub 优先，Gitee 兜底）
│
├── model/                            # 数据模型与配置表（7）
│   ├── ProviderConfig.java           # 服务商表 + 各接口解析 + BalanceResult
│   ├── RemoteConfig.java             # 仓库根 app.json 远程公告
│   ├── AccountManager.java           # 多账户：每服务商多命名 Key
│   ├── SettingsCatalog.java          # 设置项清单与分组（纯数据）
│   ├── ThemeCatalog.java             # 内置主题唯一定义处
│   ├── ThemeSpec.java                # 一套主题的完整语义色板
│   └── ThemeColorMap.java            # 颜色 → 语义角色映射
│
├── util/                             # 通用工具（20）
│   ├── CryptoManager.java            # API Key 加密（Keystore + AES/GCM）
│   ├── EnvChecker.java               # 环境与完整性检测、证书指纹
│   ├── ErrorText.java                # 异常转人话
│   ├── MoneyFmt.java                 # 金额显示（避免 -0.00）
│   ├── TokenEstimator.java           # Token 估算
│   ├── PeakOffpeak.java              # 峰谷价卡片（仅 DeepSeek）
│   ├── Navigator.java                # 统一返回逻辑
│   ├── NavAnim.java                  # 统一页面转场
│   ├── Notifier.java                 # 通知（余额提醒/刷新结果）
│   ├── AppExecutors.java             # 全局后台线程池
│   ├── WindowInsetsUtil.java         # 弹窗根视图补系统栏内边距
│   ├── SystemAuth.java               # 系统锁屏认证（不接触密码）
│   ├── LockToken.java                # 指纹解锁的密码学绑定
│   ├── ThemeUtils.java               # 语义色刷到视图树
│   ├── ThemeManager.java             # 主题解析唯一入口
│   ├── AndroidThemeManager.java      # 四套真实系统色板
│   ├── AppIconManager.java           # 应用图标/头像/桌面图标
│   ├── ProviderVisuals.java          # 服务商图标与品牌色唯一映射
│   ├── SettingsMotion.java           # 页面动效开关
│   └── DevGate.java                  # Dev 模式开关（默认关闭）
│
├── service/                          # 后台服务与接收器（5）
│   ├── FloatingWindowService.java    # 桌面悬浮球
│   ├── BootReceiver.java             # 开机恢复定时刷新
│   ├── AutoRefreshReceiver.java      # 定时刷新 + 阈值通知
│   ├── BalanceWidgetProvider.java    # 桌面小组件
│   └── UpdateFileProvider.java       # 更新包 FileProvider（只读）
│
└── debug/                            # 调试与版本说明（6）
    ├── CrashHandler.java             # 崩溃捕获
    ├── DebugFixtures.java            # Debug 专用接口夹具（Release 不生效）
    ├── DebugScreenshot.java          # View 树导出 PNG（无窗口核对 UI）
    ├── ProQuiz.java                  # 专业模式安全小测验
    ├── EggChat.java                  # 彩蛋对话
    └── UpdateNotice.java             # 更新说明（每版本展示一次）
```

## 本地配置文件

应用启动时会读取自身外部私有目录下的可选配置文件，仅用于本机行为配置；不会遍历其他应用目录，也不会把文件内容上传。没有该文件时按默认配置运行，不影响正常查询。

> 配置文件是本地配置手段，不是安全边界。公开文档与应用内说明只描述“读取本地配置文件”，不展开内部实现。

---

返回：[GitHub 仓库](https://github.com/RXHrxh520/APIBalance) · [完整功能清单](features.html)
