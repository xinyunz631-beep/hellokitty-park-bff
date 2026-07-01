# 商城深大拒单自动退款和失败提示

## 背景

商城订单支付成功后，深大零售单据上报若返回业务拒绝，旧逻辑只记录 `SHENDA_ORDER_COMPENSATION_REQUIRED` 补偿任务，订单仍停留在履约处理中，前端订单详情缺少直接可展示的失败提示。

## 变更

- 商城订单首单深大上报失败时，后端仍写入 `park_order_thirdparty_compensation` 保留补偿请求和错误原因。
- 同时将商城履约 `MALL_DELIVERY` 标记为 `FAILED`，并自动创建退款单，调用 pay-service 原路退款。
- 支付退款成功后，订单状态进入 `REFUNDED`，履约状态保持 `FAILED`，退款状态进入 `REFUNDED`；支付退款处理中则进入 `REFUNDING`，支付退款失败则记录 `PAY_REFUND_COMPENSATION_REQUIRED`。
- 非票务退款仍保留深大退款单据上报/补偿逻辑。
- 订单详情 `context` 增加前端可读提示字段：
  - `orderFailureReason`
  - `fulfillmentFailureReason`
  - 兼容保留 `aftersaleFailureReason`

## 前端影响

- 小程序订单详情路径不变：`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders/{orderNo}/detail`。
- 前端展示退单/退款原因时优先读取 `context.orderFailureReason` 或 `context.fulfillmentFailureReason`；旧页面若已经读 `context.aftersaleFailureReason` 可继续兼容。
- 深大返回的可读错误会透出，例如 `未找到编码为：11002067975的商品`。

## 配置修正

- 生产商城商品 `admin_mall_product.product_code` 已将两个深大商品码从 `H5MALL_CODE_10906070740/H5MALL_CODE_11002067975` 修正为裸编码 `10906070740/11002067975`。
- 配置备份文件：`/tmp/hkp_admin_mall_product_shenda_code_backup_20260701_2101.jsonl`。

## 验证

- 生产只读确认订单 `MAL202607012050305899J222L` 下单快照旧值为 `H5MALL_CODE_*`，对应深大补偿任务失败原因来自该编码。
- 生产配置更新后复查两个商品 `product_code=10906070740/11002067975`，带 `H5MALL_CODE_%` 前缀计数为 0。
- 本地新增回归单测覆盖商城深大拒单自动退款和订单详情提示字段；待发布 `order`。
