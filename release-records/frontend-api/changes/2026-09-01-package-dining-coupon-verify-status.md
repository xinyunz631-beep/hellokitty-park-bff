# 套餐餐饮券 POS 核销后回写已使用

日期：2026-09-01

## 背景

城堡餐厅 POS 核销家庭套餐兑换券后，促销券表已是 `USED`，但 `park_package_fulfillment` 餐饮子项仍是 `UNUSED`。小程序套餐项详情继续显示「待使用 / 未核销」。POS 成交同步只落线下收银单，原先不回写套餐发券子项。

## 变更

- POS 销售同步按已选券号回写套餐 `MEMBER_COUPON` 子项为 `USED`；POS 台账已存在时也补回写。
- 套餐详情展示时，券状态已是 `USED` 即使履约行还是 `UNUSED` 也按已使用返回。
- 餐饮/会员券子项详情补 `ticketVouchers[]`，核销后 `ticketStatus=USED`、`usedNum=1`。

## 前端影响

- 路径和字段名不变：`GET /api/bff/orders/{orderNo}/package-items/{itemNo}` 的 `status` / `statusText` / `ticketVouchers`。
- 餐饮券已在 POS 核销后，不要再按 `UNUSED` + 「待使用 / 未核销」展示。
- 核销凭证读 `ticketVouchers[0].ticketStatus` / `usedNum`，或直接读子项 `status=USED`。

## 验证

- `UnifiedOrderServiceTest#recordOfflinePosSaleShouldMarkPackageDiningCouponUsedEvenWhenPosOrderExists`
- `PackageOrderFulfillmentServiceTest#diningItemShouldShowUsedWhenCouponAlreadyUsedButFulfillmentStillUnused`
