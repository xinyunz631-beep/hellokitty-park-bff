# 管理端商城和订单中心契约闭合

## 变更摘要

- 商城商品列表补齐 `productType/businessScope/shelfStatus/healthFlag/channel/updatedStartAt/updatedEndAt` 查询条件。
- `ProductView/ProductUpsertRequest` 补齐 `businessScope/linkedBizId/linkedBizTitle/linkedBizRuleText/memberLevelCodes/pointsPrice/shelfStatus/healthFlags/fulfillmentMethods`，草稿态允许 `mainImageUrl` 为空，发布检查继续强校验主图。
- 新增商城商品 `PATCH /api/admin-config/mall/products/{id}/operation`，支持 `submitReview/publish/offline/archive/deleteDraft`；新增分类 `PATCH /api/admin-config/mall/categories/{id}/operation`，支持 `enable/disable/archive/deleteDraft`。
- 商品发布检查项新增 `severity/actionHint`，推荐池补齐 `placement` 查询和 `sourceRefType/sourceRefId/sourceRefIds/sourceRefLabel`，赠品规则补齐 `couponTemplateIds/issuedCount/lockedCount/remainingCount/unavailableReason`。
- 配送选项 `GET /api/admin-config/mall/delivery/options` 返回 `providerCode/providerName/billingRuleText/regionRuleText/enabled`。
- 订单备注 `POST /api/admin-config/orders/{id}/remark` 持久化 `admin_order_remark` 历史记录，支持 `visibility/tags/operator`。
- 订单中心新增 `cancel/manual-refund/coupons/payment-events` 四个详情操作或追溯接口。
- 新增数据库迁移 `V56__complete_admin_mall_order_contracts.sql`，补齐商城字段、推荐/赠品字段和订单备注历史表。

## 前端影响

- hkp-admin 商城中心可以直接提交和回显本轮新增字段，不需要继续在前端缓存或隐藏。
- 商品发布前端可先调用 `publish-check` 展示阻断项；也可直接调用 `operation=publish`，后端会在不满足条件时返回发布检查失败。
- 前端提交 `physical/pointsExchange/ticketLinked/hotelLinked/memberBenefit` 商品类型时，后端兼容映射到当前存储枚举；返回仍按后端标准枚举输出。
- 订单详情页可以展示后台备注历史、备注标签、实选券追溯和支付/退款事件；已支付订单取消仍应引导到售后退款，不要调用后台取消硬关单。
- 人工退款接口只创建待审核售后记录，不代表支付网关已退款成功；前端应按售后审核状态展示。

## 验证

- 待提交发布后补充本地编译、UAT 发布和接口验证结果。
