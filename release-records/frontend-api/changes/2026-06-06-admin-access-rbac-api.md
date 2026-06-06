# 管理后台账号权限管理 API 新增

## 基本信息

- 日期：2026-06-06
- 分支：`uat`
- 提交：待提交
- 发布环境：待发布
- 影响端：后端管理平台
- 变更类型：新增 API / 新增数据库表

## 变更摘要

新增管理后台账号权限管理能力，前端可以接入账号管理、角色管理、权限资源管理、账号角色分配、角色权限分配。

## 涉及接口

| 方法 | Path | 说明 | 前端动作 |
| --- | --- | --- | --- |
| GET | `/api/admin-config/access/accounts` | 分页查询后台账号 | 新增账号列表页调用 |
| GET | `/api/admin-config/access/accounts/{accountNo}` | 查询账号详情和角色 | 新增账号编辑页调用 |
| POST | `/api/admin-config/access/accounts` | 新增或更新账号，同步角色 | 新增账号保存调用 |
| POST | `/api/admin-config/access/accounts/{accountNo}/password/reset` | 重置账号密码 | 新增重置密码按钮调用 |
| DELETE | `/api/admin-config/access/accounts/{accountNo}` | 软删除账号 | 新增删除按钮调用 |
| GET | `/api/admin-config/access/accounts/{accountNo}/permissions` | 查询账号角色和权限聚合 | 新增账号权限预览调用 |
| GET | `/api/admin-config/access/roles` | 查询角色列表 | 新增角色列表页调用 |
| GET | `/api/admin-config/access/roles/{roleCode}` | 查询角色详情和权限编码 | 新增角色编辑页调用 |
| POST | `/api/admin-config/access/roles` | 新增或更新角色，同步权限 | 新增角色保存调用 |
| DELETE | `/api/admin-config/access/roles/{roleCode}` | 软删除角色 | 新增删除按钮调用 |
| GET | `/api/admin-config/access/permissions` | 查询权限资源列表 | 新增权限资源列表调用 |
| GET | `/api/admin-config/access/permissions/tree` | 查询权限资源树 | 新增角色授权、菜单树调用 |
| GET | `/api/admin-config/access/permissions/{permissionCode}` | 查询权限资源详情 | 新增权限编辑页调用 |
| POST | `/api/admin-config/access/permissions` | 新增或更新权限资源 | 新增权限保存调用 |
| DELETE | `/api/admin-config/access/permissions/{permissionCode}` | 软删除权限资源 | 新增删除按钮调用 |

## 数据库变化

新增 Flyway 迁移：

- `V6__create_admin_access_tables.sql`

新增表：

- `admin_access_account`：后台账号
- `admin_access_role`：后台角色
- `admin_access_permission`：菜单、按钮、API 权限资源
- `admin_access_account_role`：账号角色关系
- `admin_access_role_permission`：角色权限关系

默认种子：

- 内置 `SUPER_ADMIN` 角色。
- 内置账号权限管理菜单、按钮、API 权限资源。
- `SUPER_ADMIN` 默认拥有这些权限资源。

## 前端改造

- 新增账号管理页面：账号列表、详情、保存、删除、重置密码、角色分配。
- 新增角色管理页面：角色列表、详情、保存、删除、权限树分配。
- 新增权限资源页面：菜单/按钮/API 权限资源列表、树、详情、保存、删除。
- 管理端鉴权仍由管理后台网关或控制台权限层处理；这些接口不使用小程序 BFF JWT 和签名规则。

## 请求变化

新增请求对象：

- `AdminAccessAccountUpsertRequest`
- `AdminAccessPasswordResetRequest`
- `AdminAccessRoleUpsertRequest`
- `AdminAccessPermissionUpsertRequest`

## 响应变化

新增响应对象：

- `AdminAccessAccountView`
- `AdminAccessRoleView`
- `AdminAccessPermissionView`
- `AdminAccessPermissionNode`
- `AdminAccessAccountPermissionView`
- `AdminAccessPageResponse<T>`

## 验证记录

- 本地编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 结果：通过

## 涉及文件

- `hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/controller/AdminAccessController.java`
- `hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/service/AdminAccessService.java`
- `hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/repository/AdminAccessRepository.java`
- `hellokitty-park-admin-config-service/src/main/java/com/example/hellokitty/adminconfig/dto/access/`
- `hellokitty-park-admin-config-service/src/main/resources/db/migration/V6__create_admin_access_tables.sql`
