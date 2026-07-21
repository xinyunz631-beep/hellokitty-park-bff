# combo 取消必填校验、出票不再按人数放大，暑期套票切换官网 PFT 编码

## 基本信息

- 日期：2026-07-21
- 影响端：后端管理平台、hkp-admin、小程序、hkp-mp
- 变更类型：校验放宽 / 出票数量收口 / 商品编码切换

## 变更摘要

1. `productType=combo` 保存时不再强制 `packagePersonCount` / `packageComposition` / `dayMode`；`dayMode` 有值时仍只允许 `sameDay|doubleDay`。
2. 智游宝出票 `quantity` 等于购买份数，不再 `× packagePersonCount`。
3. 暑期四张套票智游宝编码切换：
   - 家庭（当日/2日）→ `PFT202605201166740`
   - 亲子（当日/2日）→ `PFT202511271135969`

## 发布

- 模块：`admin-config`（含 V111）、`order`
- 定向：`upsertProductShouldAcceptComboWithoutPackagePersonCount`、`handlePaymentPaidShouldKeepPurchaseQuantityForComboWithoutPersonAmplify`
