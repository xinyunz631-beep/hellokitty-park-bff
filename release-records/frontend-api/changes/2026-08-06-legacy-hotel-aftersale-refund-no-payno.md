# 老导入酒店售后审核：无支付流水可线下收口

## 背景
- 售后 `RF202608061204376589J222A`（订单 `CB20260701158966`）审核通过时报 `/audit failed`
- 订单为老系统消费导入酒店单：`app_id=LEGACY_IMPORT`、无 `pay_no`、无支付流水

## 变更
- order-service 退款时：老导入单且无 `payNo` → 跳过支付原路退，按 `SKIPPED/LEGACY_IMPORT_NO_PAY_CHANNEL` 收口为退款成功
- 非导入单仍无支付流水时，返回明确错误「该订单无支付流水，无法原路退款」

## 影响
- 管理端售后审核通过（酒店/导入历史单）
- 模块：`hellokitty-park-order-service`

## 验证
- `mvn -pl hellokitty-park-order-service -am test -Dtest=UnifiedOrderServiceTest#refundShouldSkipPaymentWhenLegacyImportedOrderHasNoPayNo -Dsurefire.failIfNoSpecifiedTests=false`
