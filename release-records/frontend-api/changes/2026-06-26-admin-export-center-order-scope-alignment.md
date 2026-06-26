# 管理端导出中心订单边界和字段顺序收口

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：接口行为修复 / 响应选项口径调整 / 导出文件字段顺序收口
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/export-download-backend-required-2026-06-26.md@707fb1fd1fbcd1539e9c9c91ae5682cf963dec62`
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

前端最新契约要求下载中心只负责非订单业务任务查询、详情和下载；订单明细和财务对账属于订单中心独立闭环，不能进入系统下载中心。创建导出文件时也必须按请求 `columns` 顺序生成文件，不能再用首行数据 key 推导表头。

## 本次补齐

- `POST /api/admin-config/export-center/tasks` 和 `POST /api/admin-config/export-center/estimate` 拒绝订单对象：
  - `exportObject=orderDetail`
  - `exportObject=orderFinance`
  - 返回稳定业务错误 `ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED`。
- `GET /api/admin-config/export-center/tasks` 聚合通用任务时排除 `bizDomain=order` 的 `admin_export_center_task`，避免订单任务进入系统下载中心。
- `GET /api/admin-config/export-center/options` 中票务、商城、酒店和审计对象标记为 `downloadCenterVisible=true`；订单明细和订单财务保持 `downloadCenterVisible=false`。
- 通用导出中心生成 CSV/XLSX 时按请求 `columns` 顺序输出；未传时按对象默认字段输出。
- `POST /api/admin-config/orders/reconciliation/export` 新增 `exportType` 语义：
  - `exportType=orders`：按订单列表同源条件导出订单明细。
  - `exportType=reconciliation` 或不传：保持财务对账导出。
  - `GET /api/admin-config/orders/reconciliation/export-tasks` 同时返回两类订单中心导出任务。
- 订单中心导出文件同样按请求 `columns` 顺序输出。

## 前端影响

- 下载中心不要调用全局导出中心创建订单对象；订单查询“当前筛选导出”应调用 `/api/admin-config/orders/reconciliation/export` 并传 `exportType=orders`。
- 财务对账页继续调用同一路径并传 `exportType=reconciliation`，不传时仍兼容财务对账。
- 下载中心筛选项可直接按 `options.objects[].downloadCenterVisible=true` 展示会员、券服务、三方券、票务、商城、酒店和审计对象；订单对象不出现在系统下载中心筛选项。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：
  - `OrderAdminRepositoryTest#createReconciliationExportStoresReconciliationType`
  - `OrderAdminRepositoryTest#createReconciliationExportSupportsOrderDetailType`
  - `mvn -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- 发布后建议验证：
  - 匿名访问 `/api/admin-config/export-center/tasks` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态 `POST /api/admin-config/export-center/tasks` 传 `exportObject=orderDetail` 返回 `ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED`。
  - 登录态 `GET /api/admin-config/export-center/options?bizDomain=ticket` 返回票务对象且 `downloadCenterVisible=true`。
  - 登录态 `POST /api/admin-config/orders/reconciliation/export` 传 `exportType=orders`、`filters.startAt/endAt`、`columns=["orderNo","frontendOrderStatus"]` 后，任务返回 `exportType=orders` 且文件表头顺序一致。
