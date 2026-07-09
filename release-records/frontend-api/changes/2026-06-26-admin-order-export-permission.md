# 管理端订单导出创建权限补齐

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：权限数据补齐/生产发布前置修复
- 涉及接口：`POST /api/admin-config/orders/reconciliation/export`

## 背景

hkp-admin 财务风控页已按契约调用订单中心专项导出创建接口。生产只读核对发现权限表仅包含订单导出任务列表和下载的 GET 权限，缺少创建导出任务的 POST 权限，导致新前端发布后点击导出会失败。

## 变更

- 新增 `V64__grant_admin_order_export_permission.sql`。
- 新增 API 权限 `API_ADMIN_ORDER_EXPORT`，方法为 `POST`，路径为 `/api/admin-config/orders/reconciliation/export`。
- 将 `API_ADMIN_ORDER_EXPORT` 授权给 `SUPER_ADMIN`。

## 前端影响

前端不需要改路径、字段或调用方式。生产发布 `admin-config` 并执行 V64 后，财务风控页“导出当前筛选”可正常创建订单导出任务。

## 验证

- 生产只读确认修复前权限表缺少 `POST /api/admin-config/orders/reconciliation/export`，仅有 `GET /orders/reconciliation/export-tasks` 和下载权限。
- 待发布 `admin-config` 后，复查权限表和登录态导出创建接口。
