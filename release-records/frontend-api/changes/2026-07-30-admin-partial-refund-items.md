# 管理端部分退：选品+数量并按行退智游宝

- 日期：2026-07-30
- 影响端：后端管理平台、hkp-admin、小程序（兼容现有逻辑，无需改码）
- 变更类型：字段新增 / 行为扩展
- 接口：
  - `POST /api/admin-config/orders/{id}/manual-refund`
  - `PATCH /api/admin-config/orders/aftersales/{id}/audit`
  - `POST /api/order/orders/{orderNo}/refund-applications`
  - `POST /api/order/orders/{orderNo}/refunds`
  - `GET /api/admin-config/orders/{id}`（`items[]` 增补字段）
  - `GET /api/bff/orders/{orderNo}`（`ticketVouchers[]` 部分退分流）

## 行为变化

1. 人工退款申请可传 `refundItems: [{ lineNo, quantity }]`；票务单提交时按所选行/数量向智游宝发起退票。
2. 订单详情 `items[]` 新增 `lineNo/refundedQuantity/refundableQuantity`，供管理端勾选。
3. 审核通过后仅关闭所选履约/快速通实例；未退行保持可核销。
4. `PART_REFUNDED` 详情：仅已退履约 `ticketStatus=REFUNDED` 灰显；未退履约保持原状态与码图（兼容小程序现有灰显逻辑）。
5. 未传 `refundItems` 时整单路径保持不变（小程序整单申请不受影响）。

## 前端影响

- hkp-admin：人工退款弹窗需勾选商品与数量；金额可按选择自动建议。
- hkp-mp：**无需修改**。

## 发布

- `common`（随构建）、`order`、`admin-config`、`hkp-admin`
- 无数据库迁移

## 验证

- `detailShouldOnlyDisableRefundedVoucherWhenPartRefundedMixedOrder`
- 既有混合单退款灰显用例继续通过
