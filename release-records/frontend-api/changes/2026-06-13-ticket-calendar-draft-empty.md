# 小程序票务草稿商品日历空页兜底

日期：2026-06-13

## 影响范围

- 小程序票务 BFF：`GET /api/bff/tickets/products/{productCode}/calendar`
- 后台内部只读接口：`GET /api/admin-config/mini-program/tickets/products/{productCode}/calendar`

## 变更内容

- 小程序票务列表和详情已允许展示 `draft`、`pendingReview`、`published` 商品。
- BFF 日历接口先读取商品详情判断发布态，当商品为 `draft` 或 `pendingReview` 时直接返回空分页，不再继续调用下游库存日历：
  - `total=0`
  - `list=[]`
- 后台内部日历接口同步兼容展示态商品，避免下游仍按“未发布不可见”返回业务错误。
- 商品为 `published` 时行为不变，只返回 `publishStatus=published` 且 `saleStatus=onSale` 的库存日历行。
- `offline`、`archived` 或非小程序渠道商品仍返回业务错误。

## 前端影响

- 小程序打开快速通草稿商品详情时，日历接口不再把“未发布”表现为页面级 `INTERNAL_ERROR`。
- 前端收到空日历时应展示“待上线/暂无可售日期”，不要进入全屏错误态。
- 下单、报价仍只允许已发布且有可售日历的商品；草稿商品不能作为可售商品处理。

## 鉴权和错误码

- 鉴权规则不变，仍需要小程序登录 token。
- 本次没有新增请求字段或响应字段。

## 验证

- UAT 现状复现：直连 `GET /api/admin-config/mini-program/tickets/products/TICKET_FAST_PASS_SIGHTSEEING_TRAIN` 返回 `publishStatus=draft`；直连日历返回 `400 BFF_TICKET_PRODUCT_NOT_AVAILABLE`。
- 本地验证：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service -am compile` 通过。
