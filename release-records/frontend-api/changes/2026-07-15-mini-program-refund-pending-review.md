# 小程序退款申请改为后台审核

- 日期：2026-07-15
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：退款行为调整、售后审核流复用
- 接口：
  - `POST /api/bff/orders/{orderNo}/refunds`
  - `POST /api/bff/orders/{orderNo}/aftersales`
  - 订单域内部接口 `POST /api/order/orders/{orderNo}/refund-applications`
  - 管理端既有 `GET /api/admin-config/orders/aftersales`
  - 管理端既有 `PATCH /api/admin-config/orders/aftersales/{id}/audit`

## 行为变化

- 小程序订单详情直接退款入口不再调用订单服务真实退款，不再立即调用支付退款或智游宝退票。
- 小程序商城售后提交入口不再调用订单服务真实退款，BFF 统一转发到订单服务退款申请接口。
- 订单服务负责登记 `admin_order_aftersale` 待审核退款申请，生成 `aftersaleStatus=pendingReview` 的售后单。
- BFF 不直连 admin-config 订单接口；admin-config 只保留管理端售后审核职责。
- 返回给小程序的操作结果改为 `operation=REFUND_APPLY`、`status=PENDING_REVIEW`，文案为“退款申请已提交，等待后台审核”。
- 订单服务详情 `context` 会透出 `aftersaleStatus=PENDING_REVIEW`、`aftersaleNo`、`refundAmountCent`；BFF 面向小程序的 `orderStatus` 会展示为 `REFUND_REQUESTED`，使详情/列表进入“退款/售后”态。
- 已有活跃售后申请（`pendingReview/processing/approved`）时重复提交会幂等返回已有申请，不继续新增待审记录。
- 后台审核通过后仍走既有控制台售后审核退款流程，由 admin-config 以 `operatorType=ADMIN` 调用订单服务真实退款。

## 兼容性

- 接口路径和请求体保持兼容。
- 前端需要把返回的 `PENDING_REVIEW` 视为申请提交成功，不要展示“退款已到账”或“退款成功”。
- 前端如果只依赖 `orderStatus`，发布后会收到 `REFUND_REQUESTED`；如果读取 `context.aftersaleStatus`，可按 `PENDING_REVIEW` 展示“待审核/退款处理中”。
- 后台售后列表会出现小程序提交的待审核退款单，运营在控制台审核后才会触发实际退款。

## 发布

- 后端模块：`hellokitty-park-order-service`、`hellokitty-park-bff-service`
- 本次同时撤回上一版错误的 admin-config 内部接口和放行配置；admin-config 无需因小程序退款链路新增发布，但如果线上已发布上一版错误内部口，建议随本次一起发布 admin-config 清理暴露面。
- 不需要数据库迁移。

## 验证

- BFF 定向测试通过：
  - `BffOrderControllerTest#refundShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly`
  - `BffOrderAftersaleServiceTest#submitShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly`
- `BffOrderAftersaleServiceTest#submitShouldWrapAftersaleApplicationFeignFailureAsBusinessError` 通过。
- `OrderLifecycleMapperXmlTest` 通过。
- `mvn -pl hellokitty-park-order-service,hellokitty-park-bff-service -am -DskipTests compile` 通过。
- `mvn -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- `git diff --check` 通过。
