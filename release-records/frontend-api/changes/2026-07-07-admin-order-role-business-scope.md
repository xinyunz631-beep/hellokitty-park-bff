# 管理端订单中心按业务角色限制订单业态

- 日期：2026-07-07
- 影响端：后端管理平台、hkp-admin
- 类型：接口行为修复 / 权限数据口径收敛
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

管理后台新增业务角色后，商城管理员、酒店管理员、票务管理员登录订单中心时仍可能看到跨业态订单。订单中心列表需要按当前登录后台账号角色收敛可见订单业态。

## 本次调整

- `GET /api/admin-config/orders` 读取当前后台登录账号。
- 命中以下角色时，订单列表按角色限制业态：
  - `MALL_OPERATOR` 仅返回 `businessType=mall` 订单。
  - `HOTEL_OPERATOR` 仅返回 `businessType=hotel` 订单。
  - `TICKET_OPERATOR` 仅返回 `businessType=ticket` 订单。
- 角色和请求筛选同时生效：例如票务管理员请求 `businessType=mall` 时返回空分页。
- 超级管理员和未命中上述专用角色的账号保持原有订单中心列表行为。

## 前端影响

- 前端调用路径、查询参数和响应字段不变。
- 登录不同业务角色后，订单中心列表数量和可见记录会按角色自动收敛；前端不需要额外传角色信息。

## 验证

- 本地生产编译：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- 角色过滤定向测试：
  - `OrderAdminServiceTest#ordersLimitsMallOperatorToMallBusinessType`
  - `OrderAdminServiceTest#ordersReturnsEmptyScopeWhenRoleDoesNotMatchRequestedBusinessType`
  - `OrderAdminServiceTest#ordersDoesNotLimitSuperAdmin`
  - `OrderAdminRepositoryTest#ordersPassesRoleLimitedBusinessTypesToMapper`

## 发布后建议验证

- 用商城管理员登录，访问订单中心列表，只能看到商城订单。
- 用酒店管理员登录，访问订单中心列表，只能看到酒店订单。
- 用票务管理员登录，访问订单中心列表，只能看到票务订单。
- 用超级管理员登录，访问订单中心列表仍可看到跨业态订单。
