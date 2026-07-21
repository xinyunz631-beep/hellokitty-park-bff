# 智游宝实名票 SEND_CODE 补传 ticketOrder.credentials

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：出票报文修复 / 无前端字段变更

## 变更摘要

1. 智游宝 `SEND_CODE` 对实名制商品（`realNameRequired`/`identityRequired`，或商品码以 `PFT` 开头）在 `ticketOrder` 下补传 `credentials`（`name`/`idType`/`id`）。
2. 证件优先取订单行 `travelers`，否则回退联系人 + 订单证件号；数量不足时按出票份数复用已有证件。
3. 旧 `PST` 非实名票仍不传 `credentials`，避免多余节点。

## 发布

- 模块：`order`、`thirdparty`
- 定向：`handlePaymentPaidShouldPassCredentialsForPftRealNameGoods`、`ticketOrderXmlShouldIncludeCredentialsForRealNameGoods`
- 复验建议：暑期家庭/亲子 PFT 套票支付后智游宝出票成功，不再出现「游玩人证件信息不能为空」
