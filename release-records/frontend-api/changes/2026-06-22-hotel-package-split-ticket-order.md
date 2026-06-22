# 酒店套票支付后自动拆出门票子单

## 背景

- UAT 现有酒店套票价规 `rate_family_ticket_bundle`、`rate_suite_ticket_bundle` 已配置门票权益，但订单链路此前只会创建 `HOTEL` 主订单。
- 结果是酒店支付成功后只有酒店履约和深大上报，不会自动走票务履约，因此也不会生成门票票码或二维码。
- 当前需求是酒店套票支付完成后同时落两笔订单：
  - 1 笔 `HOTEL` 主订单
  - 1 笔系统自动创建的 `TICKET` 子订单

## 变更内容

1. `order-service` 在酒店订单支付成功、执行酒店履约前，会读取酒店房型价规中的 `benefitItems[]`：
   - 仅识别 `benefitType=ticket`
   - 使用 `productCode/skuId` 或 `linkedObjectId` 回退映射成真实票务商品
2. 若存在门票权益，后端自动创建一笔 `sceneType=TICKET` 子单：
   - `context.sourceSceneType=HOTEL`
   - `context.sourceOrderNo=<酒店主订单号>`
   - `payableAmountCent=0`
   - 使用系统内置 bypass 支付完成支付态推进
3. 子单创建后直接复用既有票务履约链路：
   - 生成票码实例
   - 走智游宝出票/退票
   - 产出门票二维码能力
4. 酒店主订单退款时：
   - 若关联门票子单已使用，整单退款会被阻断
   - 若门票未使用，后端先级联退款门票子单，再继续酒店主单退款
5. 直接对自动创建的门票子单发起退款会被拒绝：
   - `ORDER_REFUND_NOT_ALLOWED`
   - `酒店套票门票请在酒店订单发起退款`

## 数据规则

- `admin_hotel_rate_plan.benefit_items` 中的门票权益现在显式补齐：
  - 成人票：`productCode=10033`、`skuId=10033_standard`
  - 儿童票：`productCode=10035`、`skuId=10035_standard`
- 本次迁移覆盖：
  - `rate_family_ticket_bundle`
  - `rate_suite_ticket_bundle`
- 即使 UAT 迁移前只有 `linkedObjectId`，运行时代码仍保留：
  - `TICKET-HKP-DAY-ADULT -> 10033/10033_standard`
  - `TICKET-HKP-DAY-CHILD -> 10035/10035_standard`
  的回退映射，避免旧数据导致下单失败。

## 前端影响

- 前端酒店下单入参不变，仍只提交：
  - `sceneType=HOTEL`
  - `itemId=hotelId`
  - `skuId=ratePlanId`
  - `attributes.roomTypeId/checkInDate/checkOutDate`
- 前端不需要新增“门票套票子单”的创建、支付或确认逻辑。
- 订单中心、详情页如果后续要展示这笔门票子单，可通过后端子单 `context.sourceOrderNo` 关联酒店主单。

## 验证要点

1. 支付酒店套票后，数据库应同时出现：
   - 1 笔 `HTL...` 酒店主单
   - 1 笔 `TKT...` 门票子单，且 `contextPayload.sourceOrderNo=<HTL...>`
2. 门票子单应存在：
   - `park_order_fulfillment.fulfillment_type=TICKET`
   - `admin_ticket_instance` 或票务实例记录
   - 智游宝出票日志
3. 酒店主单仍应存在：
   - `HOTEL_BOOKING` 履约
   - 深大 `uploadBill` 成功记录
4. 退款酒店主单时：
   - 未用票：级联退子票，再退酒店
   - 已用票：阻断整单退款

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-order-service,hellokitty-park-admin-config-service -am compile`

## UAT 验证建议

1. 选 `rate_suite_ticket_bundle / 花园套房乐园套票` 重新支付下单。
2. 回查酒店主单对应是否新增：
   - `TKT...` 子单
   - 门票票码实例
   - 智游宝出票成功日志
3. 对酒店主单发起退款，确认：
   - 门票子单自动退款
   - 酒店主单继续走深大退款
