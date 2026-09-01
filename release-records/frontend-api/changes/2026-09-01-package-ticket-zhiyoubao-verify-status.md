# 套餐门票子项跟随智游宝核销显示入园进度

日期：2026-09-01

## 背景

智游宝闸机核销只回写 `park_order_fulfillment` 和票码实例，订单列表能变成「部分核销」，但 `park_package_fulfillment` 门票子项仍是 `UNUSED`。控制台详情继续显示「待入园」，看不出 2 大 1 小里哪张已入园。本地快速通核销会回写套餐子项，智游宝回调原先没有这条链路。

## 变更

- 智游宝核销/退票回调按票码实例回写套餐 `ZHIYOUBAO` 子项：部分核销 `PARTIAL`，全部核销 `USED`。
- 核销回调同时把命中的 `shortLinkCodes.items[].checkStatus` 写成 `checked`。小程序入园凭证左右滑读这组状态，不再一直「未核销」。
- 详情展示时，履约已是 `FULFILLED` 即使短链仍是 `un_check` 也按已核销返回。
- 控制台订单详情对套餐门票子项，即使履约行还是 `UNUSED`，也按智游宝票码已核销张数展示。
- 部分入园时 `status=PARTIAL`，`statusText=已入园 x/y张`。

## 前端影响

- 路径和字段名不变：`GET /api/admin-config/orders/{id}` 的 `packageItems[].status` / `statusText`。
- 套餐门票已有部分票码入园时，不要再按 `UNUSED` + 「待入园」展示。
- `quantity` 仍是套餐子项份数（家庭门票=1），入园进度看 `statusText` 的张数，不要用 `usedQuantity/quantity` 当票码进度。

## 验证

- `UnifiedOrderServiceTest#zhiyoubaoVerifyCallbackShouldMarkPackageTicketItemPartialWhenSomeCodesUsed`
- `UnifiedOrderServiceTest#detailShouldShowUsedWhenFulfillmentFulfilledButShortLinkStillUnchecked`
- `OrderAdminRepositoryTest#packageTicketItemShouldFollowZhiyoubaoUsageWhenPackageRowStillUnused`
