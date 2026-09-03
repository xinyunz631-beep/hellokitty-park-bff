# 指定商品折扣券只折一件（单人门票5折券）

## 背景

`单人门票5折券`（5260818757605224，PERCENT 50%，ITEM 范围指向 10940 成人票）在
订单含多张命中票时按命中总额打折，买 2 张成人票 2 张都打了 5 折。业务口径：
"单人"= 仅一张门票享受折扣。

## 修复

`PromotionService.couponDiscountAmountCent`：PERCENT 折扣券指定商品
（ITEM/SKU 范围且 targetIds 非空）时，折扣基数从"命中行金额合计"改为
"命中行中最高单价 × 1"；未指定商品的全场类折扣券仍按命中总额计。
max_discount_cent 封顶逻辑不变。系统现有 PERCENT 券仅此一张，无连带影响。

## 影响接口

- `POST /api/promotion/quote`（小程序/BFF/POS 共用试算）
- 选择该券下单的应付金额（多张票时只折一张）

## 验证

- 新增 `percentCouponShouldDiscountOnlyOneUnitWhenBuyingMultipleTickets`
  （同票种×2：540 应付 405，只折一张 135）
- 新增 `percentCouponShouldPickHighestUnitPriceAcrossMatchedLines`
  （多行不同价：按最高单价一张计）
- 既有 PERCENT 用例（单张半折、封顶）不受影响
- 注：PromotionServiceTest 有 3 个与编号前缀相关的既有失败断言（业务号改数字
  编号遗留），与本次无关
