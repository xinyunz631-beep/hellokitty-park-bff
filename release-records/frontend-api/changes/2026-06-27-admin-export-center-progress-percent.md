# 管理端下载中心进度字段兼容

- 日期：2026-06-27
- 影响端：后端管理平台、hkp-admin
- 类型：响应字段兼容 / 无新增路径
- 后端模块：hellokitty-park-admin-config-service

## 背景

hkp-admin 下载任务列表当前进度列读取 `progressPercent`；`GET /api/admin-config/export-center/tasks` 已返回 `progress`，但未返回 `progressPercent`，导致会员导出等任务在下载中心显示进度为 `-`。

## 本次修复

- `GET /api/admin-config/export-center/tasks` 列表项新增 `progressPercent`。
- `GET /api/admin-config/export-center/tasks/{taskId}` 详情同步新增 `progressPercent`。
- `progressPercent` 与已有 `progress` 数值完全一致，当前取值规则为 `queued=0`、`processing=50`、`finished=100`、`failed/expired=0`。
- 已有 `progress` 字段继续保留，兼容其他调用方。

## 前端影响

- 前端无需改代码；现有 `progressPercent` 读取逻辑可直接显示下载中心任务进度。
- 接口路径、请求参数、下载逻辑均不变。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：`admin-config -am compile` 通过。
- UAT 验证建议：查询 `/api/admin-config/export-center/tasks?current=1&page=1&pageSize=8&size=8`，确认会员导出任务同时包含 `progress` 和 `progressPercent`，并确认生成中任务进度列显示 `50`。
