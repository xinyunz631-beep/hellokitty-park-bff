# 老会员手机号授权自动绑定

日期：2026-06-30

## 背景

小程序手机号授权时，若手机号已存在于老会员导入档案，`member-service` 原先会直接更新当前微信临时档案手机号，触发 `uk_crm_member_profile_active_phone` 唯一索引冲突，最终 BFF 返回 500。

## 变更

- `POST /api/member/crm/profile/save` 在更新手机号前先检查 active 手机号档案。
- 若手机号归属 `LEGACY_IMPORT` 或 `LEGACY:*` 老会员档案：
  - 自动释放当前微信临时档案身份并软删除该临时档案。
  - 将当前微信 `appId/externalUserId` 绑定到老会员档案。
  - 保留老会员 `memberNo`、积分、等级、余额等既有数据。
  - 补齐 `crm_legacy_member_bind` 和 `crm_member_stat` 兜底记录。
- 若手机号已被非老会员档案占用，返回 `CRM_MEMBER_PHONE_ALREADY_BOUND`，不再暴露数据库唯一索引异常。
- `MemberService.updateProfile` 增加事务，保证释放临时档案和绑定老会员档案原子提交。

## 验证

- 本地 `CrmMemberRepositoryTest#updateProfileShouldAutoBindLegacyProfileWhenPhoneAlreadyBelongsToLegacyMember` 覆盖老会员手机号自动绑定。
- 本地 `CrmMemberRepositoryTest` 通过。

## 待发布

- 后端：`hellokitty-park-member-service`
