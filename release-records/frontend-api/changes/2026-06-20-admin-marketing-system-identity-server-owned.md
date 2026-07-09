# 2026-06-20 管理端营销系统身份字段收口

- 影响仓库：`hellokitty-park-admin-config-service`
- 关联前端：`hkp-admin@219c074 fix(admin): 收口券服务系统身份回写`
- 影响范围：管理端营销中心

## 变更摘要

后端把营销中心几类系统身份字段统一收口成服务端事实，不再接受前端在创建/编辑请求里回写这些编号：

- `POST/PUT /api/admin-config/marketing/campaigns`
  - 忽略 `campaignId/activityCode`
  - 新建活动时，`activityCode` 统一按服务端生成的 `campaignId` 回填
- `POST/PUT /api/admin-config/marketing/coupons`
  - 忽略 `couponTemplateId/couponCode`
- `POST /api/admin-config/marketing/coupon-batches`
  - 忽略 `batchId`
- `POST/PUT /api/admin-config/marketing/coupon-packages`
  - 忽略 `packageId/packageCode`
- `POST /api/admin-config/marketing/claim-activities`
  - 忽略 `activityId/activityCode`
  - 忽略 `giftItems[].giftId`
- `POST /api/admin-config/marketing/issue-tasks`
  - 忽略 `taskId`

## 前端影响

- `hkp-admin` 当前已在 service 层剥离这些系统身份字段，可以直接按最新 head 使用。
- 旧前端或手工请求继续伪传这些编号时，后端也会忽略，不再把客户端编号写成事实。
- 无新增路径，无新增鉴权规则。

## 本地验证

- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- `git diff --check`

## UAT 验证

- 已提交 `a118861 fix(admin-config): 收口营销系统身份字段回写`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 匿名 `GET /api/admin-config/marketing/campaigns?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 匿名 `POST /api/admin-config/marketing/claim-activities` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 匿名 `POST /api/admin-config/marketing/issue-tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
