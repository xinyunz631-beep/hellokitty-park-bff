# 小程序订单详情优惠券展示名补齐

日期：2026-06-27

## 影响范围

- 小程序 BFF：
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`
- 小程序订单详情、售后列表、售后进度优惠信息展示。

## 变更内容

订单详情在既有券号数组基础上，新增优惠券展示对象数组：

- `selectedCoupons[]`
- `appliedCoupons[]`
- `lockedCoupons[]`
- `releasedCoupons[]`
- `refundReturnedCoupons[]`

元素字段：

- `couponNo`
  - 券实例号，用于跳转券详情。
- `couponName`
  - 券名称。
- `displayName`
  - 页面展示文案；优先取促销快照 `appliedDiscounts.discountName`，兜底取券资产 `couponName`。

## 前端影响

- 小程序订单详情优惠信息不再直接展示 `selectedCouponNos/appliedCouponNos` 里的券号。
- 页面展示优先读取 `displayName || couponName || couponNo`。
- 点击优惠券仍使用 `couponNo` 跳转会员券详情。
- 旧字段 `selectedCouponNos/appliedCouponNos/lockedCouponNos/releasedCouponNos/refundReturnedCouponNos` 保留，兼容旧端和旧服务滚动发布。

## 兼容性

- 不新增接口路径。
- 不改请求参数。
- 不删除旧响应字段。
- 后端滚动发布期间，如果新对象数组缺失，小程序仍会兜底显示旧券号。

## 本地验证

- promotion 定向测试可覆盖 `appliedCoupons[].displayName`。
- BFF 定向测试新增对象透传断言；当前仓库存在无关 `AdminConfigClient` 测试编译缺失，BFF 全 testCompile 会被既有问题阻断。
- 待发布 `promotion,bff` 和小程序包后，用订单 `TKT202606271930251CBFD797` 回归优惠信息应显示 `门票订单券`，不再显示 `UATMEM13451896732A02`。
