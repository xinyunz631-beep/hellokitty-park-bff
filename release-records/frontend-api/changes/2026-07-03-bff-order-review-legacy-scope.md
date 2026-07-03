# 2026-07-03 小程序历史导入订单评价草稿兼容

- 影响范围：小程序、hkp-mp
- 变更类型：行为修复 / 无新增路径
- 影响接口：`GET /api/bff/orders/reviews/draft`、`POST /api/bff/orders/reviews`

## 背景

历史迁移订单的 `park_order.user_id` 是老会员号，不是当前小程序 `openId`。小程序订单详情已按会员手机号合并展示 `LEGACY_IMPORT` 历史订单，但评价草稿接口仍按 `orderNo + openId` 调订单详情，导致历史商城订单进入“评价晒单”时返回失败。

## 本次处理

- 评价草稿和评价提交加载订单时改用订单服务的范围详情查询：
  - 当前会员订单；
  - 同 `openId` 非会员订单；
  - `LEGACY_IMPORT + legacyImported=true + contact_phone=当前会员手机号` 历史迁移订单。
- 未拿到会员资料时继续退化为同 `openId` 非会员订单范围，不扩大可见性。
- hkp-mp 订单详情支付方式/渠道展示补充历史导入中文映射：
  - `OFFLINE` -> `线下支付`；
  - `OFFLINE_LEGACY_IMPORT` -> `老系统导入`。

## 前端影响

- 入口和参数不变。
- 历史商城订单可以正常打开评价草稿页；提交评价仍需要当前登录态有会员资料。
- 订单详情不再把历史导入枚举原样展示给用户。

## 验证

- `mvn -pl hellokitty-park-bff-service -Dtest=BffOrderReviewServiceTest test`
- hkp-mp:
  - `npm run typecheck`
  - `npm run build:weapp:local`
