---
layout: default
title: APIBalance 文档 · 安卓多服务商 AI API 余额查询
description: APIBalance 使用文档：支持 32 家 AI 服务商的余额、成本与套餐配额查询，密钥本地加密。
permalink: /
---

<div class="hero-carousel" data-carousel aria-label="APIBalance 介绍轮播">
  <div class="carousel-slide is-active is-brand">
    <img src="{{ site.baseurl }}/assets/brand/banner.jpg" alt="APIBalance 多服务商 AI API 余额监控" decoding="async">
  </div>
  <div class="carousel-slide">
    <img src="{{ site.baseurl }}/assets/brand/carousel-1.jpg?v=20261128" alt="多服务商 AI 余额仪表盘" loading="lazy" decoding="async">
    <div class="carousel-caption">
      <strong>一个面板，看清所有 AI 余额</strong>
      <span>DeepSeek · Kimi · 智谱 GLM · Claude · 火山方舟</span>
    </div>
  </div>
  <div class="carousel-slide">
    <img src="{{ site.baseurl }}/assets/brand/carousel-2.jpg?v=20261128" alt="本地加密与隐私保护" loading="lazy" decoding="async">
    <div class="carousel-caption">
      <strong>密钥只留在你的设备</strong>
      <span>本地加密，不经过作者服务器</span>
    </div>
  </div>
  <button class="carousel-arrow prev" type="button" aria-label="上一张">‹</button>
  <button class="carousel-arrow next" type="button" aria-label="下一张">›</button>
  <div class="carousel-dots" aria-label="轮播页码">
    <button class="carousel-dot is-active" type="button" aria-label="第 1 张" aria-current="true"></button>
    <button class="carousel-dot" type="button" aria-label="第 2 张"></button>
    <button class="carousel-dot" type="button" aria-label="第 3 张"></button>
  </div>
</div>

# APIBalance 文档

**一个安卓 App，查完 32 家 AI 的余额和套餐配额。** 密钥只存在你自己的手机里，查询时只发给对应服务商，不经过作者服务器。

<div class="hero-actions">
  <a class="btn" href="https://github.com/RXHrxh520/APIBalance/releases/latest">下载最新版 APK</a>
  <a class="btn ghost" href="https://github.com/RXHrxh520/APIBalance">GitHub 仓库</a>
  <a class="btn ghost" href="faq.html">安装与常见问题</a>
</div>

## 文档导航

| 文档 | 内容 |
|---|---|
| **[完整功能清单](features.html)** | 8 个设置分类、60+ 项功能的逐条说明 |
| **[安装与常见问题](faq.html)** | 装不上、报 401/429、后台不提醒、换手机迁移 |
| **[隐私与安全](security.html)** | 密钥怎么存、请求发到哪、备份怎么加密 |
| **[构建与源码结构](build.html)** | 自己编译、签名说明、目录结构 |
| **[发版同步清单](release-checklist.html)** | 每次发版要改哪些文件、哪些页面 |
| **[公告配置](announcement.html)** | 改 `app.json` 就能发公告，不用发版 |
| **[权限说明](permissions.html)** | 每项权限用来做什么，不授权会怎样 |
| **[错误码速查](errors.html)** | 401 / 403 / 429 / 超时的对应处理 |
| **[路线图](roadmap.html)** | 正在做、计划做、明确不做 |

## 它解决什么问题

你在 DeepSeek 充过钱、在 Kimi 充过钱、在 Claude 也充过钱。想看还剩多少，得一个个登录后台翻——32 家就得翻 32 个控制台。

APIBalance 把这 32 家放进一个界面：打开就看完所有余额、赠金、套餐剩余，还能看趋势、设提醒、放桌面小组件。它只读余额，不转发请求、不做代理、不碰对话内容。

## 支持的服务商

| 服务商 | 能查到什么 |
|---|---|
| DeepSeek | 总额 / 赠金 / 充值，欠费显示真实负值 |
| Kimi（Moonshot） | 账户余额 |
| 智谱 GLM | 账户余额（新旧格式 Key 都兼容） |
| OpenAI | 近 30 天组织成本（不是余额） |
| Anthropic（Claude） | 组织累计成本 |
| 火山方舟 | 账户余额（AK/SK 签名） |
| Kimi Code / GLM Coding / Codex | 5 小时 · 每周剩余配额 |
| 魔搭 ModelScope | 魔粒余额（可用 / 总额 / 冻结） |
| 硅基流动 SiliconFlow | 总额 / 赠金 / 充值余额 |
| OpenRouter | Credits 余额（总额 − 已用） |
| 阶跃星辰 StepFun | 现金 / 代金券余额 |
| PPIO 派欧云 | 可用余额 / 现金 / 信用额度（1/10000 元） |
| Novita AI | 可用余额 / 现金 / 信用额度（1/10000 USD） |
| 小米 MiMo | 可用余额 / 现金 / 赠金 / 授信（CNY） |
| 智云河南 | 账户余额 / 冻结余额（CNY） |
| 无量AI | 可用余额（CNY） |
| Z.ai | 账户余额（USD） |
| AiHubMix | 账户余额（USD） |
| Vercel AI Gateway | Credits 余额（USD，附累计消耗） |
| Ollama Cloud | 套餐额度 + 充值余额（USD） |
| 可当AI | 金币余额（可用 / 总额 / 冻结） |
| 模力方舟 | 资源包余额（CNY） |
| 302.AI | 账户余额（PTC，1 PTC = 1 USD） |
| Kie.ai | 积分余额（单数字 `data`） |
| Segmind | Credits 余额（`free-credits` 单列不叠加） |
| 优云智算 | MiniMax H3 积分余额（可用 / 总额 / 冻结） |
| Recraft | API 额度（1000 额度 = 1 USD） |
| Stability AI | Credits 余额 |
| AI/ML API | 账户余额（USD） |
| WaveSpeedAI | 账户余额（USD） |

金额类显示"还剩多少钱"，成本类显示"已经花了多少"，套餐类显示"这个周期还剩多少"——按接口真实含义展示，不把配额伪装成金额。

## 三步上手

<div class="figure"><img src="assets/brand/quickstart.svg" alt="三步上手：下载安装、粘贴 Key、打开查看余额"></div>

1. **装**：下载 APK，允许"安装未知来源应用"，覆盖安装保留原有数据。
2. **填 Key**：各家控制台 → API Keys → 新建 → 粘贴进 App，可保存多个命名账户。
3. **看**：打开即余额；想要更省事就开定时刷新、桌面小组件或悬浮球。

## 功能亮点

- 32 家内置服务商一个界面，另支持自定义服务商，统一查询与展示
- 负余额显示真实欠费值；套餐显示周期剩余；多币种自动识别 CNY / USD
- 密钥用 Android Keystore + AES/GCM 加密，明文不落盘
- 余额低于阈值就提醒，可设静音时段
- 趋势折线图 + 月度柱状图，近 7/30/90 天，可导出 CSV / JSON
- 桌面小组件、悬浮球、长按图标一键查余额
- 指纹 / 密码锁、隐藏余额、禁止截屏、禁通知
- 8 套界面主题（含经典安卓与复古风格）、8 种强调色、深色模式、自定义背景与文案

## 安全承诺

密钥不上传作者服务器；余额查询只请求各家官方接口，检查更新优先走 GitHub、GitHub 不通时回退 Gitee（更新包下载可能经 gh-proxy.com 镜像加速，不携带任何密钥）；TLS 校验恒开启；无广告 SDK、无第三方统计。详见 [隐私与安全](security.html)。
