# 管理端会员档案枚举显示名后端补齐

日期：2026-07-01

影响端：后端管理平台、hkp-admin

## 背景

会员池列表的“会员标签”列直接展示 `memberTags`，生产库中老会员导入数据同时存在：

- `crm_member_profile.source_channel = legacyImport`
- `crm_member_profile.member_tags = ["legacyImport"]`

来源渠道列已有前端兜底映射，但会员标签列会把 `legacyImport` 原样展示出来。

## 后端变更

- `GET /api/admin-config/members/profiles` 和 `GET /api/admin-config/members/profiles/{memberNo}` 返回的会员档案补齐后端显示名字段：
  - `memberTypeDisplay`
  - `platformDisplay`
  - `genderDisplay`
  - `sourceChannelDisplay`
  - `statusDisplay`
- 会员档案响应中的 `memberTags[]` 对已知系统枚举做显示名转换：
  - `legacyImport` -> `老会员导入`
  - `groupImport` -> `批量导入`
  - `offlineManual` -> `线下手工补录`
  - `miniProgram` -> `小程序`
  - `corporate` -> `企业客户`
  - `merchantService` -> `商户服务`
- 数据库存储和查询过滤仍保留原始枚举值，不改变导入、筛选和内部判断语义。

## 前端影响

- 前端无需改路径、请求参数或筛选参数。
- hkp-admin 现有会员池列表继续渲染 `memberTags` 即可显示中文标签。
- 已使用 `sourceChannelDisplay/statusDisplay` 的位置会优先拿到后端显示名，前端兜底映射仍可保留做兼容。

## 验证

- 生产只读查询确认：
  - `source_channel` 当前存在 `legacyImport/miniProgram/offlineManual/corporate/groupImport`。
  - `member_tags` 当前存在 `legacyImport` 491352 条，以及少量中文业务标签。
- 本地 `admin-config -am -Dmaven.test.skip=true compile` 通过。
- 新增 `MemberAdminRepositoryTest#findProfilesShouldExposeBackendDisplayLabelsForMemberEnums` 覆盖 `legacyImport` 来源渠道和会员标签显示名；当前项目既有无关 testCompile 缺失类问题会阻断单测执行。

## 待发布

- 需要发布 `admin-config`。
