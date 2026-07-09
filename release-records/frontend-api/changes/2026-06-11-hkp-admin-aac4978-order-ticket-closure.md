# hkp-admin aac4978 订单和票务工单处理闭环

- 日期：2026-06-11
- 影响端：后端管理平台
- 来源：hkp-admin `aac4978775784b2b9dd7b4825687cc3df38c0b51`，提交说明“完善票务与订单中心管理后台”
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

本次按 hkp-admin 正式工单补齐前端新增调用路径，避免页面停留在 404、500 或假成功：

- 新增订单风险列表：`GET /api/admin-config/orders/risks`，当前无风险落库表，返回 `PageResult(total=0,list=[])`。
- 新增订单风险处理新路径：`PATCH /api/admin-config/orders/risks/{riskId}`，当前无风险落库表，返回 `ADMIN_ORDER_RISK_STORAGE_REQUIRED`。
- 新增订单对账导出任务列表：`GET /api/admin-config/orders/reconciliation/export-tasks`，当前无导出任务表，返回 `PageResult(total=0,list=[])`。
- 新增订单对账导出任务下载：`GET /api/admin-config/orders/reconciliation/export-tasks/{taskId}/download`，当前无导出任务表和文件存储链路，返回 `ADMIN_ORDER_EXPORT_TASK_STORAGE_REQUIRED`。
- 修复订单票务履约接口依赖表：在 admin-config Flyway 中补 `park_order_fulfillment`，避免 UAT 查询 `/orders/fulfillment/ticket-verifications` 因缺表 500。
- 新增票码实例列表：`GET /api/admin-config/ticket/instances`，当前无完整票码生命周期表，返回 `PageResult(total=0,list=[])`。
- 新增票码实例详情、作废、补发路径，分别返回 `ADMIN_TICKET_INSTANCE_STORAGE_REQUIRED`，不伪造业务成功。
- 新增已发布票务商品正文锁：`PUT /api/admin-config/ticket/products/{id}` 遇到 `publishStatus=published` 返回 `TICKET_PRODUCT_PUBLISHED_LOCKED`；价格库存仍走 `/ticket/inventory/**`。

## 前端影响

- hkp-admin `src/services/order.ts` 中正式调用的 `/orders/risks`、`/orders/reconciliation/export-tasks` 已有后端路由。
- hkp-admin `src/services/ticket.ts` 中正式调用的 `/ticket/instances`、作废和补发路径已可到达后端。
- 空态接口返回标准 `PageResult`，前端可直接展示空列表，不需要兜底 mock。
- 写动作当前仍受数据库能力限制，前端按稳定业务错误码展示“暂未开通/需后端接力”即可，不能按成功处理。
- 已发布票务商品只允许维护库存价格，不允许改商品正文；前端编辑页遇到 `TICKET_PRODUCT_PUBLISHED_LOCKED` 应提示先下线。

## 数据库

- 新增 `V30__extend_admin_order_ticket_contract_aac4978.sql`。
- `park_order_fulfillment` 采用 `CREATE TABLE IF NOT EXISTS`，若订单服务已先创建则无损跳过。
- 同步写入新增 API 权限记录并授权 `SUPER_ADMIN`。

## 鉴权

- 管理端继续使用 `Authorization: Bearer <accessToken>`。
- 新增订单风险接口权限：`API_ADMIN_ORDER_RISK_READ`、`API_ADMIN_ORDER_RISK_UPDATE`。
- 新增导出任务接口权限：`API_ADMIN_ORDER_EXPORT_TASK_READ`、`API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD`。
- 新增票码实例接口权限：`API_ADMIN_TICKET_INSTANCE_READ`、`API_ADMIN_TICKET_INSTANCE_DETAIL`、`API_ADMIN_TICKET_INSTANCE_VOID`、`API_ADMIN_TICKET_INSTANCE_RESEND`。

## 本地验证

- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。

## 发布状态

- 后端提交：`7b00345 feat(admin-config): 补齐订单票务工单路径`。
- 推送分支：`uat`。
- UAT 发布：服务器侧 Jenkins job shell fallback 发布 `admin-config`。该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- 服务器侧构建：`hellokitty-park-admin-config-service` Maven `BUILD SUCCESS`。
- 进程状态：`hellokitty-admin-config` 已重启并处于 `RUNNING`，health 返回 `status=UP`。
- UAT DB：发布脚本未自动跑 Flyway；已按本迁移文件在 UAT 手动执行幂等 V30，结果为建表/索引成功、8 个 API 权限和 8 个 SUPER_ADMIN 授权写入成功。
- DB 复查：`park_order_fulfillment` 表存在；关键列 `fulfillment_no/order_no/line_no/scene_type/fulfillment_status/voucher_code` 存在；新增 API 权限记录数为 8。

## UAT 回测

- `GET /api/admin-config/status`：`200 OK`，`data.status=UP`，traceId=`dc32d31423034042a0e37f35bc1ba517`。
- 匿名 `GET /api/admin-config/orders/risks?page=1&pageSize=20`：`401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`bfce6a69c8f2462b89b8c6f0b9c2c066`。
- 登录态内网 `GET /api/admin-config/orders/risks?page=1&pageSize=20`：`200 OK`，`PageResult(total=0,list=[])`。
- 登录态内网 `GET /api/admin-config/orders/reconciliation/export-tasks?page=1&pageSize=20`：`200 OK`，`PageResult(total=0,list=[])`。
- 登录态内网 `GET /api/admin-config/orders/fulfillment/ticket-verifications?page=1&pageSize=20`：`200 OK`，`PageResult(total=0,list=[])`。
- 登录态内网 `GET /api/admin-config/ticket/instances?page=1&pageSize=20`：`200 OK`，`PageResult(total=0,list=[])`。
- 登录态内网 `PATCH /api/admin-config/orders/risks/RISK-TEST`：`400 ADMIN_ORDER_RISK_STORAGE_REQUIRED`。
- 登录态内网 `GET /api/admin-config/orders/reconciliation/export-tasks/TASK-TEST/download`：`400 ADMIN_ORDER_EXPORT_TASK_STORAGE_REQUIRED`。
- 登录态内网 `GET /api/admin-config/ticket/instances/TICKET-TEST`：`400 ADMIN_TICKET_INSTANCE_STORAGE_REQUIRED`。
- 登录态内网 `POST /api/admin-config/ticket/instances/TICKET-TEST/void`：`400 ADMIN_TICKET_INSTANCE_STORAGE_REQUIRED`。
- 登录态内网 `POST /api/admin-config/ticket/instances/TICKET-TEST/resend`：`400 ADMIN_TICKET_INSTANCE_STORAGE_REQUIRED`。
