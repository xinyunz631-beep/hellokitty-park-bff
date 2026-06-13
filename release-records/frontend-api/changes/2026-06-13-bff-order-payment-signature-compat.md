# 小程序订单和支付预下单签名兼容

## 背景

小程序录屏显示门票选择后提交卡在 `/api/bff/orders/confirm failed`，还没有进入支付预下单。当前前端链路尚未稳定接入 BFF HMAC 签名头，导致订单确认、创建和支付入口存在签名拦截风险。

## 前端可见变化

| 方法 | Path | 原鉴权 | 新鉴权 | 说明 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/orders/confirm` | 登录+签名 | 登录 | 统一订单确认，前端只需要带 `Authorization: Bearer <accessToken>` |
| POST | `/api/bff/orders` | 登录+签名 | 登录 | 统一创建订单，仍由 BFF token 注入当前用户 |
| POST | `/api/bff/orders/{orderNo}/pay` | 登录+签名 | 登录 | 为已创建订单发起预支付，并回写订单支付流水 |
| POST | `/api/bff/pay/prepay` | 登录+签名 | 登录 | 直接预支付兼容入口，仍由 BFF 注入 `userUuid/channelOpenId/payerId` |

其余小程序写接口签名要求不变。匿名访问仍返回 `AUTH_TOKEN_MISSING`，不会放开订单或支付接口为公开接口。

## 验收

- 本地需执行 `ApiSignatureServiceTest`，确认上述 4 个入口不再触发签名校验。
- UAT 发布后，用小程序门票录屏同路径复测：门票提交不应再停在 `/api/bff/orders/confirm failed`；如进入支付预下单后失败，应继续看 pay-service 的真实商户配置或渠道返回。
