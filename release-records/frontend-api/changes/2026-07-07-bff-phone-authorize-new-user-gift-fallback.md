# 小程序手机号授权新人礼兜底

## 背景

- 生产 `POST /api/bff/auth/mini-program/phone/authorize` 在老会员退出后重新登录场景中，会员绑定已经成功，但后置新人礼触发使用了被合并的临时会员号，promotion 返回 `ADMIN_MARKETING_MEMBER_NOT_FOUND`，BFF 最终返回 `INTERNAL_ERROR`。
- 同一用户二次授权成功，证明第一次请求已经提交了会员绑定副作用，只是授权响应被新人礼失败打成 500。

## 涉及接口

| 端 | 方法 | 路径 | 变化 |
| --- | --- | --- | --- |
| 小程序 | POST | `/api/bff/auth/mini-program/phone/authorize` | 授权主流程成功后，新人礼查询/触发失败不再导致接口 500；`newUserGift` 降级为 `null` |
| 内部 | POST | `/api/member/crm/profile/save` | 会员合并后按目标会员号回查有效档案，避免返回已 `MERGED/deleted` 的临时会员 |

## 前端影响

- 前端入参、响应结构不变。
- `success=true` 且 `newUserGift=null` 表示手机号授权成功但当前无可展示新人礼，前端按既有无礼包口径处理。
- 老会员自动绑定不会因为新人礼后置异常卡住登录。

## 发布与验证

- 待发布模块：`member-service`、`bff-service`。
- 本地验证：
  - `MiniProgramAuthServiceTest#authorizePhoneShouldSucceedWhenNewUserGiftTriggerFails`
  - `CrmMemberRepositoryTest#updateProfileShouldReturnLegacyProfileWhenTemporaryIdentityCacheIsStale`
  - `CrmMemberRepositoryTest`
  - `MiniProgramAuthServiceTest`
