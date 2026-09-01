# 老会员绑定手机号已是当前会员改为成功

日期：2026-09-01

## 背景

生产 `POST /api/bff/crm/legacy-bind` 在微信手机号已属于当前登录会员时，member 返回 `CRM_LEGACY_BIND_CURRENT_MEMBER/手机号一致,无需绑定`。BFF 未解开 Feign 包装异常，对外打成 HTTP 500，小程序展示 `/api/bff/crm/legacy-bind failed`。

## 变更

- 手机号命中当前登录会员时，`/api/member/crm/legacy-bind` 与 `/api/bff/crm/legacy-bind` 改为成功：
  - `success=true`
  - `bound=true`
  - `message=已绑定当前会员`
  - 不写 `crm_legacy_member_bind`
- 不再返回 `CRM_LEGACY_BIND_CURRENT_MEMBER`。
- BFF 解开 Feign 包装异常，其它绑定业务错误（如 `CRM_LEGACY_MEMBER_NOT_FOUND/未查询到会员信息`）原样回传，不再变成 HTTP 500。

## 前端影响

- 路径、请求 `{code}`、成功字段不变。
- 微信手机号已是当前会员时按绑定成功处理，可提示成功并返回，不要再按 `CRM_LEGACY_BIND_CURRENT_MEMBER` 报错。
- 查不到会员手机号仍返回 `CRM_LEGACY_MEMBER_NOT_FOUND`，不要进入绑定成功态。

## 验证

- `CrmMemberRepositoryTest#bindLegacyMemberShouldSucceedWhenPhoneAlreadyBelongsToCurrentMember`
- `BffCrmControllerTest` 覆盖微信换号成功、包装 Feign 业务错误回传、非 Feign 运行时异常原样抛出
