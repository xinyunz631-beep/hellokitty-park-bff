# 管理端售后履约读取真实订单生命周期数据

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：行为修复/数据来源修正/无新增路径
- 涉及接口：
  - `GET /api/admin-config/orders/aftersales`
  - `GET /api/admin-config/orders/logistics`
  - `PATCH /api/admin-config/orders/logistics/{id}`
  - `GET /api/admin-config/orders/fulfillment/hotel-stays`

## 背景

管理端“售后履约”页签只读取后台扩展快照表时，真实小程序订单生命周期数据会漏出后台：

- 小程序商城售后提交会进入订单服务退款链路并写入 `park_order_refund`，但后台售后列表只查 `admin_order_aftersale`。
- 商城订单支付后订单服务会创建 `park_order_fulfillment` 的 `MALL_DELIVERY` 履约记录，但后台物流列表只查 `admin_order_logistics`。
- 酒店入住页默认传当天住离日期，后端原先对 `checkInDate/checkOutDate` 做精确相等，会过滤掉正常跨日入住订单。

## 变更

- 售后列表保留 `admin_order_aftersale`，并补充从 `park_order_refund` 派生的真实退款行；退款行按订单退款事实映射为 `approved/completed/rejected`，避免出现不可处理的审核动作。
- 物流列表保留 `admin_order_logistics`，并补充从商城 `park_order_fulfillment(MALL_DELIVERY)` 派生的待发货行。
- 物流处理派生行时，后端会先把该行物化到 `admin_order_logistics`，再复用原更新逻辑写承运商、运单号、状态和轨迹。
- 酒店入住 `checkInDate/checkOutDate` 改为住离日期区间交叉过滤。

## 前端影响

- hkp-admin 不需要改路径或字段。
- 当天商城实单支付后，应能在“物流发货”看到待发货履约行。
- 真实退款/退单应能在“售后退款”看到订单退款事实。
- 酒店入住默认当天筛选会显示覆盖当天的入住记录，而不是只显示入住日和离店日都等于当天的记录。

## 验证

- 本地 `xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/OrderAdminMapper.xml` 通过。
- 本地 `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。
- 本地 `OrderAdminRepositoryTest#updateLogisticsMaterializesDerivedMallFulfillment` 通过。
- 完整 `OrderAdminRepositoryTest` 当前存在既有非本次失败 `addRemarkRejectsTagsWithoutStorage`，返回 `ADMIN_ORDER_NOT_FOUND` 而不是旧断言的 `ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED`。
- 待发布 `admin-config` 后，用 UAT 实单 `MAL2026062601003176B4B176` 回归售后履约页。
