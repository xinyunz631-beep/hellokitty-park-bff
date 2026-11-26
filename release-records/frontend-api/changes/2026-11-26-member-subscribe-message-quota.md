# 小程序订阅消息模板可用次数查询与累加接口

- 日期：2026-11-26
- 分支：`uat`
- 影响端：HelloKitty 小程序（`hkp-mp`）、BFF、Member、ThirdParty、AdminConfig（Flyway `V130`）
- 变更类型：新增接口
- 影响模块：`common`、`admin-config`（V130 建表）、`member`、`bff`、`thirdparty`

## 变更摘要

- 新增两个小程序 BFF 接口，供前端在拉起微信 `requestSubscribeMessage` 前按 `templateId` 检查当前用户是否仍有可用订阅次数，以及用户点击同意后上报对应 `templateId` 次数 `+1`。
- 后端 `thirdparty-service` 发送微信订阅消息成功（`errcode=0`）时自动将对应模板剩余次数 `-1`（最低为 `0`）；若微信返回 `errcode=43101`（用户未授权/无剩余次数），自动将本地估算剩余次数清零，便于小程序下次重新引导授权。

## 涉及接口

| 方法 | Path | 鉴权 | 请求 | 响应 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/member/subscribe-messages/quota` | 登录 | Query：`templateId` 或 `templateIds`（支持逗号分隔或多参，最多 20 个） | `ApiResponse<CrmMemberSubscribeQuotaView>` |
| POST | `/api/bff/member/subscribe-messages/quota/increment` | 登录+签名 | JSON：`{ "templateId": "...", "templateIds": ["..."], "delta": 1 }`（`templateId` 与 `templateIds` 至少传一个，`delta` 可选默认 `1`，范围 `1..10`） | `ApiResponse<CrmMemberSubscribeQuotaView>` |
| POST（内部） | `/api/member/crm/subscribe-messages/quota/query` | 内部（BFF 转发） | `{ identity, templateIds }` | `ApiResponse<CrmMemberSubscribeQuotaView>` |
| POST（内部） | `/api/member/crm/subscribe-messages/quota/increment` | 内部（BFF 转发） | `{ identity, templateIds, delta? }` | `ApiResponse<CrmMemberSubscribeQuotaView>` |

## 鉴权与身份口径

- `GET /api/bff/member/subscribe-messages/quota` 为 **`登录`** 接口：必须带 `Authorization: Bearer <accessToken>`，GET 不需要签名；未携带 Token 返回 `401 AUTH_TOKEN_MISSING`。
- `POST /api/bff/member/subscribe-messages/quota/increment` 为 **`登录+签名`** 接口：必须带 `Authorization: Bearer <accessToken>`，以及 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。
- 当前用户 `(platform, appId, openId)` 完全由服务端登录态推导，不接受前端传入 `memberNo`、`openId`、`externalUserId`。
- 响应不返回 `openId`、`externalUserId`、`appId` 或手机号等敏感字段。

## 响应结构

```json
{
  "success": true,
  "code": "OK",
  "message": "success",
  "data": {
    "templateId": "H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc",
    "hasQuota": true,
    "remainingCount": 1,
    "items": [
      {
        "templateId": "H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc",
        "hasQuota": true,
        "remainingCount": 1,
        "totalGrantedCount": 1,
        "totalConsumedCount": 0,
        "lastSubscribedAt": "2026-11-26T15:35:00+08:00",
        "lastConsumedAt": null
      }
    ]
  }
}
```

- 单个 `templateId` 查询/累加：`templateId` 为该模板 ID，`hasQuota` 表示 `remainingCount > 0`，`remainingCount` 为该模板剩余次数。
- 多个 `templateIds` 查询/累加：`templateId` 为 `null`，`hasQuota` 为所有查询模板是否均有次数（全部 `> 0` 才为 `true`），`remainingCount` 为所有查询模板中的最小剩余次数；各模板独立结果见 `items` 数组。

## 常用模板 ID

- 优惠券到账：`H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc`
- 优惠券到期提醒：`P3XQDhzLckqPwjXpIltmK6edTDJQ0xxlIOJt4C1u7KQ`

## 错误码

- `MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_REQUIRED`：未传有效的 `templateId` / `templateIds`
- `MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_INVALID`：`templateId` 长度超过 128
- `MEMBER_SUBSCRIBE_QUOTA_TEMPLATE_TOO_MANY`：单次超过 20 个模板
- `MEMBER_SUBSCRIBE_QUOTA_DELTA_INVALID`：`delta` 不在 `1..10` 范围

## 前端调用建议

1. 业务操作前调 `GET /api/bff/member/subscribe-messages/quota?templateIds=tpl1,tpl2`，筛出 `items` 中 `hasQuota === false` 的模板再拉起 `Taro.requestSubscribeMessage`。
2. 弹窗回调中筛选结果为 `'accept'` 的模板 ID，调 `POST /api/bff/member/subscribe-messages/quota/increment`（带 BFF 登录态与写接口签名 Header）传入 `{ "templateIds": acceptedIds }` 即可一次完成 `+1`。

## 验证记录

- 后端代码提交：`45ffc7e8`（`uat` 分支，尚未合入 `prod`）。
- 本地编译：`mvn -q -Dcode.quality.skip=true -pl hellokitty-park-common,hellokitty-park-member-service,hellokitty-park-bff-service,hellokitty-park-thirdparty-service,hellokitty-park-admin-config-service -am test-compile` 通过。
- 单元测试：`MemberSubscribeQuotaServiceTest`、`BffMemberSubscribeMessageControllerTest` 全部通过。
- 契约核对：已对齐 `BffMemberSubscribeMessageController`、BFF `ApiSignatureFilter`（写接口 `POST` 走 `登录+签名`）与 `mini-program-api.md`、`api-change-log.md`。
