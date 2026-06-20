# 管理后台认证会话响应瘦身

## 基本信息

- 日期：2026-06-21
- 分支：uat
- 提交：`f5c240e`
- 发布环境：UAT
- 影响端：后端管理平台、hkp-admin
- 变更类型：性能优化 / 响应字段瘦身 / 无新增路径

## 变更摘要

管理后台登录、刷新令牌和 `/auth/me` 不再返回完整权限资源明细，改为认证初始化需要的账号、启用角色和启用权限编码，减少首屏认证响应体积。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/auth/login` | `user` 为 `AdminAccessAccountPermissionView`，角色含 `permissionCodes`，权限含菜单/API 路径和时间等明细 | `user` 为 `AdminAccessSessionView`，角色仅 `roleCode/roleName/roleType/status`，权限仅 `permissionCode` | hkp-admin 当前只消费这些字段，无需改动 |
| POST | `/api/admin-config/auth/refresh` | 同登录接口 | 同登录接口 | hkp-admin 当前只消费这些字段，无需改动 |
| GET | `/api/admin-config/auth/me` | 返回 `AdminAccessAccountPermissionView` 完整权限聚合 | 返回 `AdminAccessSessionView` 轻量会话视图 | hkp-admin 当前只消费这些字段，无需改动 |
| GET | `/api/admin-config/access/accounts/{accountNo}/permissions` | 完整账号、角色、权限资源聚合 | 保持不变 | 权限管理页继续用该接口做权限预览 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：认证会话响应里的 `roles[].dataScope/sortOrder/description/permissionCodes/createdAt/updatedAt` 和 `permissions[].parentCode/permissionType/permissionName/routePath/component/apiMethod/apiPath/icon/sortOrder/visible/status/description/createdAt/updatedAt` 不再返回。
- 业务码/错误码：无变化。
- 数据行为：认证会话只返回启用角色和启用权限编码；完整权限资源仍由 `/api/admin-config/access/accounts/{accountNo}/permissions` 提供。

## 前端改造

- 是否需要改造：否。
- 改造点：hkp-admin 当前 `session-cache.ts` 只读取 `account`、`roles[].roleCode/roleName`、`permissions[].permissionCode`，与轻量响应一致。
- 兼容策略：如果后续页面需要权限资源的菜单/API 明细，必须调用权限管理完整聚合接口，不应从 `/auth/me` 读取。

## 验证记录

- 环境：UAT，已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`；`127.0.0.1:8086/actuator/health` 返回 `UP`。
- 请求：登录态 `GET /api/admin-config/auth/me`
- 结果：返回 `200 success=true`，`roles=1`，`permissions=222`；`roles[0]` 仅含 `roleCode/roleName/roleType/status`，`permissions[0]` 仅含 `permissionCode`，不再返回 `permissionCodes/apiPath` 等完整资源明细。
- 体积：发布前现状 `100806` 字节未压缩、`11296` 字节 gzip；发布后 `10160` 字节未压缩、`1530` 字节 gzip。
- 耗时：发布后公网连续请求后续约 `67-165ms`，服务端日志冷启动首个请求 `211ms`，随后稳定 `21-38ms`。
- 回归：登录态 `GET /api/admin-config/dashboard/overview` 返回 `200 success=true`，后续公网约 `85-134ms`，服务端日志约 `34-43ms`。
- 备注：本地 `admin-config` 主代码编译通过；认证单测命令被仓库既有 `TicketAdminRepositoryTest` 缺少 `PageResult` 的测试编译问题阻塞，非本次改动引入。
