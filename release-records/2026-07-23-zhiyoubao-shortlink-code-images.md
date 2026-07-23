# 智游宝短链解析多图入园码

## 背景

- 家庭套票等订单短链页有多张入园码，原 `SEND_CODE_IMG_REQ` 只返回 1 张且与短链子码不一致。
- 双日票/套票详情曾藏码，用户只能靠短信短链看码。

## 变更

- thirdparty-service 新增 `GET /api/thirdparty/order/zhiyoubao/orders/{orderCode}/code-images`：短链/长链查询 + H5 解析全部入园码图。
- order-service 详情优先读履约 `voucher_payload.shortLinkCodes`（数据库字段，无 Redis）；缺失时拉取并写回同一 JSON。
- 取消双日票/套票详情藏码；年卡仍只展示年卡资产。
- 短链失败时回退 `SEND_CODE_IMG_REQ`。

## 发布模块

- `hellokitty-park-thirdparty-service`
- `hellokitty-park-order-service`

## 验证建议

- UAT 打开家庭套票/双日票/普通智游宝票订单详情，确认多图轮播。
- 二次进入详情应直接读库，不再重复打智游宝 H5（看 `thirdparty_api_call_log`）。
