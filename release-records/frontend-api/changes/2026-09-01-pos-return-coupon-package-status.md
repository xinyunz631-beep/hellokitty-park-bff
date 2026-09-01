# POS 退货返券同步回滚套餐券子项状态

## 背景

套餐赠送的商品抵扣券在 POS 商城核销后，套餐子项回写为 `USED`。POS 做整单退货时券已退回会员卡包（promotion 返券成功），但退货同步消息不携带券号，`park_package_fulfillment` 的券子项仍显示 `已使用 1/1`，与卡包"可用券"矛盾。生产实例：`TKT202608311930566879J222X` 的 `PKG_ITEM_MALL_COUPON_7`（券 `6260831270263866`）。

## 修复

- `PosReturnConfirmedMessage` 新增 `returnedCouponNos`（促销返券成功的券号列表）。
- thirdparty `publishPosReturnConfirmed` 下发返券券号（退货响应已含 `returnedCouponNos`，此前被丢弃）。
- order-service `recordOfflinePosReturn` 消费后新增 `markPackageMemberCouponsReturned`：按券号回查 `MEMBER_COUPON` 套案子项，未退款/退款中的回滚 `used_quantity-1`，状态回到 `UNUSED`（多张部分退回 `PARTIAL`），与核销侧 `markPackageMemberCouponsUsed` 对称。

## 发布顺序

先发 `order`（新消息兼容旧格式），再发 `thirdparty`（旧 order 解析新字段有风险）。

## 影响接口

- MQ `order.pos.return.confirmed` / `order.pos.sale.confirmed` 链路
- 间接：小程序套餐详情券子项状态展示

## 验证

- `UnifiedOrderServiceTest#recordOfflinePosReturnShouldRollbackPackageCouponItemWhenCouponReturned`
- `PosMobileApiServiceTest#confirmReturnGoodsPublishesPosReturnConfirmedEvent` 补返券券号断言
- 两套件 129 + 40 项全部通过
