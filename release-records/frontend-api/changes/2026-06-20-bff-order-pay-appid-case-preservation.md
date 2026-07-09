# 小程序订单支付保留运行时 AppID 原始大小写

## 背景

- `hkp-admin@a989540`、`hkp-mp@6c9c8d1` 新补的票务支付根因文档把真实运行时问题钉死了：当前小程序支付链路虽然已经支持显式传 `appId`，但 BFF 在 `POST /api/bff/orders/{orderNo}/pay` 里仍把请求值做了大写归一。
- 微信 JSAPI 下单要求 `appid` 和商户主体严格匹配，大小写被改写后会命中 `INVALID_REQUEST`，表现为“商户号与 appid 不匹配”。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/bff/orders/{orderNo}/pay` | BFF 会把请求里的 `appId` 做 `trim().toUpperCase()` 再透传给 pay-service | BFF 保留请求 `appId` 原始大小写透传；仅 `paymentChannel` 继续归一成大写 | 继续显式传当前运行时真实 `appId`，不要手工转大写 |

## 后端实现

- `BffOrderController.pay(...)` 中，`appId` 从“统一大写归一”改成“只做 `trim()`，不改大小写”。
- `sceneType/channel/paymentChannel/itemType` 继续沿用大写归一，避免影响既有枚举链路。
- 新增 `BffOrderControllerTest`，直接断言：
  - 请求 `appId=wx72b9e08ce45d3e79`
  - `payClient.prepay(...)` 收到的 payload 仍然是 `wx72b9e08ce45d3e79`
  - `channel` 仍然是 `WECHAT`

## 前端影响

- 小程序继续显式传当前运行环境的真实 `appId`。
- 前端不要再对 `appId` 做大写归一或兼容转换。
- 这次没有新增路径，也没有新增请求字段，属于既有支付接口的运行时修复。

## 验证

- 本地测试：`mvn -q -pl hellokitty-park-bff-service -am -Dtest=BffOrderControllerTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -pl hellokitty-park-bff-service -am -DskipTests compile`
- 已提交 `b6c5258` 并推送 `uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `bff`
- UAT：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` -> `200 UP`
  - `POST /api/bff/orders/{orderNo}/pay` 匿名携带 `{"paymentChannel":"wechat","appId":"wx72b9e08ce45d3e79"}` 请求 -> `401 AUTH_TOKEN_MISSING`
*** Update File: /Users/zhangxinyun/Documents/HelloKitty乐园后端项目/release-records/frontend-api/api-change-log.md
