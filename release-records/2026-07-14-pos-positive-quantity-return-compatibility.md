# POS 正数量退单兼容

- 日期：2026-07-14
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/confirmOrder`

## 补充证据

POS 小票确认了终端本地退单状态：

- 销售流水 `CYPOS-2026071403395313`：小票合计为正数；
- 退单流水 `CYPOS-2026071403395314`：小票合计为 `-55.64`。

但生产 HTTP 调用日志显示，两笔 `confirmOrder` 请求均为：

```text
storeType=dinRoom
productStoreId=001
productInfo=20100053289,1,68.00,1@@
```

退单请求没有负数量、原订单号或退货标记。负号只存在于 POS 本地打印逻辑，因此后台原先把 `5314` 当作新销售，
锁定并核销了第二张券。另一组 `5316 -> 5318` 行为相同。

## 兼容规则

不要求 POS 改造。后台在正数量 `confirmOrder` 中仅对同时满足以下条件的流水识别为整单退货：

1. 流水号符合配置的 `CYPOS` 批次与序号格式；
2. 原单与退单属于同一终端批次，序号正向间隔不超过 2；
3. 同一会员、门店和业务场景；
4. 商品、单价和数量完全一致；
5. 原单在 5 分钟窗口内且尚未整单退货。

命中后直接复用现有 `confirmNewReturn` 链路：

- 不再对本次试算选中的第二张券执行 lock/confirm；
- 按原销售订单实付金额退款；
- 调用 promotion 退券接口恢复原单优惠券；
- 写入 `thirdparty_pos_mobile_return`；
- 记录 POS 退单流水号，重复请求直接返回首次退单结果。

条件不完整或流水序号间隔超过 2 时，仍按正常销售处理，避免宽泛地把重复购买识别成退货。

## 配置

```yaml
hellokitty:
  thirdparty:
    pos-mobile-api:
      positive-quantity-return-compatibility-enabled: true
      positive-quantity-return-window: 5m
      positive-quantity-return-bill-pattern: '^(CYPOS-[0-9]{14})([0-9]{2})$'
      positive-quantity-return-max-bill-gap: 2
```

## 历史数据说明

本修复只处理发布后的请求。已经错误保存为销售的 `5314`、`5318` 以及四张 `USED` 券不会由代码自动改写，
需在确认测试交易后单独执行历史原单退货和误销售单冲正。

## 发布提示

- 仅需发布：`hellokitty-park-thirdparty-service`
- Flyway 自动执行 `V5__index_pos_source_return_bill_no.sql`
- 本次只提交并推送代码，不触发 Jenkins 发布
