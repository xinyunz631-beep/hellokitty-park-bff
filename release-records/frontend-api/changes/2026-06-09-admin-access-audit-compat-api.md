# 管理后台权限审计兼容接口

日期：2026-06-09

## 变更

- 新增 `GET /api/admin-config/access/audits`：兼容 hkp-admin `src/services/access-admin.ts` 现有 `/access/audits` 领域调用。
- 新增 `GET /api/admin-config/access/audits/{auditId}`：返回单条前端权限审计详情字段形状。
- 原治理接口 `/api/admin-config/access/governance/operation-audits/**` 保持不变。
- 新增权限资源 `API_ADMIN_ACCESS_AUDIT_READ`，挂在 `ACCESS_GOVERNANCE` 下，默认授予 `SUPER_ADMIN`。

## 前端影响

- `/system/access/audit` 可以直接把 service URL 从本地 mock 代理到 `/admin-config/access/audits`，不需要在页面层映射 `AdminGovernanceAuditLogView`。
- 响应字段对齐前端 `AccessAuditLog`：`auditId`、`bizObjectType`、`bizObjectNo`、`action`、`result`、`riskLevel`、`operator`、`operatedAt`、`changeSummary`、`changeBefore`、`changeAfter`、`remark`、`ip`、`deviceInfo`、`requestSource`、`resourceScope`、`correlationId`、`exportTaskId`。
- `keyword` 支持匹配操作人、动作、对象类型、对象编号、请求路径和 traceId。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 兼容路径需要 `API_ADMIN_ACCESS_AUDIT_READ`；原治理路径仍使用 `API_ADMIN_ACCESS_GOVERNANCE_READ`。
- dataScope 规则沿用治理日志：非 `ALL` 账号只能看到本人操作审计。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 待发布 UAT 后验证：匿名 `GET /api/admin-config/access/audits` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`；登录态返回 `200 OK`；`V20__add_admin_access_audit_compat_api.sql` 权限数据生效。
