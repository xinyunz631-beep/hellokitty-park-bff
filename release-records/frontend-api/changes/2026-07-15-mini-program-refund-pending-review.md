# 小程序退款申请改为后台审核

- 日期：2026-07-15
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：退款行为调整、售后审核流复用
- 接口：
  - `POST /api/bff/orders/{orderNo}/refunds`
  - `POST /api/bff/orders/{orderNo}/aftersales`
  - 管理端既有 `GET /api/admin-config/orders/aftersales`
  - 管理端既有 `PATCH /api/admin-config/orders/aftersales/{id}/audit`

## 行为变化

- 小程序订单详情直接退款入口不再调用订单服务真实退款，不再立即调用支付退款或智游宝退票。
- 小程序商城售后提交入口不再调用订单服务真实退款，统一登记 `admin_order_aftersale` 待审核退款申请。
- BFF 会把申请转发到 admin-config 内部退款申请接口，生成 `aftersaleStatus=pendingReview` 的售后单。
- admin-config 内部接口使用 `X-HKP-Internal-Token` 校验，避免 BFF 直接调用受管理端登录保护的控制台接口。
- 返回给小程序的操作结果改为 `operation=REFUND_APPLY`、`status=PENDING_REVIEW`，文案为“退款申请已提交，等待后台审核”。
- 后台审核通过后仍走既有控制台售后审核退款流程，由 admin-config 以 `operatorType=ADMIN` 调用订单服务真实退款。

## 兼容性

- 接口路径和请求体保持兼容。
- 前端需要把返回的 `PENDING_REVIEW` 视为申请提交成功，不要展示“退款已到账”或“退款成功”。
- 后台售后列表会出现小程序提交的待审核退款单，运营在控制台审核后才会触发实际退款。

## 发布

- 后端模块：`hellokitty-park-admin-config-service`、`hellokitty-park-bff-service`
- 不需要数据库迁移。

## 验证

- BFF 定向测试通过：
  - `BffOrderControllerTest#refundShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly`
  - `BffOrderAftersaleServiceTest#submitShouldCreatePendingReviewAftersaleInsteadOfRefundingDirectly`
- `hellokitty-park-bff-service -DskipTests compile` 通过。
- `hellokitty-park-admin-config-service -DskipTests compile` 通过。
- `InternalOrderAftersaleControllerTest` 已补充；当前 admin-config 测试编译被既有旧测试错误阻断，未作为本次发布门禁。
- `git diff --check` 通过。
