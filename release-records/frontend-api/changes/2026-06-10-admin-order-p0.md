# 管理后台订单中心 P0 接口补齐

- 日期：2026-06-10
- 影响端：后端管理平台
- 来源：hkp-admin `fbfd4973e763d9d155764dfc58f74562ce7e83ed` 订单中心契约
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

本次在订单中心后端补齐 P0 可安全实现部分：

- 四个现有列表接口新增分钟级 `startAt/endAt` 并在 Mapper 层真实过滤：
  - `GET /api/admin-config/orders`：按 `park_order.created_at`。
  - `GET /api/admin-config/orders/aftersales`：按 `admin_order_aftersale.created_at`。
  - `GET /api/admin-config/orders/logistics`：按 `admin_order_logistics.updated_at`。
  - `GET /api/admin-config/orders/reviews`：按 `admin_order_review.created_at`。
- 新增 `GET /api/admin-config/orders/workbench`，实时聚合待支付、售后、履约、评价、风险待办和收退款汇总。
- 新增 `GET /api/admin-config/orders/{id}/timeline`，聚合订单、支付、退款、售后、物流、评价和履约事件。
- 新增 `POST /api/admin-config/orders/{id}/remark`，真实写入 `park_order.remark` 最新运营备注。
- 新增 `GET /api/admin-config/orders/reconciliation`，基于 `park_order` 和 `park_order_refund` 返回对账行。
- 新增 `GET /api/admin-config/orders/fulfillment/ticket-verifications`，基于 `park_order_fulfillment` 返回票务履约状态。
- 新增 `GET /api/admin-config/orders/fulfillment/hotel-stays`，基于酒店订单明细属性返回入住履约记录。

## 明确差异

- `PATCH /api/admin-config/orders/{id}/risk` 已声明接口，但当前缺少订单风险落库表，返回 `ADMIN_ORDER_RISK_STORAGE_REQUIRED`，不会伪造处理成功。
- `POST /api/admin-config/orders/reconciliation/export` 已声明接口，但当前缺少导出任务表和文件存储链路，返回 `ADMIN_ORDER_EXPORT_TASK_STORAGE_REQUIRED`。
- `POST /api/admin-config/orders/{id}/remark` 只支持写入最新备注；非空 `tags` 返回 `ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED`，备注历史和标签需要数据库接力。
- 票务履约接口使用现有 `park_order_fulfillment`，不是完整票码实例表；完整票码生命周期、闸机核销明细仍需订单/票务数据库接力。

## 前端影响

- hkp-admin 已透传 `startAt/endAt` 的订单中心列表可以直接接入真实后端过滤。
- 工作台、时间线、对账列表、票务履约和酒店入住履约可按新增接口恢复真实读取。
- 风险处理、对账导出、备注标签需要前端按业务错误做禁用或提示，直到后续数据库任务完成。

## 鉴权

- 管理端继续使用 `Authorization: Bearer <accessToken>`。
- 读接口沿用 `API_ADMIN_ORDER_READ`。
- 写接口沿用 `API_ADMIN_ORDER_OPERATION`。
- 对账导出后续建议新增独立 `API_ADMIN_ORDER_EXPORT`。

## 本地验证

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`：通过。
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=OrderAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`：通过。
- `xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/OrderAdminMapper.xml`：通过。

## 发布状态

- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，提交 `9568edc`，模块 `admin-config,bff`。该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- 服务器侧构建：`hellokitty-park-admin-config-service` 和 `hellokitty-park-bff-service` Maven `BUILD SUCCESS`。
- 进程状态：`hellokitty-admin-config`、`hellokitty-bff` 已重启并处于 `RUNNING`，内网 health 均返回 `status=UP`。
- UAT 外部健康检查：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 OK`、`data.status=UP`，traceId=`e4b61e5539af4a5f8de3216334f14893`。
- UAT 鉴权边界：匿名 `GET /api/admin-config/orders/workbench` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`c3d4462ed45d42ceb15b6fd2457ac36b`。
- 受保护订单接口未使用控制台登录态做 200 回读；后续测试验证攻城狮需用管理端 token 覆盖四个列表 `startAt/endAt`、工作台、时间线、对账和履约空态/有数据。
