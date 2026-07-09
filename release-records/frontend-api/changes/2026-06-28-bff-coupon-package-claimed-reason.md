# 小程序券包已领取文案后端返回

- 日期：2026-06-28
- 影响端：小程序、hkp-mp
- 类型：响应文案修复/无新增路径
- 涉及接口：`/api/bff/member/coupon-packages`
- 后端模块：`promotion`

## 变更说明

小程序领券中心读取 `/api/bff/member/coupon-packages` 时，当前用户已达到单用户限领次数的券包不再返回 `reason=已达到领取上限`，统一返回 `reason=已领取`。

该变更同时作用于：

- `claimablePackages[].reason`
- `claimablePackages[].coupons[].reason`

`claimable=false`、库存不足等其他状态逻辑保持不变。

## 验证

- `PromotionServiceTest#couponPackagesShouldShowClaimedWhenUserLimitReached`
- `PromotionServiceTest`
- `hellokitty-park-promotion-service -am compile`

