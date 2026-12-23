---
layout: default
title: 版本对账 · APIBalance
description: 各版本 tag、源码版本号、APK 内部版本号与发布附件核对记录。
permalink: /releases.html
---

# 版本对账

四个地方各写一份版本号，任何一处漏改就会对不上：

1. `app/build.gradle` 里的 `versionCode` / `versionName`（源码）
2. 打出来的 APK 内部（同一个 `versionCode` / `versionName`，装到手机上系统认这个）
3. git tag
4. 发布页的 release 与资产文件名

下表每个格子都是拆包、解压、读 `build.gradle` 得出来的，不是照抄文件名。

> 当前源码版本：v1.5.9（versionCode 16，2026-12-25 发布）；下表只对账已公开的 Release，最新公开版为 v1.5.9。

## 逐个版本

| tag | 发布日 | 源码 versionName | 源码 versionCode | APK 内部 versionName | APK 内部 versionCode | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| v1.0 | 2026-07-26 | `1.0 (BETA)` | 1 | `1.0 (BETA)` | 1 | 版本名带后缀；工程当时叫 DeepseekBalance |
| v1.2 | 2026-08-27 | `1.2` | 3 | `1.2` | 3 | 正常 |
| v1.2.1 | 2026-12-13 补建 | 无源码 | — | `1.2` | **3** | 包里有代码改动，但版本号没动，与 v1.2 重号 |
| v1.3 | 2026-12-13 补建 | 无源码 | — | `1.3` | 4 | 包能装能跑，源码没留下 |
| v1.3.1 | 2026-08-28 | `1.3.1` | 5 | `1.3.1` | 5 | 正常 |
| v1.4 | 2026-09-27 | `1.4` | 6 | `1.4` | 6 | 正常 |
| v1.5 | 2026-10-16 | `1.5` | 7 | `1.5` | 7 | 正常 |
| v1.5.1 | 2026-10-24 | `1.5.1` | 8 | `1.5.1` | 8 | 正常 |
| v1.5.2 | 2026-10-25 | `1.5.2` | 9 | `1.5.2` | 9 | 正常 |
| v1.5.3 | 2026-11-13 | `1.5.3` | 10 | `1.5.3` | 10 | 正常 |
| v1.5.4 | 2026-11-14 | `1.5.4` | 11 | `1.5.4` | 11 | 正常 |
| v1.5.5 | 2026-11-25 | `1.5.5` | 12 | `1.5.5` | 12 | 正常 |
| v1.5.6 | 2026-12-01 | `1.5.6` | 13 | `1.5.6` | 13 | 正常 |
| v1.5.7 | 2026-12-11 | `1.5.7` | 14 | `1.5.7` | 14 | 正常 |
| v1.5.8 | 2026-12-17 | `1.5.8` | 15 | `1.5.8` | 15 | 正常 |
| v1.5.9 | 2026-12-25 | `1.5.9` | 16 | `1.5.9` | 16 | 正常（最新公开版） |

## 对不上的地方

- **versionCode 从 1 直接跳到 3**：中间那个 2 没有对应任何 tag、release 或日志条目，值已经被用掉，不会再补。
- **v1.2 与 v1.2.1 的 versionCode 都是 3**：两个包 MD5 不同、大小不同，装到机器上都是「1.2 / 3」。系统会把它们当成同一个版本，覆盖安装不会走升级逻辑。逐条目比对过：52 个条目里有 49 个完全一致，只有 `AndroidManifest.xml`、`classes.dex`、`res/JO.xml` 三个不同——也就是说确实改了代码，但忘了升 `versionCode`。
- **v1.2.1 与 v1.3 没有源码**：这两个 tag 指向只放文档的存档提交，历史归档里也只剩 APK。要复现这两个版本，只能反编译。
- **CHANGELOG 断档**：只写了 1.0.0、1.5.7、1.5.8 与 1.5.9，1.2～1.5.6 没有条目。
- **tag 形态曾有三种**：带注释标签、轻量标签、以及 GitHub 默认邮箱签名混着用。已于 2026-12-15 统一为带注释标签、签名一律 `软小寒 <406992556@qq.com>`，原标签日期与说明保留。

标签被强制覆盖后，本地旧标签不会自己更新，看到的还是旧的签名和旧的类型。清掉重新拉：

```bash
git tag -l | xargs git tag -d
git fetch --tags --force
```

本地还留着 `1.4`、`DeepseekBalance` 这类早期手打的多余标签，指向的就是 `v1.4` 那个提交，一并删掉：`git tag -d 1.4 DeepseekBalance`。

## 历史归档核对（2026-12-15）

本地归档 `历史版本归档.tar.zst`（33 MB，解压 35 MB）内含 14 个版本目录，逐个读完的结果：

| 版本 | 源码包 | 源码读出的版本 | `versionCode` |
| --- | --- | --- | --- |
| v1.0 | `APIBalance_v1.0_source.zip` | `1.0 (BETA)` | 1 |
| v1.2 | `APIBalance_v1.2_source.zip` | `1.2` | 3 |
| v1.2.1 | 无 | — | — |
| v1.3 | 无 | — | — |
| v1.3.1 | `APIBalance_v1.3.1_source.zip` | `1.3.1` | 5 |
| v1.4 | `APIBalance_v1.4_source.zip` | `1.4` | 6 |
| v1.5 | `APIBalance_v1.5_source.zip` | `1.5` | 7 |
| v1.5.1 | `APIBalance_v1.5.1_source.zip` | `1.5.1` | 8 |
| v1.5.2 | `APIBalance_v1.5.2_source.zip` | `1.5.2` | 9 |
| v1.5.3 | `APIBalance_v1.5.3_source.zip` | `1.5.3` | 10 |
| v1.5.4 | `APIBalance_v1.5.4_source.zip` | `1.5.4` | 11 |
| v1.5.5 | `APIBalance_v1.5.5_source.zip` | `1.5.5` | 12 |
| v1.5.6 | 无（归档里有包，发布页没挂） | `1.5.6` | 13 |
| v1.5.7 | `APIBalance_v1.5.7_source.zip` | `1.5.7` | 14 |

归档里还预留了 `v1.5.8`、`v1.5.9`、`v1.6` 三个空目录，没有内容。

> v1.5.8 于 2026-12-17 发布，在上述 2026-12-15 历史归档核对之后，因此不在那 14 个版本快照内。发布页现有 `APIBalance_v1.5.8.apk`、`APIBalance_v1.5.8_source.zip` 与 `SHA256SUMS.txt`。
>
> v1.5.9 于 2026-12-25 发布，发布页现有 `APIBalance_v1.5.9.apk`、`APIBalance_v1.5.9_source.zip` 与 `SHA256SUMS.txt`；最低系统调整为 Android 6.0（API 23），APK 内部 versionCode 16 / versionName 1.5.9。

12 个源码包读出的版本与同目录 APK 内部版本、与对应 tag 一一对得上，没有第二个对不上的地方——除了上表标「无」的两个版本，那两份源码确实不存在了。

另外两条：

- 14 个 APK 与发布页上挂的附件逐个比了 SHA256，**全部一致**。说明发布页挂的就是当年归档的这批包，中途没有被重打或替换过。
- 归档里各版本的顶层目录不统一，有的多套一层 `APIBalance/`，有的直接是 `app/`。这是早期打包随手压的后果，解压脚本要兼容两种层级。

## 发布页源码包已统一重建（2026-12-15）

原来挂出去的源码包，形态一共三种：外套一层 `APIBalance/`、外套一层 `APIBalance-main/`（从 zip 站点下载后原样转手）、以及根本不套目录直接把 `app/` 铺在根上。不套目录的那几个，用 `*/app/build.gradle` 去找版本会直接扑空，看着像「包里有两套源码」，其实是根目录那个空的 `build.gradle` 抢在前面被读到。

处理办法是全部按标签重出，不再沿用当年手压的文件：

- 用 `git archive --prefix=APIBalance-<版本>/` 从对应 tag 直接导出，内容与标签树逐文件一致
- 顺手剔掉 `local.properties`（里面写着本机 SDK 路径和 keystore 位置，不该外发）
- 11 个版本全部改成同一形态：唯一顶层目录 `APIBalance-<版本>/`，`app/build.gradle` 里只有一处 `versionCode` / `versionName`
- 命名统一成 `APIBalance_v<版本>_source.zip`，v1.0 原来的 `DS_Balance_Query.zip`、v1.2 原来的 `APIBalance_repo_source.zip` 一并改名
- 各版本 `SHA256SUMS.txt` 重算，只覆盖真正挂出去的附件，不再把 GitHub 自动生成的 `APIBalance-x.y.zip` / `.tar.gz` 算进来（那两个每次重新生成都会变，写进清单只会一直对不上）

APK 一个没动，所以此前「14 个 APK 与归档逐个一致」的结论仍然成立；变的是源码包，对外哈希已随之更新。重建后逐个验过：11 个包装出来的 `versionName` / `versionCode` 与标签、与 APK 内部完全一致。

同批补的几处：

- `v1.2.1`、`v1.3`、`v1.5.6` 三版的校验表原来还在算自动生成的源码包，一并改成只列真正挂出去的附件
- `v1.5.6` 的 `APIBalance_v1.5.6.apk.sha256` 带着 `dist/` 前缀，`sha256sum -c` 会直接报找不到文件，已改成纯文件名
- GitHub 现有 15 个发布（含 v1.5.8）均保留对应附件，已发布版本都能 `sha256sum -c SHA256SUMS.txt` 一把过

## 以后再发版

改一处就要跟着改其余三处，顺序固定：

1. 先改 `app/build.gradle` 的 `versionCode`（必须比上一个大，不能重号）与 `versionName`
2. 打 tag，名字与 `versionName` 完全一致，不加后缀、不带括号，用带注释标签
3. 用同一份源码出 APK，发布前拆包确认内部 `versionCode` 与 `versionName`
4. release 附件统一命名 `APIBalance_v<versionName>.apk`，源码包 `APIBalance_v<versionName>_source.zip`
5. 发布后讨论区公告由 `.github/workflows/release-discussion.yml` 在满 12 小时后自动检查并补发；GitHub 目前没有讨论置顶的公开写接口，需要手动取消旧置顶并置顶新公告

校验命令（本机没有 Android SDK 也能用）：

```bash
python3 -c "from pyaxmlparser import APK; a=APK('xxx.apk'); print(a.get_androidversion_name(), a.get_androidversion_code())"
unzip -p xxx_source.zip '*/app/build.gradle' | grep -E 'versionCode|versionName'
```