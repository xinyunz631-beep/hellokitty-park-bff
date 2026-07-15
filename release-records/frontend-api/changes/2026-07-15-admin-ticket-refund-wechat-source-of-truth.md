# 后台票务退款以支付退款结果为终态

- 日期：2026-07-15
- 影响端：小程序、后端管理平台
- 变更类型：退款行为修正、三方结果解耦
- 小程序接口：`POST /api/bff/orders/{orderNo}/refunds`
- 管理端接口：`PATCH /api/admin-config/orders/aftersales/{id}/audit`
- 订单域内部接口：`POST /api/order/orders/{orderNo}/refunds`

## 行为口径

- 小程序只提交 `pendingReview` 退款申请，不直接退款。
- 后台审核通过后，订单服务同时处理智游宝退票和微信支付退款。
- 智游宝退票成功时，票履约和订单退款均正常完成。
- 智游宝退票失败时，写入独立补偿任务，票履约保持 `PROCESSING` 并记录 `PENDING_COMPENSATION`，不得伪标为智游宝已退票。
- 智游宝调用或补偿任务落库失败均不得阻断微信退款。
- 订单和售后退款最终结果以微信支付退款为准；微信退款成功后订单进入 `REFUNDED/PART_REFUNDED`。
- 微信退款失败或处理中时，订单继续保持 `REFUNDING`，不得因智游宝退票成功提前标记退款成功。

## 接口兼容性

- 接口路径、请求体和返回结构不变。
- BFF 不新增对 admin-config 的调用。
- 小程序和 APK 不需要升级。
- 智游宝失败时继续复用 `thirdpartyCompensationRequired`、`thirdpartyRefundWarning` 和 `warnings` 返回警告。

## 发布

- 仅需发布后端模块：`hellokitty-park-order-service`。
- `hellokitty-park-bff-service`、`hellokitty-park-admin-config-service`、小程序和 APK 均无代码变更。
- 不需要数据库迁移，复用现有 `park_order_thirdparty_compensation`。

## 验证

- `UnifiedOrderServiceTest`：63 个用例通过，0 失败、0 错误。
- `OrderThirdPartyCompensationServiceTest`：1 个用例通过，0 失败、0 错误。
- 覆盖智游宝已核销、补偿落库异常时仍调用微信退款并按微信成功更新订单终态。
- 覆盖智游宝失败时票履约写 `PROCESSING/PENDING_COMPENSATION`，不再误写 `REFUNDED`。
