---
layout: default
title: 多语言文案排查记录 · APIBalance
description: APIBalance 五语言文案排查快照与持续校验说明。
permalink: /i18n-audit.html
---

# 五语言文案排查记录

> 本页是 2026-12 中旬的排查快照；清理未引用旧文案并补齐调试页状态文案后当前基准为 1332 条，新增条目的五语言键位齐平由 `scripts/check-i18n.py` 在 CI 持续校验。

排查时基准：`values/strings.xml` 1430 条；语言：简中（默认）、English（en）、繁體中文（zh-rTW）、Esperanto（eo）、MEOW（values-b+zh+MEOW，彩蛋语）。

## 排查结论

| 语言 | 状态 | 已处理 |
|---|---|---|
| 简中 | 基准语言 | 抽出布局里 37 个中文 contentDescription/text、10 条分享模板、安全中心「实测/说明」前缀 |
| English | 完整翻译，24 条与简中相同均为品牌名/占位符 | 共享受众模板补齐；无障碍描述补齐 |
| 繁體中文 | 约 340 条仍是简体或简繁混排（「證书」「說明」并存） | 用 OpenCC s2twp 全量统一为臺灣正體用词 |
| Esperanto | 72 条（安全环境检测 env_sc_* 等）直接沿用了英文 | 全部改写为世界语 |
| MEOW | 彩蛋语，仅部分翻译（389 条与简中相同、810 条仍是简体） | 有意保持现状，不当作正式语言维护 |

## 仍属有意保留的硬编码中文

- `DevPanelActivity`（隐藏开发者面板）。
- `ProQuiz` 已改为直接读取 `quiz_q1..5` / `quiz_N_a|b|c` 资源，五语言生效，不再维护代码内题库。
- `ProviderCatalog` 服务商中文品牌名（品牌专名）。
- 内部日志、诊断字段与异常文本（不面向界面）；调试页操作状态已五语言化，`key: value` 形式的设备/配置诊断字段仍保留英文键名。
