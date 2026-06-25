# 管理端券码前缀改为服务端生成

日期：2026-06-20

## 影响范围

- 管理端券码：
  - `POST /api/admin-config/marketing/coupon-codes/generate`
  - `POST /api/admin-config/marketing/coupon-codes/import`

## 变更内容

### 1. 券码生成/导入请求不再承接 `codePrefix`

- `POST /api/admin-config/marketing/coupon-codes/generate`
  - 后端现在会忽略请求里的 `codePrefix`
  - 普通生成请求只再接收生成方式、批次、模板、数量、重复码策略和备注
- `POST /api/admin-config/marketing/coupon-codes/import`
  - 后端现在也会忽略请求里的 `codePrefix`
  - 三方码包导入的前缀只作为后端解析结果或台账字段使用

### 2. 最终 `codePrefix` 改成后端按批次身份推导

- 自有码生成汇总返回里的 `codePrefix`
  - 不再回显前端伪传前缀
  - 改成后端按 `batchId/codeBatchId/batchNo/importBatchNo` 推导后的最终前缀
- 当前伪导入链路里的券码记录
  - 也不再使用前端传入的 `codePrefix` 参与生成

## 前端影响

### hkp-admin

- 券码生成和三方券码导入表单继续不展示 `codePrefix`。
- 即使旧前端、浏览器脏缓存或手工请求继续传 `codePrefix`，后端也会直接忽略。
- 结果页和后续券码台账如果展示 `codePrefix`，应只把它当成后端最终采用的码号前缀，不再当作运营输入回显。

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`9b40a7e fix(admin-config): 收口券码前缀服务端生成策略`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 发布命令：
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module admin-config --build-number codex-coupon-prefix-server-owned-9b40a7e`
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/coupon-codes?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/generate` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/coupon-codes/import` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

1. 管理端登录态发起券码生成时，请求体继续传 `codePrefix` 不应影响最终返回前缀。
2. 管理端生成结果提示和券码台账展示的 `codePrefix` 应以后端最终返回为准。
3. 三方券码导入恢复真实文件协议后，请再确认导入链路不会把前端伪传的 `codePrefix` 写成事实。
