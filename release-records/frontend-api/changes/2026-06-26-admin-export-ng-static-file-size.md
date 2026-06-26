# 管理端导出文件改为 NG 静态下载并返回文件大小

日期：2026-06-26

影响端：后端管理平台、hkp-admin

## 背景

管理端导出任务已经改为异步创建。下载链路继续走后端 `/file` 文件流会让前端难以拿到完整文件大小，也不符合导出文件统一由 NG 静态目录承载的运维方案。

本次按产品方案调整：后台生成的导出文件统一写入 NG 静态下载目录，任务列表、详情和下载信息返回文件字节数，前端可以用 `fileSizeBytes/fileSize` 作为下载进度条总大小。

## 后端变更

- 新增统一导出文件存储 `AdminExportFileStorage`，默认使用 `hellokitty.admin.file-storage.root-directory=/opt/hellokitty-park/static/ng` 和 `hellokitty.admin.file-storage.public-base-url=https://hellokitty-uat.yoursite.xin/ng`。
- 导出文件按业务分类写入 `exports/{category}/yyyy/MM/dd/`：
  - 通用下载中心：`exports/admin-export-center/...`
  - 会员导出：`exports/member-exports/...`
  - 订单中心导出：`exports/order-exports/...`
  - 营销券导出：`exports/marketing-coupon-exports/...`
  - 三方券导出：`exports/third-party-coupon-exports/...`
- 导出任务完成后回填 `downloadUrl/filePath/fileSizeBytes/status=finished`，`downloadUrl` 为 NG 静态文件 URL。
- `/file` 文件流端点保留兼容，但前端主链路应优先使用任务返回的 `downloadUrl`。
- 新增 Flyway `V63__extend_admin_export_file_size.sql`，给以下任务表补 `file_size_bytes`：
  - `admin_export_center_task`
  - `admin_member_export_task`
  - `admin_order_export_task`
  - `admin_marketing_coupon_export_task`
  - `admin_third_party_coupon_export_task`

## 前端影响

- 创建导出仍快速返回 `queued`，前端继续轮询任务列表或详情。
- 任务列表、详情和下载响应完成态返回 `downloadUrl/fileSizeBytes/fileSize`。
- `queued/processing/failed` 任务的 `fileSizeBytes/fileSize` 可能为空，只有 `finished` 后可作为下载进度总大小。
- 前端下载时直接使用 `downloadUrl` 指向的 `/ng/exports/...` 静态文件；除兼容旧逻辑外，不再优先请求后端 `/file`。

## 验证

- 本地 `admin-config -am compile` 通过。
- 定向仓储单测执行到 `testCompile` 阶段被既有测试源码缺失符号阻断，阻断类包括 `InternalMiniProgramTicketControllerTest`、`CouponVerificationServiceTest`、`TicketAdminRepositoryTest`，非本次导出主代码编译失败。

## 待发布

- 需要发布 `admin-config`。
- 发布前需要确认生产两台承接 `/ng/` 的服务器共用或同步 `/opt/hellokitty-park/static/ng`；否则导出任务在 A 机生成文件后，前端静态下载请求落到 B 机会出现 404。
- 发布后需要确认 NG 已开放 `/ng/exports/` 静态目录访问，并且两台生产服务器均能回读同一个导出文件。
