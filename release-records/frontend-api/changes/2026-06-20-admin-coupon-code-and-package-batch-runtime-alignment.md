# 管理端券码运行态与券包建批链路对齐

日期：2026-06-20

## 影响范围

- 管理端券码：
  - `POST /api/admin-config/marketing/coupon-codes/generate`
  - `POST /api/admin-config/marketing/coupon-codes/import`
- 管理端发券批次：
  - `POST /api/admin-config/marketing/coupon-batches`

## 变更内容

### 1. 自有券码生成改回逐条记录数组响应

- `POST /api/admin-config/marketing/coupon-codes/generate`
  - 当前直接返回本次生成的 `MarketingRecord[]`
  - 前端可以直接按返回数组长度提示实际生成张数
  - 不再要求前端二次读取“汇总对象 + createdCodeRecordIds”去反查明细

### 2. 券码生成/导入重新承接当前前端提交的运营字段

- `POST /api/admin-config/marketing/coupon-codes/generate`
  - 重新承接：
    - `codePrefix`
    - `defaultCodeStatus`
  - 继续忽略：
    - `successCount`
    - `failedCount`
    - `fileName`

- `POST /api/admin-config/marketing/coupon-codes/import`
  - 重新承接：
    - `codePrefix`
    - `defaultCodeStatus`
    - `fileName`
  - 继续忽略：
    - `successCount`
    - `failedCount`

- 前端未显式提交 `codePrefix` 时，后端才回退按 `batchId/codeBatchId/batchNo/importBatchNo/externalBatchNo` 推导默认前缀。

### 3. 券码台账字段按真实导入事实回写

- `POST /api/admin-config/marketing/coupon-codes/import`
  - 返回的单条券码记录现在会补回：
    - `importFileName`
    - `importBatchNo`
- 这两个字段分别按真实导入文件名、导入批次名/外部批次号回写，方便前端券码详情和台账直接展示。

### 4. 通用发券批次创建接住“从券包创建批次”新动线

- `POST /api/admin-config/marketing/coupon-batches`
  - `templateId` 当前不仅支持真实 `couponTemplateId`
  - 也支持管理端“从券包创建批次”场景下传入 `packageId`
- 后端会按真实模板来源回填：
  - 优惠券模板场景 -> `templateTitle=券模板标题`
  - 券包模板场景 -> `templateTitle=券包名称`

## 前端影响

### hkp-admin

- 最新管理端券码生成、三方券码导入可以继续使用：
  - `codePrefix`
  - `defaultCodeStatus`
  - `fileName`
- 券码生成成功提示应以返回数组长度为准。
- 券码导入成功提示应以返回数组长度为准。
- “从券包创建批次”弹窗当前继续走通用 `POST /coupon-batches`，后端已经接住 `templateId=packageId` 的场景。

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`e3d4ce9 fix(admin-config): 对齐券码运行态与券包建批契约`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 部署脚本内健康检查：`127.0.0.1:8086/actuator/health -> {"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/coupon-codes?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/generate` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/import` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-batches` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

1. 管理端登录态生成自有码时，确认前端提示使用真实返回数组长度。
2. 管理端登录态导入三方券码时，确认券码详情可见 `importFileName/importBatchNo`。
3. 管理端从券包模板添加批次时，确认 `POST /coupon-batches` 可直接创建成功，且前端后续回写券包状态不再命中“模板不存在”阻断。
