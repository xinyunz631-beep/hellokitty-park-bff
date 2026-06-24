# 票务订单智游宝商品编码映射

日期：2026-06-17

## 影响范围

- 后端管理平台票务商品：`/api/admin-config/ticket/products/**`
- 小程序统一订单创建：`POST /api/bff/orders`
- 订单服务智游宝发码链路

## 变更内容

- 管理端票务商品 `skuRules[]` 新增可选字段 `zhiyoubaoGoodsCode`，用于保存智游宝侧真实商品编码。
- 订单确认仍使用本地 `productCode/skuId` 做库存和价格试算，不要求小程序传智游宝编码。
- 票务创建订单调用智游宝出票时，后端从订单 item attributes 读取 `zhiyoubaoGoodsCode/goodsCode/externalGoodsCode`，优先使用后台配置的智游宝商品编码作为 `<goodsCode>`。
- 票务 SKU 未配置智游宝商品编码时，创建订单返回稳定业务错误：
  - `code`: `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`
  - `message`: `票务商品未配置智游宝商品编码：<票品名称>`

## 前端影响

- 小程序订单确认和创建入参不变，继续传 `sceneType/items[].itemId/items[].skuId/context.visitDate`。
- 小程序不要直连内部 `/api/order/orders/confirm`，固定调用 `/api/bff/orders/confirm`。
- 管理端票务商品编辑页可以在 SKU 规则上保存 `zhiyoubaoGoodsCode`；未保存前，小程序创建票务订单会收到上述业务错误，不再生成一个随后被智游宝拒绝的失败订单。
- 甲方或智游宝需要提供每个可售 SKU 对应的真实智游宝商品编码；本地 `productCode` 不等同于智游宝 `goodsCode`。

## 验证

- 本地已通过：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-order-service -am compile`。
- 本地已通过：`xmllint --noout hellokitty-park-order-service/src/main/resources/mapper/OrderCatalogMapper.xml`。
- UAT 已确认 `park_order_inventory_lock` 存在，内部订单确认 `POST http://127.0.0.1:8081/api/order/orders/confirm?userId=codex-uat-member` 使用 `10031/10031_standard/2026-06-17` 返回 `200 OK`，应付金额 `6120`，traceId=`codex-order-confirm-20260617-2258`。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,order`；`/api/admin-config/status` 返回 `200 UP`，`/bff/actuator/health` 返回 `200 UP`。
- UAT 复测内部订单确认 `POST http://127.0.0.1:8081/api/order/orders/confirm?userId=codex-uat-member` 返回 `200 OK`，应付金额 `6120`，traceId=`codex-order-confirm-final2-20260617`。
- UAT 复测内部创建订单 `POST http://127.0.0.1:8081/api/order/orders/unified?userId=codex-uat-member&platform=WECHAT&appId=codex` 在未配置 `zhiyoubaoGoodsCode` 时返回 `400 ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`，traceId=`codex-order-create-missing-zyb-goods-final-20260617`。
- 配置真实智游宝商品编码后仍需继续验 `WAIT_USE + ticketVouchers[]`。
