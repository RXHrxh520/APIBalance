# 脚本目录

存放构建、发版与维护用的小工具，全部本地执行，不依赖外部服务。

## 构建与检查

| 脚本 | 用途 | 用法 |
|---|---|---|
| `check-env.sh` | 检查 JDK 27+、SDK 37、build-tools 37.0.0、aapt2；`--release` 时再查签名 | `./scripts/check-env.sh --release` |
| `check-env.ps1` | 同上，Windows PowerShell 版 | `powershell -ExecutionPolicy Bypass -File scripts/check-env.ps1 --release` |
| `build-debug.sh` / `.bat` / `.ps1` | 调试构建，不需要 release keystore；ARM64 自动加 aapt2 参数 | `./scripts/build-debug.sh` |
| `build-release.sh` / `.bat` / `.ps1`（仓库根目录） | 发布构建，先做环境与签名检查，ARM64 自动加 aapt2 参数 | `./build-release.sh` |
| `package-release.sh` | 构建 release、复制为 `dist/APIBalance-<version>.apk` 并生成 `.sha256` | `./scripts/package-release.sh` |
| `verify-apk.sh` | 校验 APK 签名证书、zipalign、版本信息与 SHA-256 | `./scripts/verify-apk.sh [apk路径]` |
| `generate-keystore.sh` | 生成 release keystore 并打印证书 SHA-256 | `./scripts/generate-keystore.sh key0 keystore.jks 口令` |
| `gen-dependency-locks.sh` | 生成 `gradle/verification-metadata.xml` 与依赖锁文件（只需跑一次） | `./scripts/gen-dependency-locks.sh` |

## 版本与发布

| 脚本 | 用途 | 用法 |
|---|---|---|
| `bump-version.sh` | 同步升位 versionCode 与 versionName，并同步 README、docs、Issue 模板与 CHANGELOG 链接，macOS/Linux 通用 | `./scripts/bump-version.sh patch`（或 `minor` / `major`） |
| `bump-version.ps1` / `.bat` | 同上，Windows 版 | `powershell -ExecutionPolicy Bypass -File scripts/bump-version.ps1 -Type patch` |
| `release-checksum.sh` | 为已发布 Release 生成并上传 `SHA256SUMS.txt`（APK + 源码包） | `GH_TOKEN=... ./scripts/release-checksum.sh [tag]` |
| `sync-release-discussion.mjs` | 检查并补发 Release 讨论区公告（由 GitHub Actions 调用，也可本地带 `GITHUB_TOKEN` 运行） | `TAG=v1.5.8 node scripts/sync-release-discussion.mjs` |

## 质量检查

| 脚本 | 用途 | 用法 |
|---|---|---|
| `check-i18n.py` | 检查五套语言包 key 是否与 base 完全一致 | `python3 scripts/check-i18n.py` |
| `check-license-headers.py` | 检查 Java 头为 BSD-3-Clause、资源中无 AGPL、APK 内置许可文本存在 | `python3 scripts/check-license-headers.py` |
| `check-version.py` | 检查 build.gradle、发布清单、脚本示例的版本号是否一致 | `python3 scripts/check-version.py` |
| `check-docs.py` | 检查文档站 front matter、permalink 唯一性、站内链接与弃用域名 | `python3 scripts/check-docs.py` |
| `check-lint-budget.py` | Lint 告警预算门禁：现有告警不阻塞，新增告警会拦住 | `python3 scripts/check-lint-budget.py app/build/reports/lint-results-debug.xml` |
| `check-update-dialog.py` | 校验 Android 12 更新弹窗的真实窗口尺寸与关键文案 | `python3 scripts/check-update-dialog.py window.xml --screen-size 1080x2340 --density-dpi 440` |
| `ui_smoke.py` | 模拟器全量走查（adb + uiautomator），产出报告与截图，发现崩溃时失败 | `python3 scripts/ui_smoke.py` |
| `dump-ui.sh` | 导出当前界面 UI 层级，失败时自动重试 | `./scripts/dump-ui.sh /sdcard/window.xml window.xml` |

示例：

```bash
./scripts/bump-version.sh patch     # 1.5.9 -> 1.5.10，versionCode +1
./scripts/bump-version.sh minor     # 1.5.9 -> 1.6.0
./scripts/bump-version.sh major     # 1.5.9 -> 2.0.0
```

> 执行前请确认当前分支与工作区干净，`bump-version` 会直接修改 `app/build.gradle`，并同步 `README.md`、`docs/release-checklist.md`、`docs/roadmap.md`、`docs/releases.md`、`scripts/README.md`、`.github/ISSUE_TEMPLATE/bug_report.yml` 与 `CHANGELOG.md` 的链接引用。
> 构建脚本不会自动提交或推送；发布由你手动决定。
