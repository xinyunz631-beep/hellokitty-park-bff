# 小程序商城收藏与管理端营销券包契约对齐

日期：2026-06-20

## 影响范围

- 小程序商城收藏：
  - `GET /api/bff/mall/favorites`
  - `POST /api/bff/mall/favorites`
  - `DELETE /api/bff/mall/favorites/{productId}`
- 管理端营销券包：
  - `POST /api/admin-config/marketing/coupon-packages/{id}/copy`
  - `PATCH /api/admin-config/marketing/coupon-packages/{id}/operation`
  - `POST /api/admin-config/marketing/coupon-packages/{id}/batches`
  - `PATCH /api/admin-config/marketing/coupon-package-instances/{packageNo}/operation`
  - `POST /api/admin-config/marketing/coupon-packages/{id}/grant`
  - `POST /api/admin-config/marketing/coupon-codes/generate`

## 变更内容

### 1. 小程序商城收藏改成真实 BFF 链路

- 新增 `GET /api/bff/mall/favorites`，按当前 token 用户从 Redis 读取商城收藏列表。
- 新增 `POST /api/bff/mall/favorites`，只接收 `productId`；后端会实时校验商品是否：
  - `published`
  - `onSale`
  - 开放 `miniProgram` 渠道
- 新增 `DELETE /api/bff/mall/favorites/{productId}`，按当前 token 用户删除收藏。
- 收藏列表返回 `FavoritesData.items[]`，每项包含：
  - `id/title/subtitle/image/src/image.alt`
  - `price/marketPrice/tag/salesText`
  - `invalid`
  - `favoritedAt`
- 若后台商品已下架、关闭小程序渠道或删除，列表不会直接丢数据，而是返回原收藏快照并标记 `invalid=true`。

### 2. 管理端券包模板新增复制、建批、状态流接口

- 新增 `POST /api/admin-config/marketing/coupon-packages/{id}/copy`
  - 复制券包模板和包内券配置
  - 重置 `linkedBatchIds/memberRecords/riskTags/instanceCount/issuedPackageCount/redeemedPackageCount`
  - 新模板初始为 `packageStatus=draft`、`lockStatus=editable`
- 新增 `PATCH /api/admin-config/marketing/coupon-packages/{id}/operation`
  - 支持 `stop/void/restore/archive`
  - `void` 会把 `availableStock` 清零并补 `人工作废`
- 新增 `POST /api/admin-config/marketing/coupon-packages/{id}/batches`
  - 基于券包模板创建真实券包批次
  - 回写模板 `batchCount/linkedBatchIds`
  - 模板若仍是 `draft/editable`，同步切到 `active/batchRelated`

### 3. 管理端券包实例和券码生成返回值收紧

- 新增 `PATCH /api/admin-config/marketing/coupon-package-instances/{packageNo}/operation`
  - 按 `packageNo` 聚合包内真实会员券实例执行 `void/expire/unlock`
- `POST /api/admin-config/marketing/coupon-packages/{id}/grant`
  - 响应不再混回券包模板详情
  - 现在只返回本次发放汇总：
    - `taskId/memberNo/memberName/memberPhone/packageNos`
    - `successCount/failCount/skippedCount/taskStatus/syncStatus`
- `POST /api/admin-config/marketing/coupon-codes/generate`
  - 响应从 `MarketingRecord[]` 改为单个汇总 `MarketingRecord`
  - 返回：
    - `batchId/codeBatchId/batchNo/codePrefix`
    - `taskStatus/syncStatus/generateTotal`
    - `createdCount/successCount/failCount/duplicateCount/skippedCount`
    - `createdCodeRecordIds`

## 前端影响

### hkp-mp

- 商城收藏页现在可以直接接真实 `/api/bff/mall/favorites` 三个接口，不再只能依赖本地收藏态。
- 收藏写接口继续只传 `productId`，不需要也不允许传会员号、手机号、openId。
- 收藏列表需要识别 `invalid=true`，用于显示“已失效/已下架”。

### hkp-admin

- 券包模板页可以直接接：
  - 复制
  - 建批
  - 模板状态流
- 会员券包实例列表可以直接接 `packageNo` 维度的实例运营入口。
- 券包赠送成功提示要读汇总对象，不要再从返回体里读模板库存字段。
- 券码生成成功提示要读汇总对象，不要再把响应当作逐条记录数组。

## 鉴权

- `/api/bff/mall/favorites`
  - `GET`：登录
  - `POST/DELETE`：登录+签名
- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT，也不要求小程序签名

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`01752bc fix(multi): 对齐收藏链路和营销券包契约`
- 发布方式：服务器侧 Jenkins job shell fallback
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module admin-config --module bff --build-number codex-admin-package-favorite-01752bc`
  - 说明：这次走的是 Jenkins 维护的服务器侧 shell 构建，不会生成普通 Jenkins Web 队列/Build 记录。
- 已发布模块：
  - `hellokitty-park-admin-config-service`
  - `hellokitty-park-bff-service`
- 部署脚本内健康检查：
  - `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - `127.0.0.1:8080/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部探针：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` -> `200 UP`
  - 匿名 `GET /api/bff/mall/favorites` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupon-packages/package-smoke/copy` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/admin-config/marketing/coupon-codes/generate` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

- 商城收藏需要带登录态真实验证：
  1. 收藏商品
  2. 收藏列表读取
  3. 取消收藏
  4. 商品下架后 `invalid=true` 回显
- 管理端营销券包需要带控制台登录态真实验证：
  1. 券包复制
  2. 券包建批
  3. 模板 `stop/void/restore/archive`
  4. `packageNo` 维度实例运营
  5. 券码生成汇总对象和券包赠送汇总对象前端提示
