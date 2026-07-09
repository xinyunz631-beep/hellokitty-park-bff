# 管理端订单导出进度字段兼容

- 日期：2026-06-27
- 影响端：后端管理平台、hkp-admin
- 类型：响应字段兼容 / 无新增路径
- 后端模块：hellokitty-park-admin-config-service

## 背景

hkp-admin 订单导出任务列表当前读取 `progressPercent` 展示进度；后端订单导出任务响应只返回 `progress`，导致已完成任务在前端进度列显示 `-`。

## 本次修复

- `POST /api/admin-config/orders/reconciliation/export` 创建任务响应新增 `progressPercent`。
- `GET /api/admin-config/orders/reconciliation/export-tasks` 列表项新增 `progressPercent`。
- `progressPercent` 与已有 `progress` 数值完全一致，当前取值规则为 `queued=0`、`processing=50`、`finished=100`、`failed=0`。
- 已有 `progress` 字段继续保留，兼容其他调用方。

## 前端影响

- 前端无需改代码；现有 `progressPercent` 读取逻辑可直接显示进度。
- 接口路径、请求参数、下载逻辑均不变。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：`admin-config -am compile` 通过；定向单测被既有测试编译缺类/签名问题阻断。
- UAT 验证建议：创建或查询订单导出任务，确认响应同时包含 `progress` 和 `progressPercent`，并确认已完成任务前端进度列显示 `100`。
