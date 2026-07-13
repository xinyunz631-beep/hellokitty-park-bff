# 管理端票务退款不再受智游宝退票失败阻断

- 日期：2026-07-11
- 影响端：后端管理平台、hkp-admin
- 变更类型：退款行为调整、响应字段新增、三方补偿记录
- 管理端接口：`PATCH /api/admin-config/orders/aftersales/{id}/audit`
- 内部接口：`POST /api/order/orders/{orderNo}/refunds`

## 背景

管理端审核票务退款时，订单服务原先先调用智游宝退票；智游宝返回失败或调用异常会直接中断整个事务，导致支付渠道退款没有发起，管理端只看到审核失败。

业务规则调整为：支付退款不依赖智游宝退票结果。智游宝失败必须保留错误和人工处理提示，但不得阻断微信或其它支付渠道退款。

## 后端行为

- 智游宝退票成功：继续原有支付退款、退券和订单状态处理。
- 智游宝退票失败或调用异常：
  - 写入 `park_order_thirdparty_compensation`，`vendor=ZHIYOUBAO`、`operation=zhiyoubao.returnTicket`、`compensation_status=PENDING`。
  - 写入订单事件 `ZHIYOUBAO_REFUND_COMPENSATION_REQUIRED`。
  - 继续调用支付退款，不再抛出智游宝业务错误阻断退款。
  - 支付退款成功后，订单退款仍完成；智游宝履约保持 `REFUNDING`，避免伪标为三方退票成功。
  - 退款记录保存智游宝错误文案，便于后续人工补退票。

## 管理端响应新增字段

当智游宝退票失败但支付退款继续时，`AftersaleRecord` 新增：

- `thirdpartyRefundStatus: "pendingCompensation"`
- `thirdpartyCompensationRequired: true`
- `thirdpartyRefundWarning: string`
- `warnings: string[]`

同时 `progress[]` 追加“智游宝退票待人工处理”。hkp-admin 审核成功后若收到警告字段，展示黄色警告提示，而不是只显示普通成功提示。

## 兼容性

- 接口路径、请求方法和审核入参不变。
- 非票务退款不受影响。
- 智游宝退票成功时不返回补偿警告，前端继续显示正常成功提示。

## 验证

- `UnifiedOrderServiceTest` 全类通过：50 个用例，0 失败、0 错误；新增覆盖智游宝返回 `code=6` 后仍调用支付退款、写补偿记录和返回警告。
- `OrderAdminRepositoryTest#auditAftersalePersistsZhiyoubaoWarningWhenPaymentRefundContinues` 定向通过，覆盖警告字段写入售后 payload 和进度。
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- hkp-admin `npm run typecheck` 被既有 `MarketingWorkspace` 两处 `pendingReview` 映射缺失阻断；本次修改文件未产生新增报错。

## 发布

- 后端模块：`hellokitty-park-order-service`、`hellokitty-park-admin-config-service`
- 前端：`hkp-admin`
- 不需要数据库迁移；复用现有 `park_order_thirdparty_compensation`。
