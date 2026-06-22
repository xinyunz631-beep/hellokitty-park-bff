# 小程序订单详情补齐订单级优惠券事实读模型

日期：2026-06-22

## 影响范围

- 小程序 BFF：
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`

## 变更内容

### 订单详情补齐订单级券事实字段

订单详情在原有 `selectedCouponNos` 基础上，继续补齐以下字段：

- `appliedCouponNos`
  - 支付成功后真实生效的券号集合
- `lockedCouponNos`
  - 已锁定但尚未核销的券号集合
- `releasedCouponNos`
  - 因取消单、超时等已释放的券号集合
- `refundReturnedCouponNos`
  - 退款返还成功的券号集合
- `rejectedCoupons`
  - 本次交易未生效或退款返还未完成的券事实，元素字段为：
    - `couponNo`
    - `reason`
    - `unavailableReason`
    - `status`

### 后端读链路

- BFF 详情接口会在读取订单主模型后，再回读 promotion 侧的订单级券事实。
- 券事实来源拆成两段：
  - `promotion_snapshot`
    - 回读 `appliedCouponNos/lockedCouponNos/releasedCouponNos`
  - `promotion_refund_return_operation`
    - 回读 `refundReturnedCouponNos`
    - 并把 `pendingReview/notReturned` 组装进 `rejectedCoupons`

## 前端影响

- 订单详情、售后进度、券详情回查订单时，可以直接消费：
  - `appliedCouponNos`
  - `lockedCouponNos`
  - `releasedCouponNos`
  - `refundReturnedCouponNos`
  - `rejectedCoupons`
- 前端不需要再把：
  - 促销快照
  - 本地下单草稿
  - 售后页状态
  重新拼成订单级券事实。

## 鉴权和兼容性

- 接口路径、方法、外层响应结构不变。
- 仍为登录态 `GET` 接口：
  - 必须带 `Authorization: Bearer <accessToken>`
  - 不要求签名
- 这次是详情读模型补齐，不新增前端调用路径。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service,hellokitty-park-bff-service -am -Dtest=PromotionServiceTest,BffOrderControllerTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `git diff --check`

## UAT 发布验证

- 待本次 `bff,promotion` 发布后补：
  - 外部 health/status
  - 匿名鉴权返回
  - 登录态订单详情字段回读
