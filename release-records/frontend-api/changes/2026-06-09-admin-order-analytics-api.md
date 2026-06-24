# 管理后台订单中心和数据分析接口

日期：2026-06-09

## 变更

- 新增 `GET /api/admin-config/orders`：分页查询跨业态订单，订单主数据来自 `park_order` 和 `park_order_item`。
- 新增 `GET /api/admin-config/orders/{id}`：查询订单详情，`id` 支持 `orderNo` 或数据库 ID。
- 新增 `GET /api/admin-config/orders/aftersales`、`PATCH /api/admin-config/orders/aftersales/{id}/audit`：售后列表和审核。
- 新增 `GET /api/admin-config/orders/logistics`、`PATCH /api/admin-config/orders/logistics/{id}`：物流处理列表和处理。
- 新增 `GET /api/admin-config/orders/reviews`、`PATCH /api/admin-config/orders/reviews/{id}/status`：评价审核列表和状态更新。
- 新增 `GET /api/admin-config/analytics/insights`：返回实时分析、转化漏斗和会员洞察字段形状。
- 新增 `admin_order_aftersale`、`admin_order_logistics`、`admin_order_review` 三张管理侧扩展表，用 JSONB 快照保存前端售后、物流和评价 DTO 差异字段；本次不写入 mock seed。
- 新增权限资源 `ORDER_CENTER`、`ORDER_LIST`、`ORDER_AFTERSALE`、`ORDER_LOGISTICS`、`ORDER_REVIEW`、`ANALYTICS` 及对应 API 权限，默认授予 `SUPER_ADMIN`。

## 前端影响

- `hkp-admin/src/services/order.ts` 需要从裸 `/orders/**` 切换为 `/admin-config/orders/**`。
- `hkp-admin/src/services/analytics.ts` 需要从裸 `/analytics/insights` 切换为 `/admin-config/analytics/insights`。
- 订单列表和详情响应对齐前端 `OrderRecord` 字段形状；不向前端暴露原始 `userId/openId`，会员编号使用后端脱敏派生展示值。
- 售后、物流、评价响应对齐 `AftersaleRecord`、`OrderLogisticsRecord`、`OrderReviewRecord`；扩展表当前可能为空，后续由真实售后、物流和评价链路写入。
- 数据分析响应对齐 `AnalyticsInsightRecord`，当前使用订单和管理侧扩展表做实时聚合，不写 mock 样例数据。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 订单、售后、物流、评价查询需要 `API_ADMIN_ORDER_READ`。
- 售后审核、物流处理、评价状态更新需要 `API_ADMIN_ORDER_OPERATION`。
- 数据分析查询需要 `API_ADMIN_ANALYTICS_READ`。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 本地 SQL 规范检查：新增 Java 源码未包含业务 SQL，CRUD 和查询位于 `OrderAdminMapper.xml`，DDL 和权限数据位于 `V22__create_admin_order_analytics_management.sql`。
- UAT 已通过 Jenkins server-side job shell fallback 发布 `admin-config`，发布标识 `codex-admin-config-order-analytics-f02bcf4`。
- UAT 健康检查：`GET http://127.0.0.1:8086/actuator/health` 返回 `200`、`status=UP`。
- UAT 已补执行 `V22__create_admin_order_analytics_management.sql`；`admin_order_aftersale`、`admin_order_logistics`、`admin_order_review` 表存在，`API_ADMIN_ORDER_READ`、`API_ADMIN_ORDER_OPERATION`、`API_ADMIN_ANALYTICS_READ` 权限资源存在并授予 `SUPER_ADMIN`。
- UAT 鉴权验证：匿名 `GET /api/admin-config/orders?page=1&size=1` 和 `GET /api/admin-config/analytics/insights` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态验证：订单列表、售后列表、物流列表、评价列表均返回 `200 OK`，当前 `total=0`；数据分析洞察返回 `200 OK`，`total=3`。
- UAT 写接口无污染验证：PATCH 不存在售后、物流、评价 ID 分别返回 `400 ADMIN_ORDER_AFTERSALE_NOT_FOUND`、`400 ADMIN_ORDER_LOGISTICS_NOT_FOUND`、`400 ADMIN_ORDER_REVIEW_NOT_FOUND`；验证后三张扩展表行数仍为 `0`。
