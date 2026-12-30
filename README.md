<p align="center">
  <img src="https://count.getloli.com/get/@RXHrxh520.APIBalance?theme=moebooru" alt="" height="72">
</p>

<p align="center">
  <img src="assets/brand/banner.jpg" alt="APIBalance" width="820">
</p>

<h1 align="center">APIBalance</h1>

<p align="center">
  <b>一个安卓 App，查完 32 家 AI 的余额和套餐配额</b><br>
  <sub>DeepSeek · Kimi · 智谱 GLM · OpenAI · Anthropic · 硅基流动 · OpenRouter · 阶跃星辰 · PPIO · Novita · 魔搭</sub><br>
  <sub>密钥只存在你自己的手机里，只发给对应的服务商，不经过作者服务器</sub>
</p>

<p align="center">
  <a href="https://github.com/RXHrxh520/APIBalance/releases/latest"><b>⬇ 下载最新版 APK</b></a>
  &nbsp;·&nbsp;
  <a href="https://rxhrxh520.github.io/APIBalance/">在线文档</a>
  &nbsp;·&nbsp;
  <a href="docs/faq.md">安装与常见问题</a>
  &nbsp;·&nbsp;
  QQ 群：235492286
</p>

<p align="center">
  <img src="https://img.shields.io/github/stars/RXHrxh520/APIBalance?style=social" alt="Stars">
  <img src="https://img.shields.io/github/downloads/RXHrxh520/APIBalance/total?style=social" alt="Downloads">
  <br>
  <img src="https://img.shields.io/github/v/release/RXHrxh520/APIBalance?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=brightgreen" alt="Release">
  <img src="https://img.shields.io/badge/源码-v1.5.9-blue" alt="Source Version">
  <img src="https://img.shields.io/github/license/RXHrxh520/APIBalance?color=brightgreen" alt="License">
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Platform">
  <img src="https://img.shields.io/badge/语言-中文%20%7C%20English%20%7C%20繁體%20%7C%20萌语%20%7C%20Esperanto-blue" alt="Language">
  <img src="https://img.shields.io/github/last-commit/RXHrxh520/APIBalance?color=ff69b4" alt="Last Commit">
</p>

---

> [!IMPORTANT]
> **官方发布说明**
>
> 本项目只有 Android 客户端，代码以 BSD-3-Clause 开源。自行编译是许可证允许的正常行为；欢迎自编译，但请标注“非官方构建”，不要使用官方标识。
>
> 官方 APK 仅通过 GitHub / Gitee 的 **RXHrxh520** 仓库 Releases 发布。**第三方下载站**、同名账号、同名仓库、镜像站、网盘或下载器，目前均非本人发布或运营；其提供的 APK、页面介绍和下载入口不代表本人认可，也不构成授权或背书。请核对 Release 发布者和 SHA-256。
>
> 对冒用官方身份、篡改安装包或诱导下载的行为，作者保留追究责任的权利。

## 这是干什么用的

你在 DeepSeek 充过钱、在 Kimi 充过钱、在 Claude 也充过钱。想看还剩多少，得一家家登录后台翻——32 家就得翻 32 个控制台。

**APIBalance 把这 32 家放进一个界面**：打开就看完所有余额、赠金、套餐剩余，还能看趋势、设提醒、放桌面小组件。

它只做一件事：**读余额**。不转发你的请求、不做代理、不碰你的对话内容。

## 支持的服务商

| 服务商 | 能查到什么 | Key 类型 |
|---|---|---|
| **DeepSeek** | 总额 / 赠金 / 充值，欠费显示真实负值 | API Key |
| **Kimi（Moonshot）** | 账户余额 | API Key |
| **智谱 GLM** | 账户余额（新旧格式 Key 都兼容） | API Key |
| **OpenAI** | 近 30 天组织成本（不是余额） | Admin Key |
| **Anthropic（Claude）** | 组织累计成本 | Admin Key |
| **火山方舟** | 账户余额 | AccessKey / SecretKey |
| **Kimi Code** | 5 小时 / 月度剩余配额（旧版或企业版套餐仍含每周） | 订阅套餐 |
| **GLM Coding** | 5 小时 / 每周剩余配额 | 订阅套餐 |
| **Codex** | 套餐配额 | 订阅套餐 |
| **魔搭 ModelScope** | 魔粒余额（可用 / 总额 / 冻结） | 访问令牌（ms-） |
| **硅基流动 SiliconFlow** | 账户总额 / 赠金 / 充值余额 | API Key（sk-） |
| **OpenRouter** | Credits 余额（总额 − 已用） | Management Key（sk-or-） |
| **阶跃星辰 StepFun** | 现金余额 / 代金券余额 | API Key（sk-） |
| **PPIO 派欧云** | 可用余额 / 现金 / 信用额度（1/10000 元） | API Key |
| **Novita AI** | 可用余额 / 现金 / 信用额度（1/10000 USD） | API Key |
| **小米 MiMo** | 可用余额 / 现金 / 赠金 / 授信（CNY） | API Key（sk-） |
| **智云河南** | 账户余额 / 冻结余额（CNY） | API Key（Bearer sk-xxx） |
| **无量AI** | 可用余额（CNY） | API Key（Bearer） |
| **Z.ai** | 账户余额（USD） | API Key |
| **AiHubMix** | 账户余额（USD） | 系统访问令牌（Manage Key，fd...） |
| **Vercel AI Gateway** | Credits 余额（USD，附累计消耗） | API Key |
| **Ollama Cloud** | 套餐额度 + 充值余额（USD） | API Key |
| **可当AI** | 金币余额（可用 / 总额 / 冻结） | API Key（sk-） |
| **模力方舟** | 资源包余额（CNY） | API Key |
| **302.AI** | 账户余额（PTC，1 PTC = 1 USD） | API Key（需开启余额查询权限） |
| **Kie.ai** | 积分余额（单数字 `data`） | API Key（Bearer） |
| **Segmind** | Credits 余额（`free-credits` 单列不叠加） | API Key（x-api-key，SG_） |
| **优云智算** | MiniMax H3 积分余额（可用 / 总额 / 冻结） | 视频工作台专属 Key（sk-ml-） |
| **Recraft** | API 额度（1000 额度 = 1 USD） | API Token（Bearer） |
| **Stability AI** | Credits 余额 | API Key（Bearer） |
| **AI/ML API** | 账户余额（USD） | API Key（Bearer） |
| **WaveSpeedAI** | 账户余额（USD） | API Key（Bearer） |

> 金额类显示"还剩多少钱"，成本类显示"已经花了多少"，套餐类显示"这个周期还剩多少"——**按接口真实含义显示，不把配额伪装成金额**。

## 三步上手

1. **装**：点上方下载按钮，允许"安装未知来源应用"，覆盖安装即可（保留原有数据）。
2. **填 Key**：各家控制台 → API Keys → 新建 → 复制粘贴进 App。多个账号可分别命名保存（"工作号""个人号"）。
3. **看**：打开就是余额。想要更省事，去设置里开定时自动刷新、桌面小组件或悬浮球。

不知道 Key 在哪拿？看 [常见问题](docs/faq.md)。

## 功能亮点

- **32 家内置服务商一个界面**：另支持自定义服务商，统一查询、统一展示，不用来回切后台。
- **不糊弄数字**：负余额显示真实欠费值；套餐显示周期剩余；多币种自动识别 CNY / USD。
- **密钥本地加密**：Android Keystore + AES/GCM，密钥不出硬件，明文不落盘。
- **余额掉了会提醒**：低于阈值发通知，可设静音时段。
- **能看趋势**：折线图 + 月度柱状图，近 7 / 30 / 90 天消耗一目了然，可导出 CSV / JSON。
- **桌面就能看**：小组件、悬浮球、长按图标"一键查余额"，不打开 App 也知道剩多少。
- **锁得住**：指纹 / 密码锁、隐藏余额（\*\*\*\*）、禁止截屏、禁通知，三开关独立。
- **能自己装修**：8 套界面主题（含千禧年网页风）、8 种强调色、深色模式、自定义背景、首页小卡片文案可编辑、多语言（含萌语、世界语）。

完整 60+ 项功能见 [功能清单](docs/features.md)。

## 截图

> 以下截图为 Android 12 模拟器实拍，使用本地演示数据，不含真实密钥。

<p align="center">
  <img src="assets/screenshots/balance.png" width="240" alt="余额主界面">
  &nbsp;&nbsp;
  <img src="assets/screenshots/trend.png" width="240" alt="趋势图">
  &nbsp;&nbsp;
  <img src="assets/screenshots/mine.png" width="240" alt="个人主页">
</p>
<p align="center"><sub>余额主界面 · 趋势图 · 个人主页</sub></p>

## 为什么可以放心用

- **密钥不上传作者服务器**：只存本机，用系统级 Android Keystore 加密；查询时只把凭据发给对应服务商，作者拿不到。
- **只连官方接口**：余额查询仅请求各家官方接口；检查更新优先走 GitHub、失败回退 Gitee，更新包下载可能经 gh-proxy.com 镜像加速（不携带任何密钥）。TLS 校验恒开启，无广告 SDK、无第三方统计。
- **能识别假包**：安全中心内置官方证书指纹，被重新签名的仿冒包会当场报出实际指纹。
- **随时能搬走**：备份导出 `.bin` / `.zip`（密码加密），换手机一键还原。

详见 [隐私与安全](docs/security.md)。

## 常见问题（简版）

| 问题 | 答案 |
|---|---|
| 提示"签名不一致"装不上 | 先卸载旧版再装（**先备份**，卸载会清密钥） |
| 余额显示 0 / -0.00 | 旧版会把接口的 `-0.00` 洗成 `0.00`；v1.5.4 起如实显示 |
| 主题切换没生效 | 到 设置 → 主题中心 重新选择一次；主题中心提供 8 套界面主题与 8 种强调色 |
| 报 401 / 403 | Key 有空格、过期，或需要走代理 |
| 报 429 | 被限流，等几分钟，把自动刷新间隔调长 |
| 关掉 App 不提醒了 | 安卓省电策略，允许后台活动 + 自启动 |
| 换手机怎么迁移 | 备份导出 → 新机导入同一密码恢复 |

更多见 [完整常见问题](docs/faq.md)。

## 文档

| 我想… | 去哪看 |
|---|---|
| 浏览排版好的文档站 | [文档站](https://rxhrxh520.github.io/APIBalance/) |
| 看全部功能（60+ 项） | [功能清单](docs/features.md) |
| 装不上、报错 | [常见问题](docs/faq.md) |
| 了解密钥怎么加密 | [隐私与安全](docs/security.md) |
| 自己编译 / 源码结构 | [构建说明](docs/build.md) |
| 安全漏洞怎么报 | [安全策略](.github/SECURITY.md) |

## 仓库结构

| 目录 / 文件 | 内容 |
|---|---|
| `app/` | Android 源码与资源 |
| `docs/` | 文档站本体（`_layouts` 自定义布局、`assets/css` 自定义样式） |
| `assets/brand/` | 横幅、Logo、社交预览图 |
| `assets/screenshots/` | 应用截图（README 引用） |
| `scripts/` | 发版辅助脚本（版本升位等） |
| `.github/` | Issue/PR 模板、安全策略、贡献指南、行为准则、Actions |

## 参与贡献

- 提 Issue：报告 Bug、建议新功能（模板已内置）
- 提 PR：修问题、优化代码（见 [PR 模板](.github/PULL_REQUEST_TEMPLATE.md)）
- 翻译：完善 `values`、`values-en`、`values-zh-rTW`、`values-b+zh+MEOW` 等多语言
- 报告安全问题：请走 [安全策略](.github/SECURITY.md) 的私密通道，不要公开贴细节

细则见 [贡献指南](.github/CONTRIBUTING.md)，社区规范见 [行为准则](.github/CODE_OF_CONDUCT.md)。

开发约定：新增 Java 文件必须带 BSD 3-Clause 版权头；不引入第三方统计/广告 SDK；不擅自修改各家 API 端点。

## 开源协议

本项目基于 **BSD 3-Clause License** 开源。

- 本软件永远开源免费。如您是付费购买的，请联系对应发售方退款。
- 仅调用各家服务商官方余额 API，仅供学习交流使用，作者不承担滥用 API 导致的任何账号风险。
- 图标说明：App 图标为 Deepseek 的萌化版形象；QQ 图标取自系统素材；GitHub 图标为官方 Octicons（MIT）；其余图标为 Material Design Icons 风格（Apache 2.0）。

## 免责声明

- 本项目仅供学习交流使用，请勿用于任何违法用途。
- 查询余额本身不产生额外费用；但调用各家 API 会产生 token 消耗，请自行注意。
- 作者不承担因滥用 API、泄露 API Key 导致的任何账号风险与损失。
- 本项目官方版本仅发布在 GitHub 和 Gitee，其他平台均为盗版。

## 联系方式

- 项目仓库：<https://github.com/RXHrxh520/APIBalance>
- 交流群：235492286（QQ）
- 作者 QQ：406992556

> 觉得有用的话，点个 Star 就是最大的支持 ⭐
