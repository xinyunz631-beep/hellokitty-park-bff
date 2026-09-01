# 餐饮兑换券按小礼物目录价传深大

日期：2026-09-01

## 背景

城堡餐厅家庭套餐兑换券与新人礼-小礼物一样是 0 元 GIFT。小礼物目标商品 `10816033345` 目录价 10 元，POS 结账 0，深大按原价 10 元记账。餐饮目标商品 `20100073929` 目录价被写成 0，试算/上传只能吃 POS 行价，深大对不上。

## 变更

- `20100073929` 目录价改为 390 元，对齐套餐餐饮结算价。
- POS 礼品兑换试算和深大正单优先用我们维护的目录价，不改 POS 入参。

## 前端影响

- 无新字段。POS 选兑换券后应收仍是 0。
- 深大正单 `sellprice/PaySum` 按目录价 390，不再因商品主档 0 元对不上。

## 验证

- `PosMobileApiServiceTest#confirmOrderShouldUploadDiningGiftUsingCatalogPriceLikePostcard`
