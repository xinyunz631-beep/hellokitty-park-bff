# 迁移会员首次绑定补发新人礼（已撤销）

> 2026-07-14 已确认该规则不符合业务：迁移老会员不属于新会员，不应领取新人礼。当前正确行为见 [迁移老会员排除新人礼](2026-07-14-bff-legacy-member-skip-new-user-gift.md)。

## 背景

- 老会员数据正式迁移后，手机号已存在于 `LEGACY_` 会员档案。
- 用户第一次在小程序授权手机号时，会员服务会把临时微信档案自动合并到迁移会员，BFF 返回 `registeredNow=true`。
- BFF 之前对该分支只查询已有新人礼，不调用幂等触发接口，导致首次注册没有发券记录和券实例。

## 行为调整

| 端 | 方法 | 路径 | 调整 |
| --- | --- | --- | --- |
| 小程序 | POST | `/api/bff/auth/mini-program/phone/authorize` | 只要本次授权判定 `registeredNow=true`，包括自动绑定迁移会员，都触发新人礼发放 |
| 内部 | POST | `/api/promotion/runtime/mini-program/marketing/new-user-gift/trigger` | 继续按活动和会员幂等，重复授权不会重复发券 |

## 生产修复

- 会员 `LEGACY_LP00401884` 在首次绑定后无新人礼记录，根因与上述分支一致。
- 已通过现有幂等触发接口补发 5 张券，CRM 和 promotion 券资产均为可用状态。
- 新人礼记录 `newgift_record_ea2d9981136c4919a6a5671804be373a` 状态为 `success`，弹窗状态为 `pending`。

## 发布与验证

- 本记录描述的行为已撤销，不应继续发布或作为迁移验收依据。
- 定向测试：`MiniProgramAuthServiceTest#authorizePhoneShouldTriggerNewUserGiftWhenLegacyProfileIsAutoBound`。
- 前端无需修改路径、参数或响应结构。
