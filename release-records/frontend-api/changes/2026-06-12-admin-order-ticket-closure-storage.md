# admin-config 订单票务闭环存储收尾

- 日期：2026-06-12
- 影响端：后端管理平台
- 来源：hkp-admin `b8c9e43966a0693679939b753245e6e108985ed9`，提交说明“完善票务订单闭环接口适配”
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

本次接续 V32 `V32__create_admin_order_ticket_closure_storage.sql`，把 2026-06-11 仍返回空态或存储缺口错误的 P0 闭环接口改为真实落库读写：

- `GET /api/admin-config/orders/risks` 读取 `admin_order_risk`，支持 `keyword/businessType/riskLevel/riskStatus/startAt/endAt`。
- `PATCH /api/admin-config/orders/risks/{riskId}` 更新 `riskStatus/processor/handleRemark/handledAt`，返回更新后的 `OrderRiskRecord`。
- `POST /api/admin-config/orders/reconciliation/export` 接收 `{ filters, columns?, exportFormat }`，创建 `admin_order_export_task` queued 任务；`downloadUrl/filePath` 初始为空，不伪造真实文件。
- `GET /api/admin-config/orders/reconciliation/export-tasks` 读取导出任务，支持 `keyword/status/startAt/endAt`。
- `GET /api/admin-config/orders/reconciliation/export-tasks/{taskId}/download` 只返回已存在的 `downloadUrl`；任务未生成文件时返回 `ADMIN_ORDER_EXPORT_TASK_FILE_NOT_READY`。
- `GET /api/admin-config/ticket/instances` 读取 `admin_ticket_instance`，支持票码、订单、商品和状态筛选。
- `GET /api/admin-config/ticket/instances/{ticketNo}` 返回票码详情并附带 `operationLogs`。
- `POST /api/admin-config/ticket/instances/{ticketNo}/void` 将票码更新为 `voided`、清零剩余次数，并写入 `admin_ticket_instance_operation_log`。
- `POST /api/admin-config/ticket/instances/{ticketNo}/resend` 更新补发时间和次数，并写入操作日志；不伪造三方触达结果。

## 前端影响

- hkp-admin `b8c9e43` 新增的风险和导出任务时间范围透传已被后端接收，`startAt/endAt` 使用分钟级 `yyyy-MM-dd HH:mm`。
- 导出创建成功后状态为 `queued`，前端应展示“已提交/排队中”；下载按钮在 `downloadUrl` 为空时仍需按后端业务错误提示“文件暂未生成”。
- 票码详情现在必须从详情接口读取，后端不再返回 `ADMIN_TICKET_INSTANCE_STORAGE_REQUIRED` 作为存储缺口。
- 作废请求必须提交 `reason`；后端会记录操作流水，返回更新后的票码实例。
- 管理端鉴权仍由 admin gateway/console 权限层处理，继续使用 `Authorization: Bearer <accessToken>`。

## 未做范围

以下按本次 P1 明确不做，仅保留待补说明：

- 订单备注历史和 `tags` 深度落库。
- 票务审核流 `submit-review/audits/approve/reject`。
- 原生票务核销流水 `/ticket/verifications`。
- 票务商品结构化字段深度落库。
- 导出文件真实生成、上传和下载地址回填 worker。

## 本地验证

- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-admin-config-service -am -Dtest=OrderAdminRepositoryTest,TicketAdminRepositoryTest test`：通过。

## 发布状态

- 本地收尾完成，尚未发布 UAT。
- 发布前需要确认 V32 已随 admin-config Flyway 或发布前数据库步骤执行。
