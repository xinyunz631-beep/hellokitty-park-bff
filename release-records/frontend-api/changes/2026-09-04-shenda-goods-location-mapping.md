# 深大码表：城堡餐厅兑换券挂餐饮点位 002001

## 背景

深大（黄强）确认：locationCode 挂营业数据、storageCode 扣库存，必须用真实营业点位/仓库
编号。当前 POS 兑换券账单按 POS 门店编码透传，城堡餐厅家庭套餐兑换券（商品
20100073929）多为零售门店编码（如 001003），营业数据到不了餐饮，也不符合"想挂哪个
营业点位就传哪个"的使用方式。

## 方案

新增码表配置 `hellokitty.thirdparty.pos-mobile-api.shenda-goods-location-mapping`
（商品编码 → "locationCode|storageCode"）：

- 默认写死 `20100073929: 002001|002001`（城堡餐厅点位 + 城堡餐厅仓库）
- 码表优先于门店透传；未命中商品沿用原透传逻辑，行为不变
- 后续全量调整时按深大 locationcode/storagecode 编号表在 Nacos 里逐个补映射，不用发版

## 影响接口

- POS `confirmOrder` 礼品兑换的深大 uploadBill（仅码表命中商品）

## 验证

- 新增 `confirmOrderShouldRouteWhitelistedDiningGiftToCastleRestaurantLocation`
  （20100073929 在 productStoreId=001003 时上报 location/storage=002001/002001）
- 既有透传用例不变
- Tests run: 41, Failures: 0

## 2026-09-04 下午追加：全额优惠口径

门店实测（CYPOS-2026090403418060）反馈：货款与支付同额对传（GoodsInfo.PaySum=390 +
PayInfo 25=390）被深大餐饮模块记成数量 -1、账单 -390 的红字退款单。
按"账单金额 390、优惠 390、应收 0"的目标口径调整：码表命中商品的行实收与支付行
均传 0.00（行卖价仍为目录原价）；未命中商品保持原行为。positivePosGiftBill 判重
同步放行 PaySum>=0。待门店再测确认深大显示。

## 2026-09-04 晚间追加：全额优惠单退单红字取反回退卖价

门店真实退单（CYPOS-2026090403418117）在深大退单任务校验报"与原单不一致"：
0 实收销售单红字取反后金额为 -0.00，不满足 negativePosGiftBill 的负金额校验。
修复：取反时行实收/支付为 0（全额优惠口径）则回退用 sellprice×数量 取负（-390），
与手动红字冲销单口径一致。生产遗留 PENDING 任务已清理。
