# 版本对账

四个地方会各写一份版本号，任何一处漏改就会对不上：

1. `app/build.gradle` 里的 `versionCode` / `versionName`（源码）
2. 打出来的 APK 内部（同一个 `versionCode` / `versionName`，装到手机上系统认这个）
3. git tag
4. 发布页的 release 与资产文件名

下面这张表是逐个拆包读出来的，不是照抄文件名。

## 逐个版本

| tag | 发布日 | 源码 versionName | 源码 versionCode | APK 内部 versionName | APK 内部 versionCode | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| v1.0 | 2026-07-26 | `1.0 (BETA)` | 1 | `1.0 (BETA)` | 1 | 版本名带后缀，与 tag 名不一致 |
| v1.2 | 2026-08-27 | `1.2` | 3 | `1.2` | 3 | 正常 |
| v1.2.1 | 2026-12-13 补建 | 无源码 | — | `1.2` | **3** | 包里其实是 1.2；versionCode 与 v1.2 重复 |
| v1.3 | 2026-12-13 补建 | 无源码 | — | `1.3` | 4 | 无源码，无法从 tag 复现 |
| v1.3.1 | 2026-08-28 | `1.3.1` | 5 | `1.3.1` | 5 | 正常 |
| v1.4 | 2026-09-27 | `1.4` | 6 | `1.4` | 6 | 正常 |
| v1.5 | 2026-10-16 | `1.5` | 7 | `1.5` | 7 | 正常 |
| v1.5.1 | 2026-10-24 | `1.5.1` | 8 | `1.5.1` | 8 | 正常 |
| v1.5.2 | 2026-10-25 | `1.5.2` | 9 | `1.5.2` | 9 | 正常 |
| v1.5.3 | 2026-11-13 | `1.5.3` | 10 | `1.5.3` | 10 | 正常 |
| v1.5.4 | 2026-11-14 | `1.5.4` | 11 | `1.5.4` | 11 | 正常 |
| v1.5.5 | 2026-11-25 | `1.5.5` | 12 | `1.5.5` | 12 | 正常 |
| v1.5.6 | 2026-12-01 | `1.5.6` | 13 | `1.5.6` | 13 | 正常 |
| v1.5.7 | 2026-12-11 | `1.5.7` | 14 | `1.5.7` | 14 | 正常（当前发布版） |

## 对不上的地方

- **versionCode 从 1 直接跳到 3**：中间那个 2 没有任何 tag、release 或日志条目，值已经用掉了，不会再用。
- **v1.2 与 v1.2.1 的 versionCode 都是 3**：两个 release 附件大小不同、MD5 不同，但装到机器上都是「1.2 / 3」。系统会把它们当成同一个版本，覆盖安装不会触发升级逻辑，用户也看不出区别。
- **v1.2.1 与 v1.3 没有源码**：这两个 tag 指向的是只放了文档的存档提交（tag 注释写明「历史安装包存档点，该版本源码未单独入库」），所以从 tag 里读不到 `build.gradle`，只能读 APK。
- **tag 形态不统一**：v1.0～v1.4 是带注释标签，v1.5～v1.5.5 是不带注释的轻量标签，v1.5.6 起又变回带注释标签。
- **CHANGELOG 断档**：只写了 1.0.0 与 1.5.7，1.2～1.5.6 没有条目。

## 以后再发版

改一处就要跟着改其余三处，顺序固定：

1. 先改 `app/build.gradle` 的 `versionCode`（必须比上一个大，不能重号）与 `versionName`
2. 打 tag，名字与 `versionName` 完全一致，不加后缀、不带括号
3. 用同一份源码出 APK，发布前拆包确认内部 `versionCode` 与 `versionName`
4. release 附件统一命名 `APIBalance_v<versionName>.apk`，源码包 `APIBalance_v<versionName>_source.zip`

校验命令（本机没有 Android SDK 时也能用）：

```bash
python3 -c "from pyaxmlparser import APK; a=APK('xxx.apk'); print(a.get_androidversion_name(), a.get_androidversion_code())"
unzip -p xxx_source.zip '*/app/build.gradle' | grep -E 'versionCode|versionName'
```