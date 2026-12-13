# 更新日志

本项目的所有重要变更都会记录在此文件中。

格式基于 [Keep a Changelog](https://keepachangelog.com/zh-CN/1.1.0/)，
版本号遵循[语义化版本](https://semver.org/lang/zh-CN/)。

## [未发布]

### 变更

- 代理设置移除未实现的 HTTPS 选项，旧配置归为 HTTP
- 服务商与刷新间隔改为单一读取入口

### 移除

- HTTPS 代理选项

### 修复

- 配额型服务商开启余额提醒后反复提示余额不足
- 重启手机后定时刷新间隔变为 60 秒
- 重复点击通知或悬浮球会叠加多个主界面实例
- 历史记录与 Token 统计并发写入时互相覆盖
- 非中文系统下金额小数分隔符显示错误
- SOCKS5 代理账号密码不生效

## [1.5.7] - 2026-12-11

### 新增

- 小米 MiMo、智云河南、无量 AI 三家服务商，共 18 家
- 服务商品牌图标

### 修复

- 自定义 Key 前缀导致无法查询
- 设置页分类图标与主题配色被错误染色
- 代理摘要不显示实际协议

## [1.0.0] - 2026-07-26

### 新增

- 首次发布
- 支持 DeepSeek API 余额查询
- 支持算术验证码防滥用

[未发布]: https://github.com/RXHrxh520/APIBalance/compare/v1.5.7...HEAD
[1.5.7]: https://github.com/RXHrxh520/APIBalance/compare/v1.5.6...v1.5.7
[1.0.0]: https://github.com/RXHrxh520/APIBalance/releases/tag/v1.0
