# 管理端定向发券普通内容项兼容 `issueItems[]`

## 基本信息

- 日期：2026-06-20
- 分支：`uat`
- 提交：`754068e fix(admin-config): 兼容定向发券 issueItems 内容项`
- 发布环境：UAT
- 影响端：后端管理平台 / hkp-admin
- 变更类型：请求字段兼容补齐 / 运行态失败行展开 / 无新增路径

## 变更摘要

管理端定向发券现在可以在 `POST /api/admin-config/marketing/issue-tasks` 里直接提交普通优惠券内容项 `issueItems[]`。后端会兼容 `couponTemplateId/templateId`、`couponBatchId/batchId`、`sendNumber/quantity/count` 这组字段，并同步回填旧链路仍在读取的顶层 `couponTemplateId/batchId/estimatedCoupons`。  

同时，`PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` 执行时，手机号未匹配到会员的失败收件人会按内容项和数量展开，不再只生成一条聚合失败记录。  

当前版本仍未开放 `itemType=couponPackage` 的定向发券内容项；如果旧前端或手工请求提交券包内容项，后端会直接返回稳定业务错误 `ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/issue-tasks` | 只稳定兼容顶层单券字段，`issueItems[]` 不进入真实执行语义 | 兼容普通优惠券 `issueItems[]`，并回填顶层 `couponTemplateId/batchId/estimatedCoupons`；`issueItems[].itemType=couponPackage` 直接返回稳定业务错误 | `hkp-admin` 可以继续沿用文档里定义的普通券内容项 DTO；券包内容项先不要放开 |
| PATCH | `/api/admin-config/marketing/issue-tasks/{id}/operation` | 未匹配手机号只记一条失败收件人 | 会按 `issueItems[]` 内容项和数量展开失败收件人行 | 控制台失败明细会更接近真实待发放内容 |

## 请求变化

- 新增字段：兼容 `issueItems[]`
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 请求边界：
  - `issueItems[].itemType` 当前仅支持 `coupon`
  - `issueItems[].itemType=couponPackage` 会返回 `400 ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED`
  - 普通内容项数量按 `sendNumber/quantity/count` 取值，默认最小 1

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：
  - 新增 `ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED`
- 数据行为：
  - 创建任务响应会同步补齐顶层 `couponTemplateId`
  - 创建任务响应会同步补齐顶层 `batchId`
  - 创建任务响应会同步补齐顶层 `estimatedCoupons`
  - 执行任务命中未匹配手机号时，失败收件人行会按内容项数量展开

## 前端改造

- 是否需要改造：否
- 改造点：
  - `hkp-admin` 可继续沿用当前文档定义的普通券 `issueItems[]`
  - 券包内容项先不要开放到运行态
- 兼容策略：
  - 旧前端继续传顶层单券字段，后端仍兼容
  - 新前端传普通优惠券 `issueItems[]`，后端直接接住

## 验证记录

- 本地：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
  - `git diff --check`
- 发布：
  - 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- UAT 外部探针：
  - 匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/issue-tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 备注：
  - 这次只开放普通优惠券内容项 `issueItems[]`
  - `couponPackage` 内容项仍保持阻断，避免再次制造缺券包批次和包内券快照的假闭环
