# POS 餐饮兑换券上报深大正向单

## 背景

POS 旧 CRM mobileapi 使用餐饮兑换券确认订单后，现有链路只完成 promotion 试算、锁券和核销，没有把兑换券对应的餐饮商品作为正向零售单上报深大。

## 变更

- promotion quote 的 `availableCoupons[]` 补充返回：
  - `couponType`
  - `targetScope`
  - `targetIds`
- `targetIds` 来自券模板 `promotion_coupon_template.target_ids`，沿用原有可用券过滤规则，不改变券命中逻辑。
- POS `confirmOrder` 在餐饮场景且已选券存在适用商品时，调用深大零售单据上报：
  - `goodsInfo[].goodscode` 使用已选券 `targetIds[0]`，并清理 `H5MALL_CODE_`、`H5MALL_PRODUCT_`、`H5DINING_CODE_`、`H5DINING_PRODUCT_` 前缀。
  - `sellprice` 和 `PaySum` 使用兑换券金额。
  - `GoodsCount=1`，`PayInfo.PayTypeCode=25`。
- POS 深大场所/仓库编码新增 Nacos 配置：
  - `hellokitty.thirdparty.pos-mobile-api.shenda-location-code`
  - `hellokitty.thirdparty.pos-mobile-api.shenda-storage-code`
- 深大返回业务失败或调用异常时，POS 侧会调用 promotion 退款退券接口尝试退回已核销券，再把失败抛给 POS。

## 影响

- POS 请求路径不变：`/mobileapi/control/tryCalcOrder`、`/mobileapi/control/confirmOrder`。
- 小程序前端无需调整。
- 发布需要同时发布 `promotion` 和 `thirdparty`，并确认 Nacos 已包含 POS 深大默认场所/仓库编码。

## 验证

- `~/.local/bin/mvn -pl hellokitty-park-promotion-service,hellokitty-park-thirdparty-service -am test`
- 新增 `PromotionServiceTest#quoteShouldExposeSelectedCouponTargetIds` 覆盖 quote 透传券适用商品。
- 新增 `PosMobileApiServiceTest#confirmOrderShouldUploadSelectedDiningCouponApplicableProductToShenda` 覆盖 POS 深大正向单商品编码、金额和支付方式。
