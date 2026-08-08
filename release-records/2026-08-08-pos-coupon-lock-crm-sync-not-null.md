# 2026-08-08 POS 满减券锁定失败修复

## 问题

- POS 使用满减券时试算成功，但确认交易返回“系统繁忙，请稍后重试”。
- 顾客侧支付已完成后，POS 未出小票，系统未生成 POS 订单，也未向深大落账。
- 生产异常定位为 promotion 锁券事务中的 CRM 券实例状态同步失败：
  `promotion_member_coupon.used_order_no` 在锁定阶段为 `NULL`，而
  `crm_member_coupon_instance.used_order_no` 为非空字段。

## 修复

- 同步 CRM 券实例时，将 promotion 的空 `lock_order_no`、`used_order_no`
  转换为空字符串，符合 CRM 表字段约束。
- 差异判断使用相同的空值口径，避免 `NULL` 与空字符串导致重复更新。
- 不修改 POS mobileapi 请求和响应字段。

## 影响与发布

- 仅需发布 `hellokitty-park-promotion-service`。
- 发布后重点回归 `/mobileapi/control/tryCalcOrder` 和
  `/mobileapi/control/confirmOrder` 的满减券交易。
- 失败账单不会自动补入系统；门店需依据实际支付流水人工核对并补单或退款。

## 验证

- 生产回滚事务复现到 PostgreSQL 非空约束错误，未留下测试数据。
- `PromotionMemberCouponMapperXmlTest` 覆盖订单号空值兼容 SQL。
