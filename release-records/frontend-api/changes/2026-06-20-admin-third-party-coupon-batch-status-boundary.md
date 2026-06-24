# 管理端三方券批次入库状态边界收紧

日期：2026-06-20

## 影响范围

- 管理端三方券批次：
  - `POST /api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches`

## 变更内容

### 1. 顶层状态和统计字段不再接受前端伪传

- 后端现在会忽略这类前端伪传字段：
  - `defaultCodeStatus`
  - `uploadStatus`
  - `syncStatus`
  - `successCount`
  - `failCount`
  - `failureCount`
- 批次创建时真实写入的状态仍由后端固定生成：
  - 初始批次状态：`batchStatus=draft`
  - 初始上传状态：`uploadStatus=processing`

### 2. 行级券码状态不再允许前端指定

- `codes/codeRows/rows/items[]` 内的：
  - `codeStatus`
  - `status`
- 现在会在服务端统一剔除。
- 成功入库的三方券码统一按：
  - `codeStatus=available`
  写入 `admin_third_party_coupon_code`。

## 前端影响

### hkp-admin

- 三方券导入批次表单只需要提交：
  - `batchName`
  - `providerBatchNo`
  - `fileName/importFileName`
  - `codes/codeRows/rows/items[]` 里的真实券码内容
  - `operator`
- 前端即使继续脏传：
  - 顶层 `defaultCodeStatus/uploadStatus/syncStatus/successCount/failCount/failureCount`
  - 行级 `codeStatus/status`
  后端也不会采信。
- 批次状态、上传状态、成功数、失败数和最终券码状态必须以后端返回事实为准。

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=ThirdPartyCouponAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`727eecf fix(admin-config): 收紧三方券批次入库状态边界`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 发布命令：
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module admin-config --build-number codex-third-party-batch-status-727eecf`
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/third-party-coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/third-party-coupons/tpc-smoke/batches` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

- 管理端控制台登录态验证：
  1. 强塞顶层 `defaultCodeStatus/uploadStatus/syncStatus/successCount/failCount/failureCount` 不应生效
  2. 行级 `codeStatus/status` 不应写入库存事实
  3. 创建成功后的批次仍应显示后端生成的 `batchStatus/uploadStatus`
  4. 成功入库的三方券码状态应统一从 `available` 起步
