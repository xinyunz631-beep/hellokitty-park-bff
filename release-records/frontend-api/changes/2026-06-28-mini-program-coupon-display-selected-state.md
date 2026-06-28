# 小程序券展示和已选状态前端改造要求

日期：2026-06-28

## 影响范围

- 小程序、hkp-mp。
- 涉及接口：
  - `GET /api/bff/promotion/coupons/available`
  - `POST /api/bff/promotion/quote`
  - `POST /api/bff/orders/confirm`
  - `POST /api/bff/orders`
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`

## 后端现状

- 后端已在订单详情补齐优惠券展示对象数组：
  - `selectedCoupons[]`
  - `appliedCoupons[]`
  - `lockedCoupons[]`
  - `releasedCoupons[]`
  - `refundReturnedCoupons[]`
- 元素字段：
  - `couponNo`：券实例号，只用于提交、跳转和排查。
  - `couponName`：券名称。
  - `displayName`：页面展示文案，优先级最高。
- `PromotionCouponView` 已包含：
  - `couponNo`
  - `couponName`
  - `selected`
  - `available`
  - `unavailableReason`
- 统一确认单/下单仍通过 `selectedCouponNos` 提交用户选中的券号。

## 前端必须调整

### 订单详情优惠信息

- 不允许继续把 `selectedCouponNos/appliedCouponNos/refundReturnedCouponNos` 直接作为页面文案展示。
- 页面展示必须优先读取对象数组：
  - 下单选择：`selectedCoupons[]`
  - 实际使用：`appliedCoupons[]`
  - 退款返还：`refundReturnedCoupons[]`
  - 锁定中：`lockedCoupons[]`
  - 已释放：`releasedCoupons[]`
- 展示文案优先级：
  - `displayName || couponName || couponNo`
- 点击券详情、复制券号、提交订单仍使用 `couponNo`，不能使用 `displayName`。
- 旧券号数组只作为兼容兜底，不能作为新版本首选展示字段。

### 领券/用券列表已选状态

- 用户点击选择某张券后，前端必须立即把本地选中集合更新为该券 `couponNo`。
- 券卡片按钮文案和样式必须根据当前选中集合渲染：
  - 当前券 `couponNo` 在 `selectedCouponNos` 中：展示 `已选`。
  - 不在 `selectedCouponNos` 中且 `available=true`：展示可选择态，例如 `使用`、`选择`。
  - `available=false`：展示不可用态，并显示 `unavailableReason`。
- 调用 `POST /api/bff/promotion/quote`、`POST /api/bff/orders/confirm`、`POST /api/bff/orders` 时，必须把当前选中集合放入 `selectedCouponNos`。
- `POST /api/bff/promotion/quote` 返回的 `availableCoupons[].selected=true` 可用于服务端回显校验；前端收到响应后应以响应里的 `selected=true` 同步 UI。
- `GET /api/bff/promotion/coupons/available` 是可用券查询接口，不接收 `selectedCouponNos`；前端不能因为该接口返回 `selected=false` 或缺少选中态就清空本地已选状态。

## 鉴权和签名

- `GET /api/bff/promotion/coupons/available`：登录态 `GET`，只需要 `Authorization: Bearer <accessToken>`，不需要签名。
- `POST /api/bff/promotion/quote`、`POST /api/bff/orders/confirm`、`POST /api/bff/orders`：登录+签名，必须带 `Authorization`、`X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。
- `GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`：登录态 `GET`，只需要 `Authorization`，不需要签名。

## 验收标准

- 订单 `TKT202606271930251CBFD797` 的优惠信息应展示中文券名，例如 `门票订单券`，不再展示 `UATMEM13451896732A02`。
- 用户在确认单或下单页选择券后，当前券按钮立即显示 `已选`。
- 已选券进入确认单/下单请求的 `selectedCouponNos`，刷新 quote/confirm 后仍保持已选状态。
- 不可用券不得显示 `已选`，应展示不可用原因。

## 发布说明

- 本记录仅补充前端改造要求，不新增后端接口路径。
- 后端字段已由 `promotion,bff` 提供；前端需要发布小程序包才能看到展示变化。
