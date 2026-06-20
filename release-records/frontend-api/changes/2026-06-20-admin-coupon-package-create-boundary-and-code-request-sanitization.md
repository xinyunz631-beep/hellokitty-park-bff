# 管理端券包创建字段边界与券码请求口径收紧

日期：2026-06-20

## 影响范围

- 管理端营销券包：
  - `POST /api/admin-config/marketing/coupon-packages`
  - `PUT /api/admin-config/marketing/coupon-packages/{id}`
- 管理端券码：
  - `POST /api/admin-config/marketing/coupon-codes/generate`
  - `POST /api/admin-config/marketing/coupon-codes/import`

## 变更内容

### 1. 券包模板创建/编辑只再接收运营配置

- 后端现在会忽略这类服务端事实字段：
  - `publishStatus`
  - `packageStatus`
  - `lockStatus`
  - `availableStock`
  - `batchCount`
  - `instanceCount`
  - `issuedPackageCount`
  - `redeemedPackageCount`
  - `linkedBatchIds`
  - `linkedActivityIds`
  - `linkedCampaignIds`
  - `riskTags`
  - `memberRecords`
  - `auditRecords`
- 新建券包时，后端还会忽略前端硬塞的：
  - `packageId`
  - `packageCode`
  - `packageItems[].itemId`
- 这些字段继续由后端生成、计算或由专用状态流/建批接口维护。

### 2. 券码生成/导入不再读取前端伪结果字段

- `POST /api/admin-config/marketing/coupon-codes/generate`
  - 生成数量现在只按 `generateTotal` 决定
  - 不再读取前端伪传的 `successCount/failedCount/fileName`
- `POST /api/admin-config/marketing/coupon-codes/import`
  - 不再读取 `fileName/successCount/failedCount`
  - `importFileName` 如需展示，必须来自真实上传协议或后续任务事实，不再从旧表单字段倒灌

## 前端影响

### hkp-admin

- 券包模板创建/编辑继续按最新类型层提交纯配置即可：
  - 名称、封面、包内券引用、领取限制、渠道、有效窗口
- 即使旧页面或脏缓存还带了 `publishStatus/packageStatus` 之类字段，后端也会丢弃，不再把它们写成模板事实。
- 券码生成结果继续按汇总对象读：
  - `generateTotal/createdCount/successCount/failCount/skippedCount/createdCodeRecordIds`
- 三方券码导入如果后续恢复表单提交流程，前端也不能再把 `fileName/successCount/failedCount` 当请求字段。

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`df0b7f2 fix(admin-config): 收紧券包创建和券码请求边界`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 发布命令：
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module admin-config --build-number codex-package-boundary-df0b7f2`
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/coupon-packages?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/generate` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/import` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

- 管理端控制台登录态验证：
  1. 新增券包模板时强塞 `publishStatus/packageStatus` 不应生效
  2. 编辑券包模板时强塞库存/统计/关联字段不应生效
  3. 券码生成结果继续按汇总对象返回
  4. 旧导入提交流程即使带 `fileName/successCount/failedCount`，后端也不会把它们当事实写入
