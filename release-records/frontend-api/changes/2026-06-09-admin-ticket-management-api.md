# 管理后台票务中心原生接口

日期：2026-06-09

## 变更

- 新增票务商品接口：`GET/POST /api/admin-config/ticket/products`、`GET/PUT/PATCH /api/admin-config/ticket/products/{id}`。
- 新增库存日历接口：`GET /api/admin-config/ticket/inventory`、`PUT /api/admin-config/ticket/inventory/{id}`。
- 新增 `admin_ticket_product`、`admin_ticket_inventory_day` 表，完整保存票务商品、票种实名、核验方式、加购、审计记录、库存日历。
- 新增票务中心菜单和 API 权限：`TICKET`、`TICKET_PRODUCT`、`TICKET_INVENTORY`、`TICKET_RULE`、`TICKET_AUDIT`、`API_ADMIN_TICKET_*`。

## 前端影响

- `/trade/ticket/products` 可直接接 `TicketProductView`，不需要再从 `/purchase/menus` 推断 `productType`、`skuRules`、实名字段和核验方式。
- `/trade/ticket/inventory` 接 `/api/admin-config/ticket/inventory`；库存日历返回的 `id` 需要原样用于 `PUT /api/admin-config/ticket/inventory/{id}`。
- `/trade/ticket/rules` 和 `/trade/ticket/audit` 可复用商品详情、库存日历和状态接口。
- 旧 `/api/admin-config/purchase/menus` 保留给小程序购票入口卡片配置，不建议作为完整票务商品接口继续扩展。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 票务查询需要 `API_ADMIN_TICKET_READ`；新增、编辑、状态变更和库存编辑分别需要对应 `API_ADMIN_TICKET_*` 权限。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 本地已通过：`git diff --check`。
- 本地已通过：新增 TicketAdmin Java 文件 SQL 扫描无业务 SQL 泄漏。
- 本地已通过：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am test`。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `admin-config,order,thirdparty`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`。
- UAT SQL：已确认 `admin_ticket_product`、`admin_ticket_inventory_day` 存在，并用已部署 jar 内的 `V15__create_admin_ticket_management.sql` 补执行权限数据。
- UAT 验证补充（2026-06-09）：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/admin-config/ticket/products?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态已验证：`GET /api/admin-config/ticket/products?page=1&size=5` 返回 `200 OK`，共 3 条；`GET /api/admin-config/ticket/products/3` 返回 `200 OK`；`GET /api/admin-config/ticket/inventory?page=1&size=5` 返回 `200 OK`，共 93 条。
- 登录态新增/编辑、状态变更和库存单日编辑仍需前端联调或专用测试数据验证。
