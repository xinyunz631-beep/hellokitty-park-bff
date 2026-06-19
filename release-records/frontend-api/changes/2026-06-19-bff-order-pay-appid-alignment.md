# 小程序订单支付透传运行时 AppID

## 背景

- `hkp-mp@7f108ad` 这轮运行时代码把当前微信小程序运行时 `appId` 显式带到了 `/api/bff/orders/{orderNo}/pay` 和 `/api/bff/pay/prepay`。
- 后端此前只在登录态里缓存 `appId`，`/api/bff/orders/{orderNo}/pay` 没有承接这个新字段，存在多小程序运行时串主体风险。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/orders/{orderNo}/pay` | 只接 `paymentChannel`，BFF 固定使用当前登录态 `appId` | 支持显式接收 `appId`；BFF 优先透传请求里的 `appId` 给 pay-service，未传再回退登录态 `appId` | `hkp-mp` 运行时支付继续带 `appId` |
| POST | `/api/bff/pay/prepay` | BFF 透传 JSON Map，但 pay-service 不承接 `appId` | pay-service `PrepayRequest` 和微信预支付链路开始承接 `appId`，微信 JSAPI 下单优先使用请求值 | 若仍走直调 `/prepay`，继续带当前运行时 `appId` |

## 后端实现

- `OrderPaymentRequest` 新增可选字段 `appId`。
- `BffOrderController.pay(...)` 优先读取请求里的 `appId`，透传给 pay-service 预支付请求。
- `BffPayController.prepay(...)` 对直调预支付路径补 `putIfAbsent("appId", user.appId())` 兜底。
- `PrepayRequest` 新增可选字段 `appId`。
- `PayService.prepay(...)` 将 `appId` 写入运行时 `PaymentRecord` 和请求 payload。
- `WechatPaymentProvider.prepay(...)` 优先使用请求透传的 `appId` 组装微信 JSAPI `appid`；mock 响应也同步回显该 `appId`。

## 前端影响

- 多小程序运行时，支付必须传当前真实运行环境的 `appId`，不能只依赖旧登录态缓存。
- 这次没有新增后端路径，属于既有支付接口的请求字段补齐和行为收紧。

## 验证

- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-bff-service,hellokitty-park-pay-service -am compile`
- 已提交 `94d87f6` 并推送 `uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `bff,pay`
- UAT：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` -> `200 UP`
  - `POST /api/bff/orders/{orderNo}/pay` 匿名带 `appId` 请求 -> `401 AUTH_TOKEN_MISSING`
  - `POST /api/bff/pay/prepay` 匿名带 `appId` 请求 -> `401 AUTH_TOKEN_MISSING`
- 说明：当前已证明发布后的 BFF 路由、鉴权和 pay-service 链路在线；真实多小程序 `appId` 预支付主体校验仍需带登录态的真实订单联调。
