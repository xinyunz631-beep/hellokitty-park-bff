# 2026-07-03 小程序手机号授权会员身份切换

## 背景

- 小程序同一个微信 `openId` 可通过平台手机号授权切换到不同手机号。
- 修复前，member-service 在 `/api/bff/auth/mini-program/phone/authorize` 后续保存资料时，会按当前 `openId` 命中的会员档案直接覆盖 `phone`。
- 结果是切换手机号后仍保留原 `memberNo`，优惠券、K 币、订单数量等会员资产看起来相同。

## 行为调整

- 前端接口、请求字段和响应结构不变。
- 当前 `openId` 已绑定手机号 A，再授权手机号 B 时：
  - 不再把手机号 B 覆盖到手机号 A 的会员档案。
  - 先释放当前 `openId` 与手机号 A 会员档案的绑定，保留手机号 A 会员档案和资产。
  - 若手机号 B 已有会员档案，则把当前 `openId` 挂到手机号 B 的会员档案。
  - 若手机号 B 没有会员档案，则新建手机号 B 的会员档案，再挂当前 `openId`。
- `/api/bff/auth/member/status`、会员中心、会员券、K 币等仍由 BFF token 推导当前会员，不接收前端传 `memberNo/openId/phone`。

## 影响模块

- `hellokitty-park-member-service`

## 验证

- `CrmMemberRepositoryTest#updateProfileShouldSwitchToNewMemberWhenAuthorizedPhoneChanges`
- `CrmMemberRepositoryTest`
