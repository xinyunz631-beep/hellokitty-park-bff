# CRM 发券 P0 后端接口

## 影响端

- 后端管理平台

## 类型

- 新增接口
- 现有接口兼容增强
- 真实 CRM 发券落库
- 大批量任务 READY 等待 worker

## 涉及接口

- `POST /api/admin-config/marketing/issue-tasks`
- `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation`
- `GET /api/admin-config/marketing/issue-tasks/{id}/recipients`
- `POST /api/admin-config/marketing/coupon-packages/{id}/grant`
- `GET /api/admin-config/marketing/coupon-instances`
- `GET /api/admin-config/marketing/coupon-instances/{couponNo}`

## 前端影响

- 现有 `POST /issue-tasks` 请求字段仍按平铺 `MarketingIssueTaskPayload` 提交，响应仍是 `MarketingRecord`，后台额外写真实 `crm_coupon_issue_task`。
- 现有 `PATCH /issue-tasks/{id}/operation` 可继续传 `operation/operationType/action`，支持 `submitReview/approve/execute/pause/resume/retry/cancel`。
- `execute/retry` 只同步处理 `SINGLE` 和小批量 `IMPORT/SEGMENT`；大批量或需要 worker 的任务返回 `taskStatus=ready`、`syncStatus=READY`，前端不要展示为已成功发完。
- 现有 `POST /coupon-packages/{id}/grant` 仍只提交手机号和发放参数；后端按手机号查会员，不要求会员内部标识。
- 新增券实例查询返回 `couponNo/memberNo/memberName/memberPhone/couponTemplateId/batchId/issueTaskId/couponStatus/claimAt/lockedAt/redeemedAt/expiredAt/source`，`memberPhone` 已脱敏。
- 新增发券任务收件人分页返回 `{ total, list }`，支持 `page/pageSize/status/keyword/chunkNo`。

## 鉴权和签名

- 管理端接口沿用后台控制台鉴权：`Authorization: Bearer <accessToken>`。
- 不使用小程序 BFF token。
- 不要求小程序签名头。

## 后端落库

- `POST /issue-tasks` 保留 `admin_marketing_issue_task` 页面快照，同时写 `crm_coupon_issue_task`。
- `coupon-packages/{id}/grant` 创建 `PACKAGE_GRANT` 小任务，并同步写 `crm_member_coupon_instance`、`crm_coupon_issue_recipient`、`crm_coupon_issue_flow_log`。
- 本次后端代码不包含 Flyway 迁移文件；数据库结构由账政司并行提供。

## 发布和验证

- 本地 `hellokitty-park-admin-config-service` 编译通过。
- 定向测试 `MarketingAdminRepositoryTest` 通过。
- 待账政司 V31 迁移合入后，再发布 UAT 并验证真实数据库路径。
