# BFF 票务订单改为智游宝唯一来源

- 日期：2026-06-12
- 影响端：小程序、订单服务、三方对接服务
- 变更类型：三方边界调整、响应字段新增、稳定错误码新增
- 前端涉及接口：`/api/bff/orders/**`
- 内部涉及接口：`/api/order/thirdparty/zhiyoubao/callback/order-status`，仅供 thirdparty-service 回调 order-service；小程序前端不直接调用。

## 业务边界

- 票务订单、票务二维码/票码生成、票务使用状态回调、票务取消和退票只调用智游宝，不再调用深大。
- 商城、酒店、CRM 券仍保留深大边界，后续定稿参考项目内三方文档：
  - `docs/thirdparty/vendor-specs/zhiyoubao-api-guide.pdf`
  - `docs/thirdparty/vendor-specs/shenda-basic-data-api-v1.0.doc`
  - `docs/thirdparty/vendor-specs/shenda-retail-bill-upload-api-v1.0.doc`
  - `docs/thirdparty/vendor-specs/shenda-system-api-v1.6.docx`
  - `docs/thirdparty/vendor-specs/README.md`

## 前端影响

- `BffOrderView` 新增 `ticketVouchers`。仅票务订单有值，列表页不会主动补查智游宝二维码；订单详情会在本地履约 payload 缺二维码时调用智游宝二维码查询并回填。
- `ticketVouchers[]` 字段：`source`、`orderCode`、`subOrderCode`、`ticketCode`、`voucherCode`、`codeImage`、`qrImage`、`qrCodeUrl`、`ticketStatus`、`usedNum`、`totalNum`、`rawFields`。
- 小程序不要按本地规则拼门票二维码。二维码/票码只使用智游宝返回的 `codeImage/qrImage/qrCodeUrl/ticketCode/voucherCode`。
- 智游宝未返回可用二维码时，订单详情返回稳定业务错误 `ORDER_ZHIYOUBAO_CODE_IMAGE_UNAVAILABLE`，前端展示“门票二维码生成中/请稍后重试”等业务态，不自行造码。

## 后端行为

- 票务支付后：order-service 保留智游宝发码/出票；`TICKET` 场景不再调用深大 `uploadBill`。商城、酒店继续保留现有深大单据上报。
- 票务退款：`TICKET` 场景只走智游宝退票、支付退款、本地库存锁/履约/订单状态更新；退款 payload 不再包含 `shenda`，不调用 `shenda.refundBill`。非票务退款保留现有深大退款上报/补偿。
- 智游宝发码请求新增 `callbackUrl`，由 `hellokitty.order.zhiyoubao.order-status-callback-url` 或环境变量 `ORDER_ZHIYOUBAO_ORDER_STATUS_CALLBACK_URL` 注入，不在 Java 写死域名。
- order-service 新增内部回调入口 `POST /api/order/thirdparty/zhiyoubao/callback/order-status`，返回 `ApiResponse<OrderOperationResponse>`，与 thirdparty-service Feign 回调客户端保持一致；该接口不是小程序 BFF 前端直连接口。
- 回调标准字段与外交部对齐：`orderCode/subOrderCode/ticketCode/voucherCode/orderStatus/ticketStatus/status/usedNum/totalNum/fields`。

## 状态映射

- `usedNum=0`：订单/履约 `WAIT_USE`。
- `0 < usedNum < totalNum`：订单/履约 `PART_USED`。
- `usedNum >= totalNum`：订单 `USED`，履约 `FULFILLED`。
- 退票回调：订单/履约/退款 `REFUNDED`。
- 取消回调：订单/履约 `CANCELED`。

## 验证状态

- `git diff --check` 通过。
- `xmllint --noout hellokitty-park-order-service/src/main/resources/mapper/OrderLifecycleMapper.xml` 通过。
- Java 侧 SQL 泄漏扫描通过；本轮新增/修改的业务 SQL 均在 MyBatis XML 或 Flyway migration。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-order-service,hellokitty-park-bff-service -am compile` 通过。
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -pl hellokitty-park-order-service test` 通过。
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -pl hellokitty-park-bff-service test` 通过；输出 Mockito/ByteBuddy 动态 agent 的 JDK 未来兼容警告，不影响本次测试结果。
- 外交部已确认 thirdparty-service 将 `callbackUrl` 写入智游宝发码 XML，回调 DTO 已与 order-service 标准字段对齐，并支持 query/form/JSON/XML raw body 标准化后回调 order-service。
