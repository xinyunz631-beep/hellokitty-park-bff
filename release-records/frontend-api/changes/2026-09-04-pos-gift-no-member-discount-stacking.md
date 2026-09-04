# POS 兑换券按原价全额兑换，不与会员折扣叠加

## 背景

城堡餐厅兑换券 POS 核销时 POS"抵扣券"显示 370（应 390）。根因：促销引擎先应用
`ACT_DINING_MEMBER_L1_95`（初级会员餐饮9.5折，390→370.5），POS 兑换券抵扣金额
取的是折后应付 370.5。旅拍券、新人礼兑换同理（9.8→9.8 折后）。

## 修复

`PromotionService.applyPosGiftRedemption`（仅 POS 渠道 + 单张 0 元 GIFT 定向券路径）：
兑换目标行按目录原价全额兑换，剔除该行其他优惠（会员折扣等）；跨行会员折扣保留
其余行份额。总应付不变（仍为 0），仅优惠构成变化：券抵扣=目录原价。
thirdparty `productPromoCode.amount`（POS 抵扣券金额）随之恢复为 390。

## 影响接口

- `POST /api/promotion/quote`（POS 渠道礼品兑换试算/确认快照）

## 验证

- `posZeroValueGiftCouponShouldRedeemOneTargetItemAtOriginalPrice` 更新为新口径：
  目标行 COUPON_GIFT 15900（原价），会员 9.8 折仅剩第 2 行 138
- PromotionServiceTest 43 项中 40 过，3 个失败为业务号前缀既有遗留（与本次无关）
- PosMobileApiServiceTest 41 项全过

## 2026-09-04 傍晚追加：退单/未选券试算同样不套会员折扣

门店退单预览仍显示会员价 370.5（未选券试算重新套用初级会员餐饮 9.5 折）。
POS 渠道下兑换商品（写死 20100073929、11406073736，及名下可用 0 元 GIFT
定向券命中的商品）一律按目录原价试算：会员级折扣候选剔除这些行，跨行
按剩余行金额占比折算。核销、退单预览、券卡金额统一为原价 390/298。
