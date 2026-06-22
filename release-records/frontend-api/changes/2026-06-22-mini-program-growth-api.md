# 小程序成长值真实接口补齐

## 基本信息

- 日期：2026-06-22
- 分支：uat
- 提交：以本次 uat 提交为准
- 发布环境：未发布
- 影响端：小程序
- 变更类型：新增

## 变更摘要

为小程序成长值首页和明细页补齐真实 BFF 接口，复用会员档案、等级规则和成长值流水，不再只依赖本地 mock。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| `GET` | `/api/bff/crm/growth` | 无真实接口 | 新增成长值聚合接口，返回 `backgroundImageSrc/avatarImageSrc/member/levels/levelRuleIntro/growthRuleSections/growthRecords` | 将 `member-growth.ts` 从本地 mock 切到该接口 |
| `GET` | `/api/bff/crm/growth/records` | 无真实接口 | 新增成长值流水接口，返回真实 `growthRecords` 列表 | 明细页如需单独拉流水，可直接调用 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：登录态 `GET`，需要 `Authorization: Bearer <accessToken>`

## 响应变化

- 新增字段：
  - `/api/bff/crm/growth`：`backgroundImageSrc`、`avatarImageSrc`、`member`、`levels`、`levelRuleIntro`、`growthRuleSections`、`growthRecords`
  - `/api/bff/crm/growth/records`：`growthRecords[].id/title/value/time`
- 删除字段：无
- 业务码/错误码：沿用 BFF 通用响应；下游不可用时返回 `CRM_MEMBER_GROWTH_UNAVAILABLE` 或 `CRM_MEMBER_GROWTH_RECORD_UNAVAILABLE`
- 数据行为：
  - `member.growthValue`、当前等级和等级阶梯复用 `crm_member_profile` 与 `crm_member_level_rule`
  - `growthRecords` 复用 `admin_member_growth_record.growth_value` 非 0 记录，按 `occurred_at DESC, id DESC` 倒序
  - `levelRuleIntro` 为最薄后端解释口径：固定升级说明 + 基于当前成长值和下一等级门槛的差值说明
  - `growthRuleSections` 来源于 `crm_member_level_rule`，按等级输出“门槛说明 + level description”；当前没有单独规则文案配置表

## 前端改造

- 是否需要改造：需要
- 改造点：将 `pkg-member/services/member-growth.ts` 从 `resolveMockData(...)` 切到 BFF 新接口
- 兼容策略：后端新增接口，不影响现有 `/api/bff/crm/profile` 与 `/api/bff/crm/center`

## 验证记录

- 环境：本地
- 请求：
  - `mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service,hellokitty-park-member-service -am compile`
  - `mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-bff-service -am -Dtest=BffCrmViewsTest test`
  - `mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-member-service -am -Dtest=CrmMemberRepositoryTest test`
- 结果：编译通过；两组定向测试通过。首次未加 `-Dsurefire.failIfNoSpecifiedTests=false` 时，上游 `hellokitty-park-common` 因无匹配测试名触发 surefire 基线失败，重跑后通过。
- 备注：本次仅完成代码、测试和 push，不做部署
