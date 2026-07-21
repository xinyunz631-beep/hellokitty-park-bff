# 智游宝实名票 SEND_CODE 补传 ticketOrder.credentials

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：出票报文修复 / 无前端字段变更

## 变更摘要

1. 智游宝 `SEND_CODE` **仅套票**（`productType=combo`）在 `ticketOrder` 下传 `credentials`（`name`/`idType`/`id`）。
2. 证件优先取订单行 `travelers`，否则回退联系人 + 订单证件号；数量不足时按出票份数复用已有证件。
3. 年卡、单日/双日票、快速通等非套票一律不传 `credentials`。

## 发布

- 模块：`order`、`thirdparty`
- 定向：`handlePaymentPaidShouldPassCredentialsForComboPackageOnly`、`ticketOrderXmlShouldIncludeCredentialsForRealNameGoods`
- 复验建议：暑期家庭/亲子 PFT 套票支付后智游宝出票成功，不再出现「游玩人证件信息不能为空」
