# 管理后台治理能力补齐

## 基本信息

- 日期：2026-06-08
- 分支：`uat`
- 提交：`b77d398 feat(multi): 补齐后台治理和广告直查`
- 发布环境：UAT
- 影响端：后端管理平台
- 变更类型：新增接口 / 权限数据 / 错误码变更 / 行为变更

## 变更摘要

补齐管理后台本人改密、个人资料编辑、登录日志、操作审计、权限资源父子循环校验，并把账号与治理日志查询接入当前真实 dataScope 过滤。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/auth/password/change` | 无本人修改密码接口 | 当前登录账号可提交原密码、新密码、确认新密码修改本人密码 | 个人设置页新增修改密码表单 |
| PUT | `/api/admin-config/auth/me/profile` | 无个人资料编辑接口 | 当前登录账号可更新展示名称、手机号、邮箱 | 个人资料页新增编辑保存 |
| GET | `/api/admin-config/access/governance/operation-audits` | 无操作审计查询 | 支持按操作人、对象、动作、成功状态、时间范围分页查询 | 新增后台治理-操作审计列表 |
| GET | `/api/admin-config/access/governance/operation-audits/by-object` | 无按对象查询 | 按 `objectType`、`objectId` 查询审计历史 | 对象详情页可展示操作历史 |
| GET | `/api/admin-config/access/governance/operation-audits/by-operator` | 无按操作人查询 | 按 `operatorAccountNo` 查询审计历史 | 操作人维度筛选或详情页调用 |
| GET | `/api/admin-config/access/governance/operation-audits/{auditId}` | 无审计详情 | 返回单条操作审计日志 | 审计列表新增详情抽屉或弹窗 |
| GET | `/api/admin-config/access/governance/login-logs` | 无登录日志查询 | 支持按账号、成功状态、关键字、时间范围分页查询 | 新增后台治理-登录日志列表 |
| GET | `/api/admin-config/access/governance/login-logs/{loginId}` | 无登录日志详情 | 返回单条登录日志 | 登录日志列表新增详情查看 |
| GET | `/api/admin-config/access/accounts` | 未按 dataScope 过滤 | 非 `ALL` 账号只返回本人账号 | 前端按返回结果渲染，不再假设可见全部账号 |
| GET | `/api/admin-config/access/accounts/{accountNo}` | 未按 dataScope 拦截 | 非 `ALL` 账号访问他人账号返回 `ADMIN_ACCESS_DATA_SCOPE_DENIED` | 跨账号入口需按权限隐藏或处理错误提示 |
| GET | `/api/admin-config/access/accounts/{accountNo}/permissions` | 未按 dataScope 拦截 | 非 `ALL` 账号访问他人权限聚合返回 `ADMIN_ACCESS_DATA_SCOPE_DENIED` | 账号权限预览入口需按权限隐藏或处理错误提示 |
| POST | `/api/admin-config/access/permissions` | 可能保存父子循环 | 保存时校验权限父子关系，循环返回错误码 | 权限编辑页需提示父级不能形成循环 |

## 请求变化

- 新增字段：
  - `AdminConsolePasswordChangeRequest.currentPassword`
  - `AdminConsolePasswordChangeRequest.newPassword`
  - `AdminConsolePasswordChangeRequest.confirmPassword`
  - `AdminConsoleProfileUpdateRequest.displayName`
  - `AdminConsoleProfileUpdateRequest.phone`
  - `AdminConsoleProfileUpdateRequest.email`
- 删除字段：无
- 必填变化：
  - 修改密码三项均必填，`newPassword` 长度 8 到 64 位。
  - 编辑个人资料时 `displayName` 必填，`phone`、`email` 可为空。
- Header/鉴权变化：
  - 新增接口均为管理端控制台登录接口，必须携带 `Authorization: Bearer <accessToken>`。
  - 治理日志查询需要 `API_ADMIN_ACCESS_GOVERNANCE_READ`。
  - 新增权限资源 `ACCESS_GOVERNANCE`、`ACCESS_GOVERNANCE_AUDIT`、`ACCESS_GOVERNANCE_LOGIN`、`API_ADMIN_ACCESS_GOVERNANCE_READ`。

## 响应变化

- 新增字段：
  - `AdminGovernanceAuditLogView`：`auditId`、`operatorAccountNo`、`operatorUsername`、`operatorDisplayName`、`action`、`objectType`、`objectId`、`requestMethod`、`requestPath`、`requestQuery`、`httpStatus`、`success`、`errorCode`、`errorMessage`、`clientIp`、`userAgent`、`traceId`、`occurredAt`、`durationMs`
  - `AdminGovernanceLoginLogView`：`loginId`、`username`、`accountNo`、`displayName`、`success`、`errorCode`、`errorMessage`、`clientIp`、`userAgent`、`loginAt`
- 删除字段：无
- 业务码/错误码：
  - `ADMIN_AUTH_CURRENT_PASSWORD_INVALID`
  - `ADMIN_AUTH_PASSWORD_CONFIRM_MISMATCH`
  - `ADMIN_ACCESS_DATA_SCOPE_DENIED`
  - `ADMIN_ACCESS_PERMISSION_PARENT_CYCLE`
  - `ADMIN_GOVERNANCE_LOGIN_LOG_NOT_FOUND`
  - `ADMIN_GOVERNANCE_AUDIT_LOG_NOT_FOUND`
- 数据行为：
  - 登录日志记录后台登录成功和失败，包含 IP、设备标识和时间。
  - 操作审计自动记录已登录账号发起的管理端写请求；登录、刷新、验证码和只读请求不写操作审计。
  - 超级管理员或拥有启用角色 `dataScope=ALL` 的账号可查看全部账号和治理日志。
  - `SELF`、`DEPT`、`CUSTOM` 当前按本人账号过滤；后续接入组织或自定义范围后再扩展。

## 前端改造

- 是否需要改造：需要。
- 改造点：
  - 个人中心新增修改密码和资料编辑入口。
  - 账号权限管理下新增后台治理页面，区分操作审计和登录日志查询入口。
  - 根据 `ACCESS_GOVERNANCE_AUDIT`、`ACCESS_GOVERNANCE_LOGIN` 控制页面内查询能力。
  - 处理 dataScope 后账号列表和治理日志返回数据变少的情况。
  - 权限资源编辑页处理父级循环错误提示。
- 兼容策略：
  - 旧页面不调用新增接口不受影响。
  - 非 `ALL` 数据权限账号只展示本人账号和本人治理日志，不需要前端额外传固定本人账号。

## 验证记录

- 环境：本地
- 请求：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am test`
- 结果：通过
- 环境：UAT
- 发布：Jenkins job shell fallback，`hellokitty-park-deploy`，`codex-admin-config-bff-b77d398`，分支 `uat`，模块 `admin-config,bff`
- 数据库：UAT 已手动执行 `V12__create_admin_governance_logs.sql`，创建 `admin_access_login_log`、`admin_access_operation_audit_log` 并写入 4 条后台治理权限资源。
- 请求：`supervisorctl status hellokitty-admin-config`
- 结果：`RUNNING`
- 请求：`curl http://127.0.0.1:8086/actuator/health`
- 结果：`200 UP`
- 请求：错误验证码登录 `POST https://hellokitty-uat.yoursite.xin/api/admin-config/auth/login`
- 结果：返回 `400 ADMIN_AUTH_CAPTCHA_INVALID`，并写入 1 条登录失败日志，不再出现缺表导致的 500。
- 请求：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/access/governance/login-logs`
- 结果：匿名访问返回 `401 ADMIN_AUTH_TOKEN_MISSING`，证明治理接口已挂载并受管理端登录态保护。
