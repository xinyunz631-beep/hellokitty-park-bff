# 2026-07-03 小程序会员券资产按当前会员隔离

## 背景

- 小程序同一个微信 `openId` 可以授权不同手机号并切换到不同 `memberNo`。
- 修复前，会员资料已能切换到新 `memberNo`，但营销券资产兼容表仍按 `openId` 查询，导致 134 和 153 两个会员看到相同券资产。
- 授权新手机号切换到新会员时，BFF 只按“授权前是否已有手机号”判断是否触发新人礼，导致 153 新会员不会触发 5 张新人券发放。

## 行为调整

- 前端接口、请求字段和响应结构不变。
- `/api/bff/auth/mini-program/phone/authorize` 在授权手机号导致 `memberNo` 切换时，会按切换后的 `memberNo` 触发新人礼；营销服务按活动和 `memberNo` 幂等，已领取会员不会重复发。
- 营销服务查询会员券资产、可用券和领券次数时，会把 `promotion_member_coupon.user_id=openId` 再限定到当前 `openId` 绑定的 CRM `memberNo`，避免同一 `openId` 下不同手机号会员串券。

## 影响模块

- `hellokitty-park-bff-service`
- `hellokitty-park-promotion-service`

## 验证

- `MiniProgramAuthServiceTest#authorizePhoneShouldTriggerNewUserGiftWhenAuthorizedPhoneSwitchesMember`
- `PromotionMemberCouponMapperXmlTest#memberCouponQueriesShouldFenceCrmAssetsToCurrentOpenIdMember`
- `~/.local/bin/mvn -pl hellokitty-park-bff-service test`
- `~/.local/bin/mvn -pl hellokitty-park-promotion-service test`
