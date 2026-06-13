# 小程序支付按场景选择微信商户

## 背景

支付商户需要按业务场景拆分。当前先落地门票支付：`TICKET` 场景使用微信支付商户号 `1483212702`，商城、酒店继续走默认微信支付商户配置。

## 前端可见变化

| 方法 | Path | 变化 | 前端影响 |
| --- | --- | --- | --- |
| POST | `/api/bff/orders/{orderNo}/pay` | BFF 自动把订单 `sceneType` 传给 pay-service | 前端入参不变；门票订单会按 `TICKET` 选择门票微信商户 |
| POST | `/api/bff/pay/prepay` | 请求 JSON 新增可选 `sceneType` | 直接预支付时建议传 `TICKET/MALL/HOTEL`；不传时后端按 `orderNo` 前缀推断 |

## 后端规则

- `TICKET`：微信支付商户号默认 `1483212702`，可用 `WECHAT_PAY_TICKET_MCH_ID` 覆盖。
- `MALL/HOTEL`：继续使用默认 `WECHAT_PAY_MCH_ID`。
- 场景商户未配置单独 `AppID/API证书序列号/APIv3密钥/私钥/回调地址` 时，继承默认微信支付配置。
- 微信回调解析会尝试默认商户和场景商户配置，兼容门票商户回调。

## 验收

- 本地 `PayPropertiesTest` 已通过，确认 `TICKET` 只覆盖商户号并继承默认微信配置。
- 本地 pay+BFF compile 已通过。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `pay,bff`。
- UAT BFF 外部 health 返回 `UP`，pay-service 服务器内 health 返回 `UP`。
- UAT pay-service 运行包已包含 `WECHAT_PAY_TICKET_MCH_ID` 默认值 `1483212702`；BFF 运行包已包含 `sceneType` 预支付传参。
