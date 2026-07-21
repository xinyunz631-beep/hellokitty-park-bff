# 年卡订单推送智游宝出票

日期：2026-07-21

## 背景

- 年卡（productType=annualPass / fulfillmentType=ANNUAL_CARD_ASSET）此前只发本地年卡资产，不推送智游宝，发布和下单校验也不要求 `zhiyoubaoGoodsCode`。
- 业务要求年卡下单也推送智游宝出票：单人年卡 `PST20161110078615`、双人年卡 `PST20161110078508`、三人年卡 `PST20161110078507`（prod `admin_ticket_product.sku_rules` 已维护，本次只读核验，无数据变更）。

## 变更内容

- 支付成功履约（order-service `fulfillTicket`）：年卡 item 在本地年卡资产履约之外，同时进入智游宝发码集合，按购买件数以商品上配置的 `zhiyoubaoGoodsCode` 出票；快速通仍完全走本地票码。
- 出票失败：年卡订单与普通门票一致整单自动退款，并同步把已生成的 `member_annual_card` 置 `REFUNDED`、年卡资产履约记录置 `FAILED`，不留"订单已退款但年卡仍待激活"的悬挂数据（新增 `failAnnualCardAssetFulfillments`，复用 `updateAnnualCardsRefunded`；非年卡订单两次 UPDATE 均为 0 行）。
- 退款对称：管理端退年卡订单时 `refundZhiyoubaoBeforePay` 同步退智游宝票；智游宝侧已核销则按既有规则拒绝退款。
- 强制校验：年卡与普通门票一样要求配置 `zhiyoubaoGoodsCode`——下单缺码返回 `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`；管理端提交审核/发布缺码返回 `ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`；审核检查项 `zhiyoubao` 对缺码年卡返回 `failed`。仅快速通继续豁免。
- 智游宝回调按 `vendor='ZHIYOUBAO'` 过滤，年卡本地资产履约（vendor=MEMBER）不受影响；闸机核销回调只会推进智游宝履约与订单状态，年卡资产激活流程不变。

## 前端影响

- 小程序下单/确认入参不变；年卡缺编码时会收到 `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`。
- hkp-admin 年卡商品表单应把"智游宝商品编码"按必填处理（后端发布校验已强制），当前履约类型"无需智游宝编码"的提示只对快速通成立。

## 验证

- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-common,hellokitty-park-thirdparty-service,hellokitty-park-order-service,hellokitty-park-admin-config-service -am compile` 通过。
- `UnifiedOrderServiceTest` 74/74 通过（含年卡支付成功推送智游宝断言；顺手修正混合订单退款用例的 fromStatuses 过期预期）。
- `TicketAdminRepositoryTest` 年卡两个定向用例通过（模块内另有 uat 既有失配测试与编译残留，与本次无关）。
- `xmllint --noout OrderLifecycleMapper.xml`、`git diff --check` 通过。
- prod 只读核验：`11060/11061/11062` 三个已发布年卡 `sku_rules[0].zhiyoubaoGoodsCode` 已为目标编码，库存日历 2026-06-30~2026-09-29 与 sku 匹配。
