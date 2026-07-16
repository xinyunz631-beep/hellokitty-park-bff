# 小程序退单提前通知智游宝，支付退款仍由后台审核

- 日期：2026-07-15
- 影响端：小程序、后端管理平台
- 变更类型：退款审核流程、智游宝退票回调、来源枚举展示
- 小程序接口：`POST /api/bff/orders/{orderNo}/refunds`
- 管理端接口：`PATCH /api/admin-config/orders/aftersales/{id}/audit`
- 订单域内部接口：`POST /api/order/orders/{orderNo}/refunds`

## 行为口径

- 小程序提交退款后只创建 `pendingReview` 售后申请，不调用微信退款。
- 售后申请事务提交后立即调用智游宝退票；智游宝失败只记日志，不创建补偿任务，也不改变待审核状态。
- 后台审核通过后再次幂等调用智游宝退票，并调用微信退款。
- 后台审核阶段智游宝退票失败时继续微信退款，不返回警告、不创建补偿任务、不影响最终退款结果。
- 订单和售后退款最终结果以微信支付退款为准；微信退款成功后订单进入 `REFUNDED/PART_REFUNDED`。
- 微信退款失败或处理中时，订单保持 `REFUNDING`；智游宝退票回调不得提前完成订单财务退款。

## 智游宝回调

- `/api/thirdparty/zhiyoubao/callback/order-status` 同时接收核销和退票回调。
- 生产回调中 `status=cancel, returnNum>0` 表示退票，不再按普通取消处理。
- `returnNum > 0` 优先识别为 `TICKET_RETURN`；`checkNum/usedNum > 0` 识别为 `TICKET_VERIFY`。
- 退票回调只关闭智游宝履约和本地票实例，订单财务状态与 `refund_status` 保持不变，等待后台审核及微信退款结果。

## 来源枚举

- `MINI_PROGRAM`：小程序退单申请。
- `ADMIN`：后台退单。
- `ZHIYOUBAO`：智游宝退单。
- 智游宝退票事件操作方为 `THIRDPARTY`，后台统一显示为“三方系统”。
- 展示文案来自公共枚举并写入事件 `eventName/refundSourceDisplay`，不由前端自行判断。

## 接口兼容性

- 接口路径和请求体不变，正常退款响应结构保持兼容。
- BFF 不新增对 admin-config 的调用。
- 小程序和 APK 不需要升级。
- 删除本链路的 `thirdpartyCompensationRequired`、`thirdpartyRefundWarning` 和 `warnings` 警告字段。

## 发布

- 需要发布：`hellokitty-park-order-service`、`hellokitty-park-thirdparty-service`、`hellokitty-park-admin-config-service`。
- 建议发布顺序：order-service、thirdparty-service、admin-config-service。
- `hellokitty-park-bff-service`、小程序和 APK 无代码变更。
- 不需要数据库迁移。

## 验证

- `OrderRefundEnumTest`：3 个用例通过，0 失败、0 错误。
- `ZhiyoubaoCallbackControllerTest`：1 个用例通过，0 失败、0 错误。
- `UnifiedOrderServiceTest`：65 个用例通过，0 失败、0 错误。
- 四个受影响模块主代码编译通过。
- `admin-config-service` 全量测试源码存在 31 处历史编译错误，本次展示映射测试未能通过 Maven testCompile；主代码编译已通过。
- 覆盖小程序退票成功/失败均保持待审核、后台忽略智游宝失败后继续微信退款、`cancel + returnNum=1` 退票回调、退票回调不提前完成财务退款。
