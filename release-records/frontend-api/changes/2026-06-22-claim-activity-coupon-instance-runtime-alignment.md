# 小程序领券活动同源券实例与后台追踪闭环

## 背景

- 小程序 `POST /api/bff/promotion/coupons/claim` 传 `activityId` 时，BFF 会展开后台领券活动礼品逐张发券。
- 之前这条链只写 `promotion_member_coupon`，没有同步写入 `crm_member_coupon_instance`，导致后台 `coupon-instances` 按 `activityId` 查询、统计和详情回读看不到同一批真实 `couponNo`。
- 同时 BFF 没有限制活动领取方式，`claimMethod=autoIssue/pointsExchange` 这类非手动领取活动也可能被误走成手动领券入口。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `POST /api/bff/promotion/coupons/claim` | 当请求按 `activityId` 手动领券时，后端会把本次发出的 `couponNo` 同步写入 CRM 券实例，实例 `extraPayload` 补齐 `activityId/activityName/source=claimActivity/sourceName=activityName`；如果活动 `claimMethod!=manualClaim`，直接返回 `PROMOTION_CLAIM_ACTIVITY_METHOD_UNSUPPORTED` |
| `GET /api/admin-config/marketing/coupon-instances` | 领券活动手动领取产出的真实 `couponNo` 现在会出现在后台券实例列表，`activityId/source` 过滤能命中同一批实例 |
| `GET /api/admin-config/marketing/coupon-instances/statistics` | 活动维度统计现在包含小程序手动领券产出的同源 CRM 券实例 |
| `GET /api/admin-config/marketing/coupon-instances/{couponNo}` | 券实例详情的 `activityId/activityName/source/sourceName/operationRecords` 会回到小程序手动领券事实 |
| `GET /api/admin-config/mini-program/marketing/claim-activities/{activityId}` | 继续返回运行态 `claimMethod`；前端/BFF 应只把 `manualClaim` 类型活动接到手动领券入口 |

## 前端动作

- 小程序活动页继续使用 `activityId` 领券，但只应把 `claimMethod=manualClaim` 的活动暴露给“立即领取”按钮。
- hkp-admin 券实例列表、统计和详情可以直接按 `activityId` 或 `source=claimActivity` 回看小程序领取结果，不需要再把“后台活动”和“小程序领券结果”拆成两套事实链。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-bff-service,hellokitty-park-promotion-service -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionServiceTest,MybatisPromotionDataRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 运行时代码提交：`4a6ac79 fix(multi): 补齐领券活动同源券实例闭环`
- UAT 发布：服务器侧 Jenkins job shell fallback，模块 `promotion,bff`
- UAT 内网健康：
  - `promotion:8082` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
  - `bff:8080` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
  - `supervisorctl status` 显示 `hellokitty-promotion`、`hellokitty-bff` 均为 `RUNNING`
- UAT 外网健康：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，`traceId=e15a1797122444578022d77228ba2534`
- UAT 外网状态：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`traceId=39ebbccd9ffe499a9c2a2ee7975c091a`
- UAT 鉴权边界：匿名 `POST https://hellokitty-uat.yoursite.xin/api/bff/promotion/coupons/claim` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=c3d5abacaa644f91b6bd18bc14e445d1`
- UAT 公开只读路由：匿名 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/mini-program/marketing/claim-activities/SMOKE-NOT-EXISTS` 返回业务 `400 ADMIN_MARKETING_RECORD_NOT_FOUND`，`traceId=fda4df9fdf5347c6af56f87eb27d4987`
- 真实登录态 `activityId` 领券后，用同一 `couponNo/activityId` 回查后台券实例列表、统计和详情的业务样本，仍待后续补测
