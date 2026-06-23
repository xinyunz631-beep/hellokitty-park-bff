# 后台票务单补齐智游宝票码实例与核销流水同单事实

- 日期：2026-06-22
- 分支：uat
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

- 计划执行：
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -DskipTests compile`
