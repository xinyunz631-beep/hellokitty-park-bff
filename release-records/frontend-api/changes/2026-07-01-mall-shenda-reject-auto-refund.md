# 商城深大拒单自动退款和失败提示

## 背景

商城订单支付成功后，深大零售单据上报若返回业务拒绝，旧逻辑只记录 `SHENDA_ORDER_COMPENSATION_REQUIRED` 补偿任务，订单仍停留在履约处理中，前端订单详情缺少直接可展示的失败提示。

## 变更

- 商城订单首单深大上报失败时，后端仍写入 `park_order_thirdparty_compensation` 保留补偿请求和错误原因。
- 同时将商城履约 `MALL_DELIVERY` 标记为 `FAILED`，并自动创建退款单，调用 pay-service 原路退款。
- 支付退款成功后，订单状态进入 `REFUNDED`，履约状态保持 `FAILED`，退款状态进入 `REFUNDED`；支付退款处理中则进入 `REFUNDING`，支付退款失败则记录 `PAY_REFUND_COMPENSATION_REQUIRED`。
- 非票务退款仍保留深大退款单据上报/补偿逻辑。
- 深大商城单据 `goodsInfo[].goodscode` 出参统一去除 `H5MALL_CODE_` / `H5MALL_PRODUCT_` 本地前缀，避免把 H5 配置前缀推给深大。
- 本地仍为 `REFUNDING/PROCESSING` 的订单在订单详情或状态快照读取时主动补查 pay-service 退款状态；支付侧成功后回写订单和退款单为已退款。
- `SHENDA_ORDER_UPLOAD_FAILED` 触发的系统自动退款会直接退回已核销券，不再受券模板人工审核退回策略阻断。
- 订单详情 `context` 增加前端可读提示字段：
  - `orderFailureReason`
  - `fulfillmentFailureReason`
  - 兼容保留 `aftersaleFailureReason`

## 前端影响

- 小程序订单详情路径不变：`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`。
- 前端展示退单/退款原因时优先读取 `context.orderFailureReason` 或 `context.fulfillmentFailureReason`；旧页面若已经读 `context.aftersaleFailureReason` 可继续兼容。
- 深大返回的可读错误会透出，例如 `未找到编码为：11002067975的商品`。

## 配置修正

- 生产商城商品 `admin_mall_product.product_code` 已将全部 `H5MALL_CODE_*` 修正为裸编码；本轮共修正 122 条商品主数据。
- 订单快照 `park_order_item.attributes.productCode` 中历史 `H5MALL_CODE_*` 共修正 10 条，待补偿请求 payload 共修正 5 条。
- 当前订单 `MAL2026070121585172085222P` 已按支付层 `SUCCESS` 同步为 `REFUNDED`，退款单 `RF2026070121591298885222W` 已同步为 `SUCCESS`，券 `CP3MWGMNC857RYT3RA2J4NDE` 已退回为 `AVAILABLE/returned`。
- 配置备份文件：
  - `/tmp/hkp_admin_mall_product_shenda_code_backup_20260701_2101.jsonl`
  - `/tmp/hkp_admin_mall_product_h5mall_code_backup_20260701_2211.jsonl`
  - `/tmp/hkp_park_order_item_h5mall_code_backup_20260701_2211.jsonl`
  - `/tmp/hkp_shenda_compensation_h5mall_code_backup_20260701_2211.jsonl`
  - `/tmp/hkp_order_MAL2026070121585172085222P_backup_20260701_2211.jsonl`
  - `/tmp/hkp_refund_RF2026070121591298885222W_backup_20260701_2211.jsonl`
  - `/tmp/hkp_coupon_CP3MWGMNC857RYT3RA2J4NDE_backup_20260701_2211.jsonl`
  - `/tmp/hkp_coupon_return_MAL2026070121585172085222P_backup_20260701_2211.jsonl`

## 验证

- 生产只读确认订单 `MAL202607012050305899J222L` 下单快照旧值为 `H5MALL_CODE_*`，对应深大补偿任务失败原因来自该编码。
- 生产配置更新后复查 `admin_mall_product.product_code`、`park_order_item.attributes.productCode`、待补偿请求 payload 带 `H5MALL_CODE_%` 前缀计数均为 0。
- 本地新增回归单测覆盖商城深大拒单自动退款、订单详情提示字段、深大 goodsCode 前缀规整、支付退款成功状态同步和深大拒单自动退券；待发布 `order,promotion`。
