# 管理端导出筛选项和当前页导出口径收口

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：响应字段口径收口/前端导出边界说明/无新增路径
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/export-download-center.md@66461d42e`
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

前端最新契约将导出能力拆成两类：当前页轻量导出由前端只导浏览器已加载表格数据，不进入下载中心；当前筛选全量或敏感数据导出必须走后端任务。下载中心筛选项也要求只展示当前真实接入的业务来源和导出对象，不能混入待规划对象。

## 本次补齐

- `GET /api/admin-config/export-center/options` 无参或仅按 `bizDomain` 查询时，默认只返回下载中心当前可见对象：
  - `memberProfile/memberAddress/memberCode/memberChange/memberBlacklist/memberAsset`
  - `couponInstance/issueFailure`
  - `thirdPartyUploadFailure/thirdPartyCouponCode`
- `objects[]` 增加 `downloadCenterVisible` 标记，前端可直接按该字段控制下载中心筛选项。
- 明确传 `exportObject` 时仍返回对应对象字段模板，便于后续业务页创建导出任务时复用字段定义。
- 当前页轻量导出不新增后端接口、不落库、不进入下载中心；后端只负责当前筛选全量、敏感或需留痕的导出任务。

2026-06-26 后续修正：最新契约 `export-download-backend-required-2026-06-26.md@707fb1fd1f` 已要求票务、商城、酒店和审计等已实现非订单对象也进入下载中心筛选项；订单明细和订单财务仍不进入系统下载中心，改由订单中心专项导出承接。

## 前端影响

- 下载中心筛选项应以 `options.objects[].downloadCenterVisible=true` 为准。
- 订单查询页“导出当前页”不调用后端导出任务接口，不应在下载中心出现任务。
- 订单明细、票务、商城、酒店、审计等对象如果业务页尚未接入，不应在下载中心筛选项中展示；后续具体业务页可按 `exportObject` 获取字段模板。

## 发布和验证

- 待发布模块：`admin-config`
- 本地验证：
  - `mvn -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- 本轮不部署；发布后需验证：
  - 登录态 `GET /api/admin-config/export-center/options` 只返回会员、券服务、三方券对象。
  - 登录态 `GET /api/admin-config/export-center/options?bizDomain=ticket` 返回空对象列表。
  - 登录态 `GET /api/admin-config/export-center/options?exportObject=ticketProduct` 仍返回票务商品字段模板。
