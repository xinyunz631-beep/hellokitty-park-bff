# 管理后台菜单按钮权限资源补齐

## 基本信息

- 日期：2026-06-06
- 影响端：后端管理平台
- 变更类型：权限数据 / 菜单资源 / 按钮资源
- 提交：`10e07f0 feat(admin-config): 补齐控制台菜单权限`
- 来源模块：`hellokitty-park-admin-config-service`
- 来源迁移：`src/main/resources/db/migration/V7__seed_admin_console_menu_permissions.sql`

## 变更摘要

补齐管理后台内置权限资源。原先只内置了账号权限管理模块，前端拿到的 `user.permissions` 只能看到账号、角色、权限资源相关菜单和按钮。现在补齐当前 `admin-config` 控制台覆盖的一级菜单、二级页面、按钮权限和 API 权限。

## 新增权限范围

| 一级菜单 | 二级页面 | 页面权限编码 | 按钮权限 |
| --- | --- | --- | --- |
| 工作台 | 服务概览 | `DASHBOARD_OVERVIEW` | `DASHBOARD_OVERVIEW_REFRESH` |
| 内容配置 | CMS 资源位 | `CONTENT_CMS_RESOURCE` | `CREATE`、`EDIT`、`DELETE` |
| 内容配置 | 购票列表 | `CONTENT_PURCHASE_MENU` | `CREATE`、`EDIT`、`DELETE` |
| CRM 配置 | 会员等级 | `CRM_LEVEL` | `CREATE`、`EDIT`、`DELETE` |
| CRM 配置 | 会员权益 | `CRM_BENEFIT` | `CREATE`、`EDIT`、`DELETE` |
| CRM 配置 | 会员功能入口 | `CRM_ENTRY_ITEM` | `CREATE`、`EDIT`、`DELETE` |
| 促销配置 | 促销发布 | `PROMOTION_PUBLISH` | `PROMOTION_PUBLISH_EXECUTE` |

账号权限管理原有 `ACCESS_ACCOUNT`、`ACCESS_ROLE`、`ACCESS_PERMISSION` 保持不变。

## API 权限

新增的 API 权限覆盖：

- `GET /api/admin-config/status`
- `GET /api/admin-config/defaults`
- `GET/POST/DELETE /api/admin-config/cms/resources/**`
- `GET/POST/DELETE /api/admin-config/purchase/menus/**`
- `GET/POST/DELETE /api/admin-config/crm/levels/**`
- `GET/POST/DELETE /api/admin-config/crm/benefits/**`
- `GET/POST/DELETE /api/admin-config/crm/entries/items/**`
- `POST /api/admin-config/promotion/publish/incremental`

## 前端动作

- 登录和 `/api/admin-config/auth/me` 返回的 `user.permissions` 可直接用于构建菜单树和按钮权限。
- `permissionType=MENU` 用于菜单和路由；`permissionType=BUTTON` 用于按钮显示；`permissionType=API` 不展示。
- `SUPER_ADMIN` 默认拥有所有启用权限资源。
- 普通角色需要在角色授权页面勾选对应 `MENU`、`BUTTON`、`API` 权限，否则页面按钮不应展示，已配置 API 权限的接口也会返回 `403 ADMIN_AUTH_ACCESS_DENIED`。

## UAT 验证

- 应用时间：2026-06-06 15:48
- 应用方式：UAT PostgreSQL 直接执行 `V7__seed_admin_console_menu_permissions.sql`
- 应用结果：新增 46 个权限资源，新增 46 条 `SUPER_ADMIN` 授权
- DB 权限数量：`MENU=15`、`BUTTON=27`、`API=27`，总数 `69`
- `SUPER_ADMIN` 授权数量：`69`
- 匿名访问：`GET /api/admin-config/access/permissions/tree` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`
- 临时超级管理员登录：`POST /api/admin-config/auth/login` 返回 `200 OK`
- 当前用户：`GET /api/admin-config/auth/me` 返回 `200 OK`，`permissions=69`
- 权限树：`GET /api/admin-config/access/permissions/tree` 返回 `200 OK`，一级菜单为 `DASHBOARD`、`ACCESS`、`CONTENT`、`CRM`、`PROMOTION`
- 验证用临时账号已软删除，账号角色关系已清理
