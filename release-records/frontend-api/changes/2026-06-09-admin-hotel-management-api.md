# 管理后台酒店中心原生接口

日期：2026-06-09

## 变更

- 新增酒店资料接口：`GET/POST /api/admin-config/hotel/profiles`、`GET/PUT/PATCH /api/admin-config/hotel/profiles/{id}`。
- 新增房型套餐接口：`GET/POST /api/admin-config/hotel/rooms`、`GET/PUT/PATCH /api/admin-config/hotel/rooms/{id}`。
- 新增房态库存接口：`GET /api/admin-config/hotel/inventory`、`PUT /api/admin-config/hotel/inventory/{id}`。
- 新增入住和取消规则接口：`GET/POST /api/admin-config/hotel/rules`、`PUT/PATCH /api/admin-config/hotel/rules/{id}`。
- 新增 `admin_hotel_profile`、`admin_hotel_room_type`、`admin_hotel_rate_plan`、`admin_hotel_inventory_day`、`admin_hotel_booking_rule` 表，价规独立落表，接口响应聚合为前端 `ratePlans`。
- 新增酒店中心菜单和 API 权限：`HOTEL`、`HOTEL_PROFILE`、`HOTEL_ROOM`、`HOTEL_INVENTORY`、`HOTEL_RULE`、`API_ADMIN_HOTEL_*`。

## 前端影响

- `/trade/hotel/profile` 接 `/api/admin-config/hotel/profiles`，资料详情、保存和状态变更不再使用 mock。
- `/trade/hotel/rooms` 和房型新增/编辑页接 `/api/admin-config/hotel/rooms`；响应的 `ratePlans` 已聚合，可继续按现有 `HotelRoomType` 消费。
- `/trade/hotel/inventory` 接 `/api/admin-config/hotel/inventory`；返回的 `inventoryId` 需要原样用于 `PUT /api/admin-config/hotel/inventory/{id}`。
- `/trade/hotel/rules` 接 `/api/admin-config/hotel/rules`，支持入住人数、联系人手机号、发票、取消政策、POS 终端和核验方式字段。
- hkp-admin service 路径应从裸 `/hotel/**` 改为代理路径 `/admin-config/hotel/**`；代码内 Path 对应 `/api/admin-config/hotel/**`。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 酒店查询需要 `API_ADMIN_HOTEL_READ`；新增、编辑、状态变更分别需要 `API_ADMIN_HOTEL_CREATE`、`API_ADMIN_HOTEL_UPDATE`、`API_ADMIN_HOTEL_STATUS`。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 本地已通过：`git diff --check`。
- 本地已通过：新增 HotelAdmin Java 文件 SQL 扫描无业务 SQL 泄漏。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `admin-config,order,thirdparty`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`。
- UAT SQL：已确认 `admin_hotel_profile`、`admin_hotel_room_type`、`admin_hotel_rate_plan`、`admin_hotel_inventory_day`、`admin_hotel_booking_rule` 存在，并用已部署 jar 内的 `V16__create_admin_hotel_management.sql` 补执行权限数据。
- UAT 验证补充（2026-06-09）：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/admin-config/hotel/profiles?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态已验证：`GET /api/admin-config/hotel/profiles?page=1&size=5`、`/hotel/rooms`、`/hotel/inventory`、`/hotel/rules` 均返回 `200 OK`；当前 UAT 酒店数据为空。
- 登录态新增/编辑、详情和房态日历编辑仍需前端联调或专用测试数据验证。
