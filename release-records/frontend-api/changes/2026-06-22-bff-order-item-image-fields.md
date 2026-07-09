# 小程序订单列表和详情补齐商品图片字段

## 影响接口

- `GET /api/bff/orders`
- `GET /api/bff/orders/page`
- `GET /api/bff/orders/{orderNo}`
- `GET /api/bff/orders/{orderNo}/detail`

## 变更说明

- 订单明细 `items[].attributes` 现在会返回商品展示图字段：
  - `imageUrl`
  - `imageSrc`
  - `mainImageUrl`
- 新订单下单时会把图片字段写入订单 item 快照。
- 历史订单如果快照里没有图片字段，订单服务会按当前后台配置动态回填：
  - `TICKET`：票种 `coverImages` 首张有效图片
  - `MALL`：SKU 图优先，其次商品主图
  - `HOTEL`：房型 `imageUrl` 优先，其次房型图库首张有效图片

## 前端影响

- 小程序订单列表和订单详情可以继续按现有映射读取 `items[0].attributes.imageUrl/imageSrc/mainImageUrl`。
- 不需要新增接口、不需要新增请求参数。
- 如果后台对应商品/票种/房型本身未配置图片，后端仍会返回空字符串，前端按现有占位图兜底。

## 鉴权

- 订单列表、分页、详情接口均为登录接口。
- `GET` 不需要请求签名。
- 未登录仍返回 `401 AUTH_TOKEN_MISSING`。

## 验证

- 本地单测覆盖历史订单快照缺图片字段时动态回填 `imageUrl/imageSrc/mainImageUrl`。
- 本地命令：
  - `~/.local/bin/mvn -q -DskipTests=false -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest test`
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `order`，提交 `cd49ad3`。
- UAT 外部健康检查：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
  - 返回 `200 UP`，traceId=`2622b5a6fa49417dbd1f39ce1e8a4a08`
- UAT 外部订单分页鉴权边界：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&page=1&pageSize=1`
  - 未登录返回 `401 AUTH_TOKEN_MISSING`，traceId=`b054d7e549474d9188ad30765a810db6`
- UAT 机内订单服务真实订单回读：
  - `GET http://127.0.0.1:8081/api/order/orders?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y&sceneType=ALL&page=1&size=3`
  - 票务单 `TKT2026062213245143ADB640` 返回 `items[0].attributes.imageUrl/imageSrc/mainImageUrl=https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg`
  - 酒店单 `HTL20260622131802A50AD3BD` 返回 `items[0].attributes.imageUrl/imageSrc/mainImageUrl=https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg`
  - 样例图片 `https://hellokitty-uat.yoursite.xin/ng/ticket/mock-20260610/ticket_adult.jpg` 返回 `200 OK`
- 2026-06-22 追加修复历史酒店订单缺 `skuId` 的图片回填 SQL 报错：
  - UAT 复现请求 `GET http://127.0.0.1:8081/api/order/orders?userId=ob7513fb5vN_2SF-bngc9tYyuG7Y&sceneType=ALL&page=1&size=10` 返回 `500`，traceId=`f3aae6bf586249aa90eb91e0e570381f`
  - 根因为历史酒店订单 item 快照缺 `skuId`，`findOrderItemImage` 的 `#{skuId} IS NULL OR ...` 在 PostgreSQL 中触发 `could not determine data type of parameter`
  - 已提交 `9412640` 并通过服务器侧 Jenkins job shell fallback 重新发布 `order`
  - 同请求发布后返回 `200`，traceId=`320a6115a40d4df4acfe490de5d6d0cc`，返回 `total=32/pageSize=10/hasMore=true`
  - 历史酒店单 `HTL20260622012328B1012791` 已返回 `items[0].attributes.imageUrl/imageSrc/mainImageUrl=https://hellokitty-uat.yoursite.xin/ng/hotel/mock-20260610/hotel_room_suite.jpg`
