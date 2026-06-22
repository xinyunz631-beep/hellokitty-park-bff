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
- UAT 发布和登录态订单回读待发布后补充。
