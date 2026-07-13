# POS 稳定会员身份与 K 币真实扣退闭环

## 背景

- 小程序 `H:` 动态会员码只在短时间内有效，POS 首次试算成功后继续用原码确认订单会出现“会员码已过期”。
- POS K 币字段原先仅参与试算，`confirmOrder` 没有真实扣减会员 K 币，退货也无法原路返还。
- 整单退货金额原先按整数元向下取整，可能把 `47.50` 计算成 `47.00`。

## 变更

- `tryCalcOrder.partyMessage` 新增 `partyId/memberNo`，值为稳定会员号；APK 首次扫码解析后应改用该字段完成后续交易。
- `confirmOrder` 按 `yetCardCoin` 调用会员服务真实扣减 K 币，响应增加 `cardCoin/kcoinBalanceAfter`。
- `confirmReturnGoods` 按订单实际 K 币净扣款原路返还，响应增加 `kcoinBalanceAfter`；扣款、补偿、退款均按交易号和订单净额幂等。
- 新增 `crm_member_kcoin_transaction` 分级账，记录扣款/退款金额、交易前后余额和原订单号。
- 整单退款按分返回精确金额；部分退款保留旧 POS 整元口径。

## 涉及接口

- `POST /mobileapi/control/tryCalcOrder`
- `POST /mobileapi/control/confirmOrder`
- `POST /mobileapi/control/confirmReturnGoods`
- 内部 `POST /api/member/crm/kcoin/pos/debit`
- 内部 `POST /api/member/crm/kcoin/pos/refund`

## 发布与验证

- 需依次发布 `admin-config`（执行 `V96`）、`member`、`thirdparty`。
- 本地 `admin-config,member,thirdparty -am compile` 通过。
- `PosKcoinServiceTest`、`PosMobileApiServiceTest` 通过，覆盖按分扣款、重复确认、退款上限、稳定会员号和确认扣款。
- 生产业务配置已验证 L1 餐饮 9.8 折、餐饮5元券和商品绑定 K 币兑换券；餐饮券测试单 `HKPPOSDIN260712122000001` 深大 `uploadBill` 成功后已原路退券。
