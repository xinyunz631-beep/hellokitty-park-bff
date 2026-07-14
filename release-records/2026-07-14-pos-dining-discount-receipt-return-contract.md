# POS 餐饮会员折扣、小票金额与退单契约修复

- 日期：2026-07-14
- 分支：`uat -> prod`
- 影响模块：`hellokitty-park-promotion-service`、`hellokitty-park-thirdparty-service`
- 影响接口：`POST /mobileapi/control/tryCalcOrder`

## 生产证据

### 会员等级折扣

后台按 `storeType` 正确区分商城和餐饮场景，折扣并非 thirdparty-service 写死：

| 等级 | 商城 | 餐饮 |
| --- | ---: | ---: |
| L1 初级会员 | 9.8 折 | 9.5 折 |
| L2 中级会员 | 9.2 折 | 8.5 折 |
| L3 高级会员 | 8.8 折 | 8.0 折 |

生产 `ACT_DINING_MEMBER_L1_95` 被 2026-07-12 POS 模拟测试临时改成了 9.8 折，测试后未执行回滚；
管理端发布源仍是正确的 L1/L2/L3 `95/85/80`，异常只存在于 promotion 运行活动表。

### 小票金额

订单 `CYPOS-2026071403395318` 的后台试算：

- 商品原价：`68.00`
- 当时错误的 L1 餐饮 9.8 折：`-1.36`
- 餐饮券：`-5.00`
- 后台正确应付：`61.64`

旧接口同时把商品行 `itemAmount` 返回为折后净额 `61.64`，又在 `usePromoList` 返回 `-1.36` 和 `-5.00`。
POS 基于商品行再次应用优惠，导致小票出现 `55.64`。恢复正确 9.5 折后，同一笔 `68.00` 商品叠加 5 元券的应付应为 `59.60`。

### 退单与退券

2026-07-14 最近两组 POS 操作在后台形成四笔销售单：

| 操作组 | 后台订单 |
| --- | --- |
| 第一组 | `CYPOS-2026071403395313`、`CYPOS-2026071403395314` |
| 第二组 | `CYPOS-2026071403395316`、`CYPOS-2026071403395318` |

四次 `tryCalcOrder/confirmOrder` 请求都发送正数量商品，形如 `productInfo=商品编码,1,68.00,1@@`；
请求中没有原订单号、退货标记或负数量。后台因此按四笔新销售处理并分别核销四张券：

- `thirdparty_pos_mobile_return`：0 条；
- `promotion_refund_return_operation`：0 条；
- 四张 promotion 券状态均为 `USED`。

POS 退单必须使用以下任一现有契约：

1. 调用 `tryCalcReturnGoods`、`confirmReturnGoods`，并传原销售 `orderId`；
2. 兼容旧 POS：调用 `tryCalcOrder`、`confirmOrder`，但所有商品数量必须为负数。

后台不能根据同会员、同商品的相邻订单推断退货，否则会把真实重复购买误判为退款。按上述退单契约请求后，
thirdparty-service 已会调用 promotion 退券接口，将原订单使用的券撤销核销并恢复可用。

## 修复

- 新增幂等 Flyway 迁移，固化餐饮 L1/L2/L3 折扣为 `95/85/80`，并同步活动与规则配置。
- `tryCalcOrder.productList.itemAmount` 恢复为商品原价行合计，由 POS 通过 `usePromoList` 应用优惠一次。
- `amount` 继续返回后台最终应付金额。
- `confirmOrder` 保存的订单快照继续使用折后分摊金额，保证后续退款按实付金额计算。
- 不增加相邻订单自动退货等不可靠推断；POS 端需修正退单调用。

## 验证口径

- L1 餐饮：`68.00 * 95% - 5.00 = 59.60`。
- 试算返回：`productAmount=68.00`、`productList.itemAmount=68.00`、`favorable=8.40`、`amount=59.60`。
- 确认订单快照：商品分摊净额仍为 `59.60`。
- 正确退单后：生成 mobile return 记录和 promotion refund-return 操作，原订单券恢复可用。

## 发布提示

1. 发布 `hellokitty-park-promotion-service`，执行 `V14__restore_dining_member_level_discounts.sql`。
2. 发布 `hellokitty-park-thirdparty-service`，修复 POS 小票金额字段契约。
3. POS 供应商修正退单请求后，再验证原销售单退券。

本次只提交并推送代码，不触发 Jenkins 发布。
