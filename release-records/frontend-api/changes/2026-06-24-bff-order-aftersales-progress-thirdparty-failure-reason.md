# 小程序售后进度优先显示三方失败原因

- 日期：2026-06-24
- 影响端：小程序、hkp-mp
- 变更类型：行为修复/无新增路径/无字段新增

## 涉及接口

- `GET /api/bff/orders/{orderNo}/aftersales/progress`

## 背景

票务或其他三方链路在自动退款收口后，小程序售后进度页的 `reasonText` 仍优先显示前端提交的申请原因或默认文案“用户在小程序提交退款申请”。  
对于智游宝出票失败、深大单据补偿失败这类 UAT 真问题，前端无法直接看到真实失败原因，和后台订单时间线不一致。

## 后端调整

1. `order-service` 在读取订单详情时，会从以下现有运行时数据源反查真实失败原因，并回填到订单上下文：
   - `park_order_fulfillment.error_message`
   - `park_order_fulfillment.voucher_payload.description/message/error`
   - `park_order_status_event.event_payload.error/issueError/detail/message/remark/description`
   - `park_order_refund.thirdparty_payload.thirdparty.error/message/detail`
2. `bff` 读取售后进度时，原因优先级改为：
   - 订单上下文里的三方失败原因
   - 前端透传 `reasonText`
   - 订单原有售后/退款原因
   - 默认文案
3. 当命中三方失败原因时，进度首步文案改为 `失败原因：...`，不再显示 `申请原因：用户在小程序提交退款申请`。

## 前端影响

- 前端路径、请求参数和响应结构不变。
- `reasonText` 字段的语义收紧为“优先显示真实失败原因”。
- 票务自动退款、深大补偿失败这类终态售后单，前端无需再自己从后台时间线拼文案。

## UAT 验证建议

重点回归：

1. 智游宝出票失败后自动退款的票务单：
   - 后台时间线能看到 `ZHIYOUBAO_TICKET_ISSUE_FAILED` / `AUTO_REFUND_AFTER_TICKET_ISSUE_FAILED`
   - 小程序售后进度页应直接显示实际失败原因
2. 深大补偿失败或补偿跳过的单：
   - 后台时间线存在 `SHENDA_*` 事件
   - 小程序售后进度页应优先显示三方失败详情，而不是前端申请原因

## 本次定位样本

- UAT 订单：`TKT20260624162713B9581520`
- UAT 查询证据：
  - `park_order_fulfillment.error_message = 下单失败：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票`
  - `park_order_status_event.event_type in (FULFILLMENT_FAILED, AUTO_REFUND_AFTER_TICKET_ISSUE_FAILED, ZHIYOUBAO_TICKET_ISSUE_FAILED)`
  - `park_order_refund.thirdparty_payload.thirdparty.error = 下单失败：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票`

## 发布与验证

- 代码提交：`e07a73f fix(multi): 修复售后进度优先显示三方失败原因`
- 发布模块：`order,bff`
- 发布方式：服务器侧 Jenkins job shell fallback
- 健康检查：
  - `GET /bff/actuator/health` -> `200 UP`
  - `traceId=053f5df0f799448aab7013831e191521`
- 真实登录态样本：
  1. 智游宝出票失败自动退款单
     - `GET /api/bff/orders/TKT20260624162713B9581520/aftersales/progress?reasonText=用户在小程序提交退款申请`
     - 返回 `200 success=true`
     - `reasonText=下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票`
     - 首步进度文案：`失败原因：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票`
     - `traceId=4bb2247f05fd476398830eac6c22ab70`
  2. 深大补偿跳过退款单
     - `GET /api/bff/orders/HTL20260622012328B1012791/aftersales/progress?reasonText=用户在小程序提交退款申请`
     - 返回 `200 success=true`
     - `reasonText=深大未找到酒店测试商品编码，原单未入账，退款深大补偿跳过`
     - 首步进度文案：`失败原因：深大未找到酒店测试商品编码，原单未入账，退款深大补偿跳过`
     - `traceId=ad684d0c7e9f4535a9b9e10930de5c30`
