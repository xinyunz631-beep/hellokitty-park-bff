# 后台票务单补齐智游宝票码实例与核销流水同单事实

- 日期：2026-06-22
- 分支：uat
- 提交：`4ac97c5`、`6b01873`、`ac10234`
- 发布环境：UAT
- 影响端：后端管理平台
- 变更类型：行为变更

## 变更摘要

非 `LOCAL fastPass` 的智游宝票务单在出票成功后，`order-service` 现在会同步写入 `admin_ticket_instance` 和 `admin_ticket_instance_operation_log`，并在智游宝主动查单或状态回调时薄回写票码实例状态与基础核销流水，方便 `admin-config` 用同一 `orderNo/ticketNo` 查到真实票码事实。

## 涉及页面

- 后台票务实例：
  - `GET /api/admin-config/ticket/instances`
  - `GET /api/admin-config/ticket/instances/{ticketNo}`
- 后台票务核销流水：
  - `GET /api/admin-config/ticket/verifications`
- 后台订单履约相关视图：
  - `GET /api/admin-config/orders/fulfillment/ticket-verifications`
  - 订单中心同单履约/票码联查视图

## 本次补齐内容

- 智游宝出票成功后：
  - 继续写 `park_order_fulfillment`
  - 额外补写一条 `admin_ticket_instance`
  - 额外补写一条 `issue` 类型的 `admin_ticket_instance_operation_log`
- 智游宝主动查单或状态回调后：
  - 按已有订单状态机把票码实例薄回写到 `unused/partiallyUsed/used/refunded/voided`
  - 同步 `used_times/remaining_use_times/refund_status`
  - 有核销增量时补 `verify` 流水；仅状态同步但无新增核销时补 `sync` 流水

## 前端/管理端影响

- `admin-config` 现有读取接口路径、请求参数和返回外层结构不变。
- 管理端不需要改接口调用方式。
- 同单订单号或票码号现在应能在后台看到：
  - 票码实例
  - 基础出票流水
  - 基础核销/同步流水

## 兼容说明

- 本次只处理非 `LOCAL fastPass` 的智游宝票务单。
- 没有扩审核流、独立渠道映射、库存批量等历史问题。
- 没有大改 admin-config 读取逻辑，只补齐 `order-service` 同步事实。

## 本地验证

- 请求：
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -DskipTests compile`
- 结果：
  - 初次票务实例同步提交为 `4ac97c5`
  - 后续旧窗口误将 `origin/uat` 推到缺失 `OrderPromotionClient.refundReturnCoupons(...)` 的坏头 `da803b8`
  - `6b01873` 已补回缺失客户端方法，`ac10234` 追加 `UnifiedOrderServiceTest` 补强；`compile` 与定向 `test` 均通过
  - `2026-06-22` 已通过服务器侧 Jenkins job shell fallback 单独补发 `order`，把在线运行与 `origin/uat` 重新对齐
  - 外部 `GET /bff/actuator/health` 返回 `200 UP`，`traceId=4195a3fcf622480cb6ad3a2ea04e1289`
  - 匿名 `GET /api/bff/orders?sceneType=ALL&page=1&size=10` 返回 `401 AUTH_TOKEN_MISSING` 而非 `500`，`traceId=9365295034a04df4bee7025f05ffdcd4`
  - 当前缺的仍是真实同单 `orderNo/ticketNo` 业务样本回读，不是后端接口缺失
