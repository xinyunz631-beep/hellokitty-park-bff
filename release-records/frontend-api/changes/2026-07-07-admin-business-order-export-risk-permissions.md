# 管理端业务角色订单导出和风险处理权限补齐

- 日期：2026-07-07
- 影响端：后端管理平台、hkp-admin
- 类型：权限数据补齐 / 菜单资源补齐
- 后端模块：`hellokitty-park-admin-config-service`
- 数据迁移：`V92__grant_business_order_export_risk_permissions.sql`

## 背景

商城、酒店、票务等业务角色已能进入订单查询，但仍缺少订单导出、订单导出任务、订单风险处理和系统下载中心菜单权限。前端登录态按后端 `MENU.routePath` 渲染菜单，因此角色未绑定对应菜单资源时，页面入口会被隐藏。

## 本次调整

- 新增 `SYSTEM_EXPORTS` 菜单资源，routePath 为 `/system/exports`，对应 hkp-admin 的“系统设置 / 下载中心”页面。
- 为 `MALL_OPERATOR`、`HOTEL_OPERATOR`、`TICKET_OPERATOR` 补齐：
  - `ORDER_FINANCE_RISK`
  - `API_ADMIN_ORDER_RISK_READ`
  - `API_ADMIN_ORDER_RISK_UPDATE`
  - `API_ADMIN_ORDER_EXPORT`
  - `API_ADMIN_ORDER_EXPORT_TASK_READ`
  - `API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD`
  - `SYSTEM_EXPORTS`
  - `API_ADMIN_EXPORT_CENTER_READ`
  - `API_ADMIN_EXPORT_CENTER_DETAIL`
  - `API_ADMIN_EXPORT_CENTER_DOWNLOAD`
- 为 `CAIWU_OPERATOR` 补齐订单风险处理、订单导出任务和系统下载中心领取下载权限。
- `CRM_OPERATOR` 不补订单中心权限，避免会员角色获得订单菜单。

## 前端影响

- hkp-admin 无需改路径。
- 商城/酒店/票务角色重新登录后，订单中心应出现“财务风控”入口，可进入导出任务和风险处理页。
- 业务角色应可看到“系统设置 / 下载中心”，并可领取已生成的导出文件。

## 验证

- 本地编译：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- SQL 空白检查：`git diff --check`
- 权限资源引用检查：V92 引用的订单导出、订单风险和下载中心 API 权限均已在既有迁移中定义。
- 待发布 `admin-config` 后执行 `V92`。
- 发布后用商城管理员重新登录，确认顶部出现“系统设置”，左侧或菜单中可进入“下载中心”。
- 发布后用商城管理员进入订单中心，确认出现“财务风控”，可查看导出任务与风险处理页。
