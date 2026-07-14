# 管理端订单按票务商品类型筛选

## 基本信息

- 日期：2026-07-14
- 影响端：后端管理平台、hkp-admin
- 变更类型：查询参数新增 / 筛选口径补齐
- 订单列表：`GET /api/admin-config/orders`
- 当前筛选导出：`POST /api/admin-config/orders/reconciliation/export`

## 背景

订单中心只能按业态、状态、渠道和时间筛选，运营无法从票务订单中快速找出快速通订单。快速通属于票务业态，不能扩展或替代现有 `businessType=ticket`；其分类也不能通过商品名称包含“快速通”来猜测。

## 接口变更

`GET /api/admin-config/orders` 新增可选 query 参数 `productType`，取值沿用票务中心商品类型：

`singleDay / sameDay / annualPass / monthPass / activityPass / multiUseCard / fastPass / combo / night / channel`

- 不传、空值或 `all`：保持原订单查询结果。
- 非法值：返回 `ADMIN_ORDER_PRODUCT_TYPE_INVALID`。
- `productType=fastPass`：返回至少包含一条快速通明细的票务订单。
- 混合明细订单：任一明细命中即返回该订单一次，不因明细数量重复。
- 非票务订单：不因商品快照中的同名扩展字段误命中。

## 快速通判定口径

后端按下单时的订单明细快照和真实履约事实精确判断，兼容以下稳定来源：

- `park_order_item.attributes.productType=fastPass`
- `park_order_item.attributes.categorySection=fastPass`
- `park_order_item.category_id` 的快速通精确别名
- `park_order_item.attributes.fulfillmentType=LOCAL_FAST_PASS_VOUCHER`
- `park_order_fulfillment.fulfillment_type=LOCAL_FAST_PASS_VOUCHER`

禁止按 `item_name/title` 模糊匹配，也禁止通过商品编码前缀猜测。订单快照优先于商品当前配置，避免商品后续改类导致历史订单被重新归类。

## hkp-admin 改造

- 订单查询区新增“商品类型”下拉，复用票务中心商品类型中文文案。
- 选择“快速通”时提交 `productType=fastPass`，并把业态同步为“票务”。
- 账号无票务订单数据域时不展示该筛选。
- 从票务切换到商城、酒店或餐饮时清除残留 `productType`。
- 当前筛选导出继续携带 `productType`，确认弹窗展示所选商品类型。

## 一致性要求

- 订单列表、`total`、顶部 `summary` 和 `exportType=orders` 导出必须复用同一筛选条件。
- `businessType` 角色数据域限制继续生效，并与 `productType` 取交集。
- 订单明细导出的统计和异步文件生成都必须携带当前账号角色业态范围，业务运营账号不得通过手工构造导出参数越过数据域。
- `reconciliation` 财务对账导出不新增票务商品类型筛选语义。

## 发布与验证

- 需要发布：`hellokitty-park-admin-config-service`、hkp-admin。
- 不需要小程序改造，不新增数据库表或数据迁移。
- 本地验证：admin-config 主代码编译通过；Repository 12、Service 5、Mapper XML 1，共 18 个定向用例通过；Mapper XML 语法、`git diff --check` 和 SQL 泄漏扫描通过。hkp-admin 生产构建、路由检查通过，全量 typecheck 仅保留 `MarketingWorkspace` 两处既有 `pendingReview` 基线错误。
- 发布后验证：快速通商品类型、分区和本地履约三类历史/新订单均可命中；普通门票和仅名称含“快速通”的非快速通商品不命中；混合订单只出现一次；列表总数、顶部汇总与导出数量一致。
