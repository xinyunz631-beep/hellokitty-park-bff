# 管理端会员发券补小程序身份前置校验

## 背景

- 当前后台会员发券和券包赠送会先写 `crm_member_coupon_instance`，再尝试把同一 `couponNo` 同步到 `promotion_member_coupon`。
- 但同步 promotion 券资产依赖会员档案里的 `externalUserId`；此前如果会员没绑定小程序身份，后端会静默跳过 promotion 同源写入，管理端看起来发券成功，小程序 `member/coupons` 和 `available` 却完全不可见。
- 同步执行的发券任务也有同样问题：命中这类会员时，之前仍可能继续生成 CRM 券实例，形成“后台有券、小程序没券”的假成功。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` | 会员未绑定小程序身份时，可能仍写 CRM 券实例并返回成功 | 直接返回 `ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED`，不再写 CRM 券实例 | 发券前先保证目标会员已完成小程序身份绑定；命中该业务码时提示先绑定 |
| POST | `/api/admin-config/marketing/coupon-packages/{id}/grant` | 同上 | 同上 | 券包赠送同样要先保证目标会员已绑定小程序身份 |
| PATCH | `/api/admin-config/marketing/issue-tasks/{id}/operation` | 同步小批量执行时，命中未绑定会员可能仍假成功 | 收件人记为 `FAILED`，失败原因稳定为“目标会员未绑定小程序身份，不能同步小程序券资产” | 前端任务详情/失败导出按真实失败原因展示，不再把这类收件人当成功 |

## 后端实现

- `MarketingAdminRepository`
  - 新增 `requirePromotionBindableMember(...)`。
  - `grantMemberCouponAsset(...)`、`grantPackage(...)` 在创建任务前就校验 `member.externalUserId`。
  - `issueCouponInstances(...)` 在同步执行发券时，命中未绑定会员不再写 `crm_member_coupon_instance`，而是直接写失败收件人和失败流水。
- `grantPackage(...)` 同步修正任务结果：
  - 不再固定写 `completed/COMPLETED`
  - 有失败时会返回 `partiallyCompleted/PARTIALLY_COMPLETED`

## 前端影响

- 这是管理端营销发券行为修复，没有新增路径。
- `hkp-admin` 需要把 `ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED` 视为稳定业务态，而不是“后端异常”。
- 小程序路径没有新增字段，但这个改动会阻止继续生成“后台成功、小程序不可见”的新脏券资产。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- `git diff --check`
- 运行时代码提交：`bcee91a fix(admin-config): 收紧会员发券小程序身份校验`
- 已推送：`origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- UAT 直连健康检查：`GET http://47.99.149.184:8086/actuator/health -> 200 {"status":"UP"}`
- UAT 匿名保护路由探针：
  - `GET http://47.99.149.184:8086/status -> 401 ADMIN_AUTH_TOKEN_MISSING`
  - `GET https://hellokitty-uat.yoursite.xin/api/admin-config/marketing/coupon-packages?page=1&size=1 -> 401 ADMIN_AUTH_TOKEN_MISSING`
