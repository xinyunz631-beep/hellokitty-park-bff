# 2026-06-27 管理端售后审核年卡退款入口区分

## 背景

- 小程序侧年卡类订单不允许用户自行在线退款，需要继续返回 `ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED`。
- 管理后台售后审核属于后台运营入口，应允许客服/运营处理年卡订单退款。
- 此前订单服务在统一退款链路里不区分入口，导致管理端售后审核也被年卡禁退规则拦截。
- 同时 admin-config 通过 Feign 调订单服务时，下游业务 400 可能被兜底成 `/api/admin-config/orders/aftersales/{id}/audit failed`，前端看不到真实原因。

## 后端变更

- `hellokitty-park-order-service`
  - `POST /api/order/orders/{orderNo}/refunds` 新增可选 query：`operatorType`、`operatorId`。
  - 未传 `operatorType` 时默认 `USER`，小程序/BFF 现有调用不变。
  - `operatorType=ADMIN` 时放行年卡类订单退款；`USER/SYSTEM` 仍按原规则拦截年卡类退款。
- `hellokitty-park-admin-config-service`
  - 管理端售后审核触发订单退款时传 `operatorType=ADMIN`，`operatorId` 使用当前审核操作人。
  - 捕获订单服务 Feign 业务 400，返回 `ADMIN_ORDER_REFUND_FAILED` 并透传下游 `message/code`。

## 前端影响

- 后台管理平台和小程序均无新增外部路径、字段或请求参数。
- 小程序年卡退款仍然禁止。
- 管理端售后审核可处理年卡订单退款，失败时会展示更具体的业务文案。

## 验证

- 只读查询 UAT 问题单：售后单仍为 `pendingReview`，已支付未退款，订单明细包含年卡资产类商品。
- 订单服务定向用例：
  - `UnifiedOrderServiceTest#refundShouldRejectAnnualCardForUserRefund`
  - `UnifiedOrderServiceTest#refundShouldAllowAnnualCardForAdminRefund`
- 待发布 `admin-config,order` 后，用问题单在管理端重试审核通过，确认订单进入退款链路；小程序同类年卡退款仍返回 `ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED`。
