# 餐饮 POS 扫会员码保留 POS 传入价格

日期：2026-09-13

## 问题与修复

餐饮 POS 的 50 元冰激凌组合与 10 元饮料合计 60 元，扫描会员码后，原有通用目录覆盖逻辑将冰激凌改为目录价 58 元，试算基数变成 68 元，95 折后返回 64.60 元。选择可叠加的 5 元券时也基于错误的 68 元计算。

餐饮 `storeType=dinRoom` 现保留 `productInfo` 的 POS 传入单价，适用于 `tryCalcOrder`、`confirmOrder` 及没有可复用原单快照的退货试算。零售目录定价与兑换券小票原价展示沿用原有逻辑。

## 接口与金额

- POS mobileapi `tryCalcOrder`、`confirmOrder`，无新增字段。
- 餐饮原价合计 60 元、会员 95 折时：`productAmount=60.00`，`amount=57.00`。
- 同时选择可用且允许叠加的 5 元券时：`amount=52.00`。
- POS 对外商品行金额合计仍为折后券前的 57 元，5 元券通过 `productPromoCode.amount` 拆分，避免重复扣券。
- 确认下单保存的试算快照按同一 POS 价格计算。
- 已有成交、优惠券使用和退货记录不重写。

## 验证与发布

- 生产只读快照核对到相同商品组合：原价 6800 分、优惠 340 分、实付 6460 分；用券时优惠 840 分、实付 5960 分。
- `mvn -q -pl hellokitty-park-thirdparty-service -am -Dtest=PosMobileApiServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`：52 项通过。
- 覆盖不用券、5 元券、负数量退货、确认下单快照、零售定价，以及原有兑换/退款链路。
- 发布模块：`hellokitty-park-thirdparty-service`；无数据库迁移、无配置调整。
- 未执行生产部署；发布后用相同 60 元商品组合现场验收。
