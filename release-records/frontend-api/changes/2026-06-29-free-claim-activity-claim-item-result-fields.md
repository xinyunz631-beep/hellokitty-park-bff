# 免费领券领取子项结果字段补齐

## 背景

`hkp-admin@1ae661c` 的小程序免费领券契约要求 `POST /api/bff/activity-center/free-claim-activities/{activityId}/claim` 在 `claimedGiftItems[] / failedGiftItems[]` 中稳定返回子项级发券结果。上一版 BFF 已返回活动级 `issuedCount` 和子项成功/失败列表，但子项结构缺少 `issuedCount/couponInstances/errorCode/errorMessage`。

## 后端变更

| 范围 | 变更 |
| --- | --- |
| 小程序 BFF | `claimedGiftItems[]` 补齐 `giftObjectId/couponTemplateId/issuedCount/couponInstances[]`，单券成功时 `issuedCount=1` |
| 小程序 BFF | `failedGiftItems[]` 补齐 `giftObjectId/couponTemplateId/issuedCount=0/errorCode/errorMessage` |
| 兼容 | 失败子项继续保留旧 `code/message` 字段，避免旧前端或排障脚本失效 |

## 前端影响

- 小程序可按 `claimedGiftItems[].issuedCount` 和 `couponInstances[]` 刷新每个子券的领取结果。
- 小程序可按 `failedGiftItems[].errorCode/errorMessage` 展示具体失败原因。
- 路径、请求字段、鉴权和签名规则不变：该接口仍是 `登录+签名`，当前会员身份只来自 BFF 登录态。

## 验证

- 已补 `BffFreeClaimActivityControllerTest` 子项字段断言。
- 定向测试执行被仓库既有 testCompile 问题阻断：`BffMiniProgramAdControllerTest/BffTicketControllerTest` 仍引用已迁移的 `AdminConfigClient`。
- `~/.local/bin/mvn -pl hellokitty-park-bff-service -am -DskipTests compile` 通过。

## 待发布模块

- `bff`

本次只提交并推送 `uat`、合并推送 `prod`，不执行 Jenkins 发布。
