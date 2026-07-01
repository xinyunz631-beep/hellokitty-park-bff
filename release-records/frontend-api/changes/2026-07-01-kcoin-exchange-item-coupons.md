# K 币兑换商品改为商品级兑换券

## 背景

生产只读确认当前启用的 K 币兑换商品已经能在兑换后写入 `crm_member_coupon_instance` 并同步 `promotion_member_coupon`，POS 试算也会从 promotion 可用券列表读取。

问题是截图中的多个兑换商品都绑定同一个通用模板 `KCOIN_GIFT_VOUCHER_20260625`，导致兑换后 POS 侧无法按商品区分兑换凭证，也可能把同一张通用兑换券用于非对应商品。

## 本次修正

| 模块 | 变更 |
| --- | --- |
| admin-config Flyway | 新增 `V76__seed_kcoin_exchange_item_coupons.sql`，为 6 个启用的 K 币兑换商品创建商品级券模板 |
| admin-config Flyway | 商品级模板统一为 `scene_type=MALL`、`coupon_type=GIFT`、`target_scope=ITEM`、`target_ids=[商品编码]` |
| admin-config Flyway | 更新 `crm_entry_config_item.extra_payload`，把兑换商品绑定到各自 `KCOIN_EXCHANGE_*` 模板 |
| admin-config Flyway | 回填未使用的旧通用 K 币兑换券实例，把 CRM 券和 promotion 券同步改到对应商品模板 |

## 影响接口

- `GET /api/bff/crm/entries/exchanges`
- `POST /api/bff/member/kcoin/exchanges`
- `POST /mobileapi/control/tryCalcOrder`
- `POST /mobileapi/control/confirmOrder`

## 前端/POS 影响

- 小程序兑换区仍按原接口展示兑换商品，不需要新增字段。
- 兑换成功后仍返回 `couponNos`，但券模板会按商品拆分，券名为“商品名称 + 兑换券”。
- POS 试算时只有对应商品编码命中时才返回该兑换券；确认订单选中该券后仍走原 promotion 锁定/核销流程。

## 发布验证

- 发布 `admin-config` 执行迁移后，检查 6 个启用兑换商品的 `extra_payload.couponTemplateId` 已分别指向 `KCOIN_EXCHANGE_*`。
- 任意兑换一个商品后，用 POS `tryCalcOrder` 传同一商品编码，确认 `productPromoCodeList[]` 中出现该商品兑换券。
- 再用另一个商品编码试算，确认不会返回前一个商品的兑换券。
