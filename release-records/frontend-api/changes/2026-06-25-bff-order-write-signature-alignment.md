# 2026-06-25 小程序订单写接口签名口径收口

## 背景

hkp-admin `cfe3ba3` 在 `docs/codex/admin-api-requirements/mp-bff-requirements/ticket-annual-card-bff-required-interfaces-2026-06-25.md` 中明确票务年卡、快速通和混合履约链路的订单确认、创建与支付接口均为 `登录+签名`。后端 BFF 历史配置仍把统一订单确认、创建和支付列为免签例外，和最新前端契约不一致。

## 接口变化

- `POST /api/bff/orders/confirm`
- `POST /api/bff/orders`
- `POST /api/bff/orders/{orderNo}/pay`
- `POST /api/bff/pay/prepay`

以上接口从 `登录` 收口为 `登录+签名`。前端必须继续携带 `Authorization: Bearer <accessToken>`，并补齐：

- `X-Timestamp`
- `X-Nonce`
- `X-Body-Sha256`
- `X-Signature`

签名算法和签名原文沿用 `mini-program-api.md` 中的 BFF 签名规则。

## 保持不变

- `GET` 接口仍只校验登录态，不要求签名。
- `POST /api/bff/tickets/products/calendar-batch` 仍是登录态只读免签接口。
- `POST /api/bff/orders/{orderNo}/confirm-receive` 继续保留登录免签口径。
- `POST /api/bff/files/images` 继续因 `multipart/form-data` 上传体保留登录免签口径。

## 前端影响

小程序在调用确认单、创建订单、订单支付和旧预支付接口时，必须按当前 token 的 `signSecret` 计算签名。缺少签名头、时间戳超窗、nonce 重放或签名不匹配时，BFF 会在进入业务逻辑前返回签名相关认证错误。

## 验证

- 本地 `ApiSignatureServiceTest` 已覆盖：
  - `orders/confirm`、`orders`、`orders/{orderNo}/pay`、`pay/prepay` 需要签名。
  - `orders/{orderNo}/confirm-receive` 和 `tickets/products/calendar-batch` 继续免签。
- 已提交 `903de4e` 并合并到 `prod@2a96d89`。
- 待发布 `bff` 后补充 UAT 匿名/登录态接口级验证。
