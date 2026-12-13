# 更新日志

本项目所有值得记录的变更都写在这里。

格式参考 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循[语义化版本](https://semver.org/lang/zh-CN/)。

## [未发布]

### 变更

- 代理设置移除从未实现的 HTTPS 选项，旧配置自动归为 HTTP
- 服务商、刷新间隔等公共配置改为单一读取入口

### 修复

- 配额型服务商（Kimi Code、GLM Coding、Codex）开启余额提醒后反复提示余额不足
- 重启手机后定时刷新间隔变为 60 秒
- 重复点击通知或悬浮球会叠加多个主界面实例
- 历史记录与 Token 统计在并发写入时互相覆盖
- 非中文系统下金额的小数分隔符显示错误
- SOCKS5 代理的账号密码不生效

### 移除

- HTTPS 代理选项

## [1.5.7] - 2026-12-11

### 新增

- 小米 MiMo、智云河南、无量 AI 三家服务商，共 18 家
- 各服务商的品牌图标

### 修复

- 自定义 Key 前缀导致无法查询
- 设置页分类图标与主题配色被错误染色
- 代理摘要不显示实际协议

## [1.0.0] - 2026-07-26

### 新增

- 首次发布
- 支持 DeepSeek API 余额查询
- 支持算术验证码防滥用

## 已知问题

- 峰谷时段判断只覆盖元旦、劳动节、国庆，农历节日期间可能误判
- 代理不可用时静默回落到直连，界面上没有提示

## 历史版本

以下版本没有留下变更记录，仅保留发布产物：

[v1.2] · [v1.3.1] · [v1.4] · [v1.5] · [v1.5.1] · [v1.5.2] · [v1.5.3] · [v1.5.4] · [v1.5.5] · [v1.5.6]

版本 1.1 与 1.3 未找到发布记录。

[未发布]: https://github.com/RXHrxh520/APIBalance/compare/v1.5.7...HEAD
[1.5.7]: https://github.com/RXHrxh520/APIBalance/compare/v1.5.6...v1.5.7
[1.0.0]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.0
[v1.2]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.2
[v1.3.1]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.3.1
[v1.4]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.4
[v1.5]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5
[v1.5.1]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.1
[v1.5.2]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.2
[v1.5.3]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.3
[v1.5.4]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.4
[v1.5.5]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.5
[v1.5.6]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.5.6
