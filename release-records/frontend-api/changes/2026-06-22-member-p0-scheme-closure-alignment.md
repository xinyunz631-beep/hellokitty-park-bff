# 会员 P0 会员方案维度闭环补齐

## 基本信息

- 日期：2026-06-22
- 分支：uat
- 发布环境：UAT
- 影响端：后端管理平台、hkp-admin、小程序、hkp-mp
- 变更类型：查询过滤补齐 / 响应字段补齐 / 聚合接口新增 / 会员方案范围收口

## 变更摘要

本次补齐会员 P0 里仍缺的“会员方案维度闭环”。

- 管理端会员档案、等级、权益、成长值方案列表都补齐 `memberSchemeId` 过滤，不再只接受参数但不生效。
- 新增会员方案聚合配置接口，按方案返回关联等级、权益、成长值方案和门店字典。
- 小程序会员资料与会员中心补齐 `memberSchemeId/memberSchemeName/pointsBalance`。
- 小程序会员中心 `levels/benefits` 改为按当前会员方案范围收窄，不再继续返回全局等级和全局按 `levelCode` 查到的权益。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| `GET` | `/api/admin-config/members/profiles` | `memberSchemeId` 缺失 | 补齐 `memberSchemeId?` 并按真实会员方案过滤 | 会员档案列表、补录关联页可直接按方案过滤 |
| `GET` | `/api/admin-config/members/levels` | `memberSchemeId` 缺失 | 补齐 `memberSchemeId?`；`LevelRuleView` 补 `memberSchemeIds/memberSchemeNames` | 补录、资产调账、方案联动页可直接按方案拉等级 |
| `GET` | `/api/admin-config/members/benefits` | `memberSchemeId` 缺失 | 补齐 `memberSchemeId?`；`BenefitView` 补 `memberSchemeIds/memberSchemeNames` | 权益列表和发放页可直接按方案过滤 |
| `GET` | `/api/admin-config/members/growth-schemes` | `memberSchemeId` 缺失 | 补齐 `memberSchemeId?`，同时覆盖直属方案和 `growthPolicy.linkedGrowthSchemeId` 关联方案 | 成长值方案列表可直接按会员方案过滤 |
| `GET` | `/api/admin-config/members/schemes/{id}/configuration` | 无 | 新增聚合配置接口，返回 `{ scheme, levels, benefits, growthSchemes, joinStores, allStores }` | 前端如需一次性拉全方案元数据可直接使用 |
| `GET` | `/api/bff/crm/profile` | 无 `memberSchemeId/memberSchemeName/pointsBalance` | 补齐这 3 个字段 | 小程序会员页不再只能依赖旧全局等级资料 |
| `GET` | `/api/bff/crm/center` | `profile` 缺方案字段；`levels/benefits` 为全局范围 | `profile` 补方案字段；`levels/benefits` 改为按当前会员方案范围收窄 | 会员中心等级、权益展示与当前方案一致 |

## 请求变化

- 新增 query：
  - `/api/admin-config/members/profiles`：`memberSchemeId?`
  - `/api/admin-config/members/levels`：`memberSchemeId?`
  - `/api/admin-config/members/benefits`：`memberSchemeId?`
  - `/api/admin-config/members/growth-schemes`：`memberSchemeId?`
- 新增 path：
  - `/api/admin-config/members/schemes/{id}/configuration`

## 响应变化

- `/api/admin-config/members/levels`
  - 新增：`memberSchemeIds[]`、`memberSchemeNames[]`
- `/api/admin-config/members/benefits`
  - 新增：`memberSchemeIds[]`、`memberSchemeNames[]`
- `/api/bff/crm/profile`
  - 新增：`memberSchemeId`、`memberSchemeName`、`pointsBalance`
- `/api/bff/crm/center`
  - `profile` 新增：`memberSchemeId`、`memberSchemeName`、`pointsBalance`
  - `levels`、`benefits` 数据集改为当前会员方案范围

## 前端注意

- 管理端如果已经按 `memberSchemeId` 透传查询参数，本次后端会开始真实过滤，不要再把旧的全量结果当正确行为。
- 会员方案聚合配置接口目前返回 `joinStores/allStores` 两组门店字典；门店本身仍沿用既有真实数据来源，不伪造额外方案绑定关系。
- 小程序如果已经接了成长值真实接口，但 `profile/center` 还没消费方案字段，本次变更保持向后兼容，不会破坏旧字段。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-member-service,hellokitty-park-bff-service,hellokitty-park-common -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-member-service,hellokitty-park-bff-service,hellokitty-park-common -am -Dtest=MemberAdminRepositoryTest,CrmMemberRepositoryTest,BffCrmViewsTest -Dsurefire.failIfNoSpecifiedTests=false test`

## 发布记录

- 待随本次 `admin-config,member,bff` 发布到 UAT 后回填外网验证结果和 traceId。
