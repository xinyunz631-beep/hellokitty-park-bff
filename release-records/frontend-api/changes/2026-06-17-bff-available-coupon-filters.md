# 小程序可用券商品和日期过滤

## 影响端

- 小程序
- hkp-mp

## 涉及接口

- `GET /api/bff/promotion/coupons/available`
- 内部 `GET /api/promotion/coupons/available`

## 变更类型

- 查询参数补充
- 真实规则过滤
- 无 mock 兜底

## 新增查询参数

- `itemIds?`：商品/票项 ID，可重复 query 或逗号分隔。
- `skuIds?`：SKU/票种 ID，可重复 query 或逗号分隔。
- `visitDate?`：票务游玩日期，格式 `yyyy-MM-dd`。
- `checkInDate?`：酒店入住日期，格式 `yyyy-MM-dd`。
- `checkOutDate?`：酒店离店日期，格式 `yyyy-MM-dd`。

## 前端影响

- 门票确认单建议传当前票项 `itemIds`、SKU `skuIds` 和 `visitDate`。
- 酒店确认单建议传酒店或房型 `itemIds`、价规 `skuIds`、`checkInDate` 和 `checkOutDate`。
- 当前会员身份仍由 BFF token 派生，前端不得传 `userId/memberNo/openId/externalUserId/phone`。
- 后端按 `promotion_coupon_template.target_scope=ITEM/SKU` 和 `target_ids` 过滤目标商品券；整单券继续按金额、场景、有效期和节假日规则返回。

## 验证

- 本地执行 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-promotion-service,hellokitty-park-bff-service -am compile` 通过。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,promotion,bff`；该 fallback 使用 Jenkins 维护的部署脚本，但不会生成普通 Jenkins Web 构建记录。
- UAT `/bff/actuator/health` 返回 `200 OK` 且 `status=UP`，traceId=`5e5e447e64ce4635b19a5565a09124e6`。
- UAT 匿名访问 `/api/bff/promotion/coupons/available?sceneType=TICKET&orderAmountCent=6800&itemIds=TICKET_FAST_PASS_WATER_RIDE&skuIds=TICKET_FAST_PASS_WATER_RIDE_standard&visitDate=2026-06-20` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`fdfded72d3e043b3a379491dd5a8ebb7`。
- 登录态传目标商品券时，只返回目标匹配或整单可用券；不匹配的 `ITEM/SKU` 目标券不返回，该项需前端或测试账号复验业务数据内容。
