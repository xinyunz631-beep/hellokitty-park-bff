# 智游宝有效门票出票后发送短信

## 问题

- 智游宝 `SEND_CODE_REQ` 出票成功后，订单服务只落票实例、履约单和 `WAIT_USE` 状态，没有显式调用 `SEND_SM_REQ`。
- `ZhiyoubaoGatewayClient` 已有底层 `sendSms` 方法，但 thirdparty-service、order-service 均未暴露调用入口，也没有业务调用点。
- 智游宝接口指南要求短信请求使用分销商主订单编码；`tplCode` 可不填，不填时使用默认短信模板。

## 生产快速验证

- 2026-07-14 对主订单 `TKT2026071416401027085222W` 使用默认模板模拟发送一次，智游宝返回 `SEND_SM_RES / code=0 / 成功`。
- 2026-07-14 对主订单 `TKT2026071417002034385222N` 使用默认模板模拟发送一次，智游宝返回 `SEND_SM_RES / code=0 / 成功`。
- 两次验证均只发送一次，接收手机号仅按 `134****6732` 脱敏核对；未输出供应商账号、私钥、签名或完整 XML。

## 变更

- thirdparty-service 新增内部接口：
  - `POST /api/thirdparty/order/zhiyoubao/orders/{orderCode}/sms`
  - 可选参数 `templateCode`；未传时 XML 完全省略 `tplCode`，使用智游宝默认模板。
- order-service 的 Feign、三方调用服务和内部 Controller 补齐对应短信代理接口。
- 所有走智游宝且出票成功的有效门票，在票实例、履约状态和主订单 `WAIT_USE` 状态事务提交后，以主订单号调用一次 `SEND_SM_REQ`。
- 同一主订单包含多张有效智游宝票时只发送一次，不按票实例重复发送。
- 智游宝短信返回非 `0`、空响应或调用异常时只记录告警；不回滚出票、不把有效票改为失败，也不触发退款或退券。

## 兼容性

- 智游宝出票失败、响应缺少子订单或没有有效智游宝票时不发送短信。
- 年卡、本地快速通等非智游宝履约不进入该短信链路。
- 未新增数据库字段或迁移，不改变小程序订单接口字段。

## 验证

- `ZhiyoubaoGatewayClientSmsTest` 覆盖默认模板省略 `tplCode`、指定模板携带 `tplCode`。
- `UnifiedOrderServiceTest` 覆盖有效智游宝票出票后发送一次短信、出票失败或响应不完整时不发送短信，以及短信异常不影响 `WAIT_USE`、不触发退款。
- `mvn -q -pl hellokitty-park-thirdparty-service,hellokitty-park-order-service -am test`：通过。
- `git diff --check`：通过。

## 发布模块

- `hellokitty-park-thirdparty-service`
- `hellokitty-park-order-service`
