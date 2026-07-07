# 管理后台菜单按后端权限资源过滤

- 日期：2026-07-07
- 影响端：后端管理平台、hkp-admin
- 类型：响应字段补齐 / 权限数据补齐 / 菜单过滤修复
- 后端模块：`hellokitty-park-admin-config-service`
- 前端分支：`feature/admin-business-platform`

## 背景

业务账号登录后台后，页面顶部仍能看到超出角色范围的菜单，进入订单中心等菜单时可能返回 `403`。原因是前端主要按本地 capability 映射展示菜单，后端会话响应只返回权限编码，且新增的商城、酒店、票务、会员、财务角色没有完整绑定菜单和订单中心 API 权限。

## 本次调整

- `POST /api/admin-config/auth/login`、`POST /api/admin-config/auth/refresh`、`GET /api/admin-config/auth/me` 的 `user.permissions` 改为返回完整权限资源。
- `user.permissions[]` 恢复包含 `permissionCode`、`parentCode`、`permissionType`、`permissionName`、`routePath`、`component`、`apiMethod`、`apiPath`、`icon`、`sortOrder`、`visible`、`status`、`description`、`createdAt`、`updatedAt`。
- 新增菜单权限资源：
  - `ORDER_WORKBENCH`：订单工作台，`/trade/order/workbench`
  - `ORDER_FINANCE_RISK`：风控订单，`/trade/order/finance-risk`
- 补齐业务角色菜单和 API 权限：
  - `MALL_OPERATOR`：商城运营菜单、订单中心、订单工作台、订单列表、订单查询 API。
  - `HOTEL_OPERATOR`：酒店运营菜单、订单中心、订单工作台、订单列表、订单查询 API。
  - `TICKET_OPERATOR`：票务中心菜单、订单中心、订单工作台、订单列表、订单查询 API。
  - `CRM_OPERATOR`：会员营销菜单和会员查询 API。
  - `CAIWU_OPERATOR`：订单中心、订单工作台、订单列表、风控订单、数据分析和相关查询 API。
  - `SUPER_ADMIN`：补齐新增订单工作台、风控订单菜单。

## 前端影响

- hkp-admin 登录后优先根据后端 `user.permissions` 里的 `MENU.routePath` 过滤菜单。
- 超级管理员继续保留完整菜单。
- 非超级管理员只展示后端角色绑定的菜单；父级菜单仅在存在可见子菜单时展示。
- 为兼容当前前端路由，前端对部分历史后端路径做别名映射，例如 `/admin/dashboard` 映射到 `/workbench`、`/trade/ticket/products` 映射到 `/trade/ticket/list`。

## 验证建议

- 用商城管理员登录，顶部仅展示商城运营、订单中心等已授权菜单，订单中心只能查商城订单。
- 用酒店管理员登录，顶部仅展示酒店运营、订单中心等已授权菜单，订单中心只能查酒店订单。
- 用票务管理员登录，顶部仅展示票务中心、订单中心等已授权菜单，订单中心只能查票务订单。
- 用会员管理员登录，只展示会员营销相关菜单。
- 用财务管理员登录，只展示订单中心和数据分析相关菜单。
- 用超级管理员登录，完整菜单仍可见。

## 本轮验证

- 后端主代码编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 后端定向测试：`AdminAccessRepositoryTest` 被仓库既有 testCompile 缺类阻断；阻断点仍是 `CouponVerificationServiceTest`、`InternalMiniProgramTicketControllerTest`、`MemberAdminRepositoryTest`、`AdminConsoleSecurityPropertiesTest` 的既有编译问题，本次新增测试相关编译错误已消失。
- 前端类型检查：`PATH=/opt/homebrew/opt/node@22/bin:... corepack yarn typecheck`
- 前端路由检查：`PATH=/opt/homebrew/opt/node@22/bin:... corepack yarn check:routes`
- 生产权限数据已备份：
  - `/tmp/hkp_admin_access_permission_before_20260707_menu_permissions.csv`
  - `/tmp/hkp_admin_access_role_permission_before_20260707_menu_permissions.csv`
- 生产已执行 `V91__complete_admin_role_menu_permissions.sql`，新增菜单权限资源 2 条，角色权限绑定 43 条。
- 生产复核必需权限缺口为 0；角色绑定总数为 `MALL_OPERATOR=20`、`HOTEL_OPERATOR=21`、`TICKET_OPERATOR=21`、`CRM_OPERATOR=16`、`CAIWU_OPERATOR=18`、`SUPER_ADMIN=242`。
