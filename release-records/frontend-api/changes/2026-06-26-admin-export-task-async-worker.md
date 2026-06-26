# 管理端导出任务创建接口异步化

日期：2026-06-26

影响端：后端管理平台、hkp-admin

## 背景

`hkp-admin@feature/admin-business-platform:docs/codex` 最新导出下载中心契约要求导出创建接口必须真正异步化：HTTP 创建请求只校验参数、保存任务、保存筛选和字段快照，并快速返回 `status=queued`；文件生成由后台任务执行，再流转为 `processing/finished/failed`。

此前部分接口虽然返回任务结构，但仍在创建请求内查询数据并写 CSV/XLSX，49 万会员导出会触发前端 15 秒超时。

## 后端变更

- 新增 admin-config 导出后台执行线程池和事务提交后调度器，避免后台线程读取未提交任务行。
- `POST /api/admin-config/members/exports`、`POST /api/admin-config/members/profiles/export`：
  - 创建时写入 `admin_member_export_task(status=queued)` 并快速返回。
  - 后台生成会员档案、地址、会员码、变更、黑名单和资产导出文件。
- `POST /api/admin-config/export-center/tasks`：
  - 非订单通用对象创建时写入 `admin_export_center_task(status=queued)` 并快速返回。
  - 后台查询票务、商城、酒店、审计等对象并生成文件。
  - 详情响应补充 `filtersSnapshot` 和 `columnsSnapshot`。
- `POST /api/admin-config/orders/reconciliation/export`：
  - 订单明细和财务对账导出创建时写入 `admin_order_export_task(status=queued)` 并快速返回。
  - 后台生成订单中心导出文件，仍不进入系统下载中心。
- `POST /api/admin-config/marketing/coupon-instances/export`、`POST /api/admin-config/marketing/issue-tasks/{id}/failures/export`：
  - 创建时写入 `admin_marketing_coupon_export_task(status=queued)`。
  - 后台生成券实例和发券失败行 CSV 文件。
- `POST /api/admin-config/marketing/third-party-coupon-uploads/{uploadRecordId}/failures/export`、`POST /api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes/export`：
  - 创建时写入 `admin_third_party_coupon_export_task(status=queued)`。
  - 后台生成失败行和码清单 CSV 文件。

## 前端影响

- 前端创建导出后不要等待创建接口直接返回 `downloadUrl`。
- 创建成功后根据 `taskId/exportId` 轮询下载中心或订单中心导出任务列表。
- `queued/processing` 下载仍返回文件未就绪业务错误；`finished` 后再下载文件。
- 不需要延长 HTTP timeout，也不要本地生成完整导出文件规避后端任务。
- 2026-06-26 后续补齐 NG 静态下载方案后，完成态任务会返回 `/ng/exports/...` 下载地址和 `fileSizeBytes/fileSize`，前端可用于下载进度条。

## 验证

- 本地 `admin-config -am compile` 通过。
- 首轮异步化复用现有导出任务表状态字段；2026-06-26 后续 NG 静态下载与文件大小补齐通过 `V63__extend_admin_export_file_size.sql` 新增 `file_size_bytes`。

## 待发布

- 需要发布 `admin-config`。
