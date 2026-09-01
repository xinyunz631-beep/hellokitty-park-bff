# 订单列表查券去掉不存在的 deleted

日期：2026-09-01

## 背景

套餐订单列表会查 `promotion_member_coupon` 展示餐饮/旅拍券状态。SQL 误带 `deleted = FALSE`，该表没有 `deleted` 字段，发布后 `/api/order/orders` 500。

## 变更

- `findCouponStatuses` 只按 `coupon_no` 查状态。

## 前端影响

- 无新字段。套餐订单列表恢复可打开。

## 验证

- `OrderLifecycleMapperXmlTest`
