# 核券系统记录按单日查询并展示退款终态

## 变更信息

- 日期：2026-07-14
- 影响端：核券系统 APK
- 影响接口：`GET /api/bff/verifier/ticket-verifications`
- 需要发布：`order-service`、`bff-service`

## 问题

核券系统记录页原来只传 `deviceNo/page/pageSize`，每次读取最近 100 条核销流水，没有日期条件。
记录状态只读取历史 `verify` 操作日志；票码核销后即使订单随后完成退款，历史日志仍是
`operation_status=success`，因此 APK 继续显示“已核销”。

生产只读核对票码 `TK202607141501311079J2223`：

- 2026-07-14 15:02:19 核销成功；
- 2026-07-14 15:10:50 订单退款成功；
- 票实例因已经使用仍保留 `status=used`；
- 订单、退款状态及该票码对应履约均已为 `REFUNDED`。

因此记录当前状态不能只读取历史核销日志或票实例，必须结合票码履约和订单退款终态。

## 接口契约

请求新增可选参数：

```text
verificationDate=YYYY-MM-DD
```

- 未传时按 `Asia/Shanghai` 当天查询；
- 只接受一个日期，不提供起止区间，APK 不能跨日查询；
- SQL 使用 `operated_at >= 当日 00:00` 且 `operated_at < 次日 00:00` 的半开区间。

票码核销响应新增：

```json
{
  "status": "SUCCESS",
  "effectiveStatus": "REFUNDED"
}
```

- `status`：保留当次核销操作结果，兼容旧 APK；
- `effectiveStatus`：当前业务有效状态，新 APK 使用 `effectiveStatus ?: status`；
- 精确票码履约、订单状态或退款状态为 `REFUNDED` 时返回 `REFUNDED`；
- 未退款时继续返回原核销结果，票实例已作废或过期时分别返回 `VOIDED/EXPIRED`。

## APK 对接

- 记录页默认选中当天并传 `verificationDate`；
- 日期选择器一次只选择一天；
- `effectiveStatus=REFUNDED` 显示“已退单”，不得继续显示“已核销”；
- 旧接口字段和核销请求体不变，无需修改扫码核销流程。

## 本地验证

- `TicketRuntimeRepositoryVerificationStatusTest`：覆盖已使用后退款、精确履约退款、未退款核销三种状态；
- `TicketRuntimeMapperXmlTest`：覆盖单日半开区间和退款事实关联；
- `BffTicketVerificationControllerTest`：覆盖 `verificationDate` 向订单服务透传；
- `order-service` 全量 74 个测试通过，`bff-service` 本次定向测试通过，两个模块编译通过；
- `bff-service` 全量仍有 2 个订单中心旧断言失败，已在干净 `origin/uat` 同提交复现，和本次核销接口无关；
- 使用生产只读数据执行新 SQL，目标记录命中 `order/fulfillment=REFUNDED`。

## 发布后验证

1. 发布 `order-service`、`bff-service`；
2. 用新 APK 查询 2026-07-14；
3. 确认目标票码显示“已退单”；
4. 切换前一天和后一天，确认每次只返回所选单日记录。
