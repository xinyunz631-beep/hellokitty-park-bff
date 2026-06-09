# BFF 统一订单场景枚举补充

## 基本信息

- 日期：2026-06-09
- 分支：uat
- 提交：c1d8202（代码发布提交）
- 发布环境：UAT 已发布
- 影响端：小程序
- 变更类型：字段变更 / 文档补充

## 变更摘要

统一订单请求 `sceneType` 从普通字符串补成后端 common 枚举 `OrderSceneType`，让前端明确只能传 `TICKET/MALL/HOTEL`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/orders/confirm` | `sceneType` 代码类型为 `String` | `sceneType` 代码类型为 `OrderSceneType` | 传枚举名字符串：`TICKET`、`MALL`、`HOTEL` |
| POST | `/api/bff/orders` | `sceneType` 代码类型为 `String` | `sceneType` 代码类型为 `OrderSceneType` | 同上 |

## 请求变化

- 新增字段：无。
- 删除字段：无。
- 必填变化：无，`sceneType` 仍必填。
- Header/鉴权变化：无。

## 响应变化

- 新增字段：无。
- 删除字段：无。
- 业务码/错误码：非法枚举值由请求反序列化或订单服务场景校验拦截。
- 数据行为：统一订单只支持 `TICKET/MALL/HOTEL`，不支持 `ALL/DINING`。

## 前端改造

- 是否需要改造：需要核对入参。
- 改造点：下单确认和创建订单请求的 `sceneType` 固定传 `TICKET`、`MALL`、`HOTEL` 三选一。
- 兼容策略：字段 JSON 形态仍是字符串，前端已传合法值的代码不需要改。

## 验证记录

- 环境：本地。
- 请求：`mvn -q -DskipTests -pl hellokitty-park-common,hellokitty-park-order-service,hellokitty-park-bff-service -am compile`。
- 结果：编译通过。
- 环境：UAT。
- 发布：通过服务器侧 Jenkins job shell fallback 发布 `order`、`bff`，构建模块包含 `hellokitty-park-common`、`hellokitty-park-order-service`、`hellokitty-park-bff-service`。
- 服务：`hellokitty-order`、`hellokitty-bff` 均为 `RUNNING`，本机健康检查返回 `status=UP`。
- 健康检查：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 HTTP 200，`status=UP`，`X-Trace-Id=dcc365181af14303a988f53b0c1041ac`。
- 路由验证：`POST https://hellokitty-uat.yoursite.xin/api/bff/orders/confirm` 不带 Token 返回 HTTP 401，`code=AUTH_TOKEN_MISSING`，确认 UAT BFF 已发布该路由。
- Swagger 验证：`GET https://hellokitty-uat.yoursite.xin/bff/v3/api-docs` 返回 HTTP 200，`components.schemas.OrderUnifiedRequest.properties.sceneType.enum=["TICKET","MALL","HOTEL"]`。
