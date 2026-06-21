# 酒店订单深大商品码取值对齐房型价规

- 日期：2026-06-22
- 影响端：小程序、hkp-mp
- 涉及模块：`hellokitty-park-order-service`

## 背景

UAT 酒店 mock 套票联调时，酒店订单支付后的深大上报仍把 `hotelId=HKP-HOTEL-001` 当作 `goodscode`。深大返回：

- `未找到编码为：HKP-HOTEL-001的商品`

前端下单参数本身没有问题；问题在于酒店订单行缺少一个可被后端带入深大 `GoodsInfo.goodscode` 的真实商品码。

## 变更内容

1. `order-service` 读取酒店房态目录时，除了既有的 `hotelId/roomTypeId/ratePlanId`，额外把：
   - `skuId=ratePlanId`
   - `shendaGoodsCode=benefitItems[].shendaGoodsCode`
   写入订单行属性。
2. 酒店 mock 套票的 UAT 业务数据可通过房型价规 `benefitItems[].shendaGoodsCode` 指定深大真实商品码。
3. 前端酒店下单请求保持不变：
   - `itemId=hotelId`
   - `skuId=ratePlanId`
   - `attributes.roomTypeId/checkInDate/checkOutDate`

## 前端影响

- 无新增接口、无新增请求字段。
- 酒店 mock 套票订单支付后，上报深大时不再把 `hotelId` 误当商品编码。
- 前端不需要改字段或提交流程。

## 验证要点

1. `POST /api/bff/orders/confirm`
   - 酒店确认单继续使用既有入参
2. 酒店订单支付成功后
   - `thirdparty_api_call_log.vendor=SHENDA`
   - `request_payload.GoodsInfo[0].goodscode` 应为房型价规配置的真实深大码
   - 不再出现 `未找到编码为：HKP-HOTEL-001的商品`
