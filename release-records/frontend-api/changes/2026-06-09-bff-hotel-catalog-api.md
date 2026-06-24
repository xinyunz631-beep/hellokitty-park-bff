# BFF 酒店目录和房态读取接口

## 基本信息

- 日期：2026-06-09
- 分支：uat
- 提交：c67cc14
- 发布环境：UAT 已发布
- 影响端：小程序
- 变更类型：新增

## 变更摘要

补齐小程序酒店下单前的 BFF 读取接口，前端可以从 BFF 获取已发布酒店、房型、价规和房态库存，再把 `hotelId/roomTypeId/ratePlanId` 传给统一订单确认和创建接口。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/hotels` | 无酒店目录 BFF | 新增酒店列表 | 酒店首页读取已发布酒店 |
| GET | `/api/bff/hotels/{hotelId}` | 无酒店详情 BFF | 新增酒店详情和可售房型价规 | 酒店详情页读取资料、房型、价规 |
| GET | `/api/bff/hotels/{hotelId}/rooms` | 无房型价规 BFF | 新增房型价规列表 | 选房页读取 `roomTypeId/ratePlanId` |
| GET | `/api/bff/hotels/{hotelId}/inventory` | 无房态 BFF | 新增房态库存日历 | 按日期展示可售库存和价格 |

## 请求变化

- 新增字段：无。
- 删除字段：无。
- 必填变化：无。
- Header/鉴权变化：新增接口均为登录接口，`GET` 不需要签名。

## 响应变化

- 新增响应对象：`BffHotelProfileView`、`BffHotelRoomView`、`BffHotelInventoryDayView`、`BffHotelDetailResponse`。
- 删除字段：无。
- 业务码/错误码：不可见酒店返回 `BFF_HOTEL_NOT_AVAILABLE`；admin-config 无响应或返回失败时 BFF 返回 `BFF_HOTEL_SOURCE_UNAVAILABLE`。
- 数据行为：只展示后台已发布酒店、已发布房型和 `onSale` 价规/房态；最终价格、连续日期库存、优惠券和库存锁仍由统一订单确认与创建接口二次校验。

## 前端改造

- 是否需要改造：需要。
- 改造点：酒店首页、酒店详情、选房和房态日历改为调用 `/api/bff/hotels/**`；酒店确认单继续调用 `/api/bff/orders/confirm`，创建订单调用 `/api/bff/orders`。
- 兼容策略：前端不要直连 `/api/admin-config/hotel/**` 或 `/api/admin-config/mini-program/hotels/**`；这些路径分别属于管理后台和 BFF 内部读取。

## 验证记录

- 环境：本地。
- 请求：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`。
- 结果：编译通过。
- 请求：`git diff --check`。
- 结果：格式检查通过。
- 环境：UAT。
- 发布：服务器侧 Jenkins job shell fallback 发布 `admin-config`、`bff`，Maven 构建成功，服务重启后 `hellokitty-admin-config` 和 `hellokitty-bff` 均为 `RUNNING`。
- 健康检查：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 HTTP 200，`status=UP`，`X-Trace-Id=43850aa4fd2941f19f4e0da944a4c7dc`。
- 路由验证：`GET https://hellokitty-uat.yoursite.xin/api/bff/hotels` 不带 Token 返回 HTTP 401，`code=AUTH_TOKEN_MISSING`，确认酒店 BFF 路由已发布并受登录保护。
- Swagger 验证：`GET https://hellokitty-uat.yoursite.xin/bff/v3/api-docs` 返回 HTTP 200，包含 `BFF 酒店接口`、`BffHotelProfileView`、`BffHotelRoomView`、`BffHotelInventoryDayView` 和 `/api/bff/hotels/**` 路径。
- 数据源验证：`GET http://47.99.149.184:8086/api/admin-config/mini-program/hotels?page=1&size=1` 返回 HTTP 200，`total=1`，首条酒店 `hotelId=HKP-HOTEL-001`。
