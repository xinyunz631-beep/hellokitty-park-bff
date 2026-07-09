# 管理端单会员发券支持 targetMobile 作为收件人手机号

日期：2026-06-20

## 影响范围

- 管理端发券任务：
  - `POST /api/admin-config/marketing/issue-tasks`
  - `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation`

## 变更内容

### 1. 单会员发券正式接住 `targetMobile`

- 后端收件手机号解析现在新增兼容：
  - `targetMobile`
  - `targetPhone`
  - `targetMemberPhone`
  - `targetMobiles`
  - `targetPhones`
- 也就是说，前端新建发券任务如果只传单会员对象里的 `targetMobile`，后端创建/执行时都能正确解析收件人，不会再误判成“无收件人”。

### 2. 旧字段仍兼容

- 旧字段仍继续兼容：
  - `mobile`
  - `phone`
  - `memberPhone`
  - `phoneNumber`
  - `mobiles`
  - `phones`
  - `memberPhones`
  - `phoneList`
  - `recipientPhones`
  - `recipients[]`
  - `recipientList[]`

## 前端影响

### hkp-admin

- 新建发券任务单会员模式现在可以只提交完整手机号：
  - `targetMobile`
- 前端隐藏的：
  - `targetMemberNo`
  - `targetMemberName`
  只保留为上下文信息，不再是后端执行单会员发券的必需条件。
- 本次不新增路径，不改返回结构，前端只需要继续沿用最新表单口径。

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`

## UAT 发布结果

- 运行时代码提交：`5183e35 fix(admin-config): 对齐单会员发券 targetMobile 入参`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `PATCH /api/admin-config/marketing/issue-tasks/task-smoke/operation` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

- 管理端控制台登录态验证：
  1. 单会员发券只填完整手机号时可成功创建/执行
  2. 不存在手机号仍返回稳定业务错误
  3. 未绑定小程序身份会员仍返回既有阻断码 `ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED`
