# 酒店套票门票子单开关默认关闭

## 背景

- UAT 现有酒店套票价规 `rate_family_ticket_bundle`、`rate_suite_ticket_bundle` 已配置门票权益，但订单链路此前只会创建 `HOTEL` 主订单。
- 结果是酒店支付成功后只有酒店履约和深大上报，不会自动走票务履约，因此也不会生成门票票码或二维码。
- 业务最新确认：当前酒店套票只需要推送深大，不需要调用智游宝；门票子单能力要保留，但必须挂运行时开关，默认关闭，等后续业务真正接入时再开启。

## 变更内容

1. `order-service` 在酒店订单支付成功、执行酒店履约前，会读取酒店房型价规中的 `benefitItems[]`：
   - 仅识别 `benefitType=ticket`
   - 使用 `productCode/skuId` 或 `linkedObjectId` 回退映射成真实票务商品
2. 新增运行时开关：
   - `hellokitty.order.hotel-package.ticket-order-enabled`
   - 默认值：`false`
   - 当前 UAT：关闭
3. 仅当开关开启且存在门票权益时，后端才自动创建一笔 `sceneType=TICKET` 子单：
   - `context.sourceSceneType=HOTEL`
   - `context.sourceOrderNo=<酒店主订单号>`
   - `payableAmountCent=0`
   - 使用系统内置 bypass 支付完成支付态推进
4. 开关开启时，子单创建后直接复用既有票务履约链路：
   - 生成票码实例
   - 走智游宝出票/退票
   - 产出门票二维码能力
5. 开关关闭时：
   - 酒店主订单只继续走 `HOTEL_BOOKING`
   - 只推送深大 `uploadBill`
   - 不创建 `TICKET` 子单
   - 不调用智游宝
6. 仅当开关开启时，酒店主订单退款才会：
   - 若关联门票子单已使用，整单退款会被阻断
   - 若门票未使用，后端先级联退款门票子单，再继续酒店主单退款
7. 直接对自动创建的门票子单发起退款会被拒绝：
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
- 当前 UAT 开关关闭，前端下单、支付、订单详情都会只看到酒店主单。
- 订单中心、详情页如果后续要展示这笔门票子单，可在业务开启开关后通过后端子单 `context.sourceOrderNo` 关联酒店主单。

## 验证要点

1. 当前 UAT 开关关闭时，支付酒店套票后数据库只应出现：
   - 1 笔 `HTL...` 酒店主单
   - 不新增 `TKT...` 门票子单
2. 当前 UAT 开关关闭时，酒店主单仍应存在：
   - `HOTEL_BOOKING` 履约
   - 深大 `uploadBill` 成功记录
3. 若后续业务开启开关，再回归验证：
   - `HTL...` 主单 + `TKT...` 子单
   - `park_order_fulfillment.fulfillment_type=TICKET`
   - `admin_ticket_instance` 或票务实例记录
   - 智游宝出票日志
4. 开关开启后的退款链路：
   - 未用票：级联退子票，再退酒店
   - 已用票：阻断整单退款

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-order-service,hellokitty-park-admin-config-service -am compile`

## UAT 验证结果

1. 当前 UAT 保持 `hellokitty.order.hotel-package.ticket-order-enabled=false`。
2. 使用酒店套票 `rate_suite_ticket_bundle / 花园套房乐园套票` 做了实单验证：
   - 酒店主单：`HTL202606221924279AE0EC5F`
   - 主单支付推进后状态：`WAIT_USE`
   - 未生成任何 `sceneType=TICKET` 子单
   - 酒店履约：`HOTEL_BOOKING` 成功
   - 三方调用：仅有 1 条深大 `uploadBill` 成功记录
   - 未出现智游宝出票调用
3. 为避免留下测试脏单，同单已做退款收口：
   - 退款单：`RF202606221949328939C47C`
   - 主单状态：`REFUNDED`
   - 库存锁状态：`REFUNDED`
   - 深大退款上报成功
   - 智游宝退款状态：`SKIPPED`
4. 若后续业务确认接入智游宝，再打开开关并回归：
   - 自动拆单
   - 智游宝出票
   - 级联退款
