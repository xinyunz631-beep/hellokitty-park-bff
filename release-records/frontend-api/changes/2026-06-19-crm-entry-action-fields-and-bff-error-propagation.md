# CRM 入口动作字段显式出参与券/K 币错误语义收紧

## 背景

- `hkp-admin@e99628f` 最新券探针文档确认：CRM 入口列表虽然能返回展示卡片，但当前只暴露 `extraPayload`，没有把 `templateNo/couponTemplateId/exchangeCode/couponQuantity` 抬成显式字段。
- 同时，小程序调用 `POST /api/bff/promotion/coupons/claim`、`POST /api/bff/promotion/coupons/exchange`、`POST /api/bff/member/kcoin/exchanges` 时，如果下游 promotion/member 返回业务错误，BFF 之前会把它们统一打成 `500 INTERNAL_ERROR`，前端无法区分“模板未配置”“余额不足”“兑换码无效”等业务态。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/crm/entries/coupons`、`/api/bff/crm/entries/exchanges`、`/api/bff/crm/entries/items/{itemNo}` | 只能从 `extraPayload` 间接猜动作字段 | `CrmEntryConfigItemView` 显式返回 `templateNo/couponTemplateId/exchangeCode/couponQuantity` | 前端后续可直接读取显式字段，不必再手动解析 `extraPayload` |
| GET | `/api/admin-config/crm/entries/items`、`/active`、`/{itemNo}` 及 `/crm/p1/items/**` 兼容路径 | 管理端读到的是展示字段 + 原始 `extraPayload` | 管理端读接口也显式回填券/兑换动作字段 | 管理端配置页可直接校验动作字段是否齐全 |
| POST | `/api/bff/promotion/coupons/claim` | 下游业务错误经 Feign 冒泡后常被包装成 BFF `INTERNAL_ERROR` | BFF 解析下游 `code/message` 并透传稳定业务错误 | 前端按稳定业务码展示“不可领取/库存不足/超限”等文案 |
| POST | `/api/bff/promotion/coupons/exchange` | 下游业务错误常被包装成 BFF `INTERNAL_ERROR` | BFF 透传下游业务错误 | 前端可区分兑换码不存在、已使用、已过期等业务态 |
| POST | `/api/bff/member/kcoin/exchanges` | 下游业务错误常被包装成 BFF `INTERNAL_ERROR` | BFF 透传 member-service 业务错误 | 前端可区分余额不足、库存不足、兑换模板未配置等业务态 |

## 后端实现

- `CrmEntryConfigItemView` 新增可选字段：
  - `templateNo`
  - `couponTemplateId`
  - `exchangeCode`
  - `couponQuantity`
- `CrmConfigRepository.mapEntryConfigItem(...)` 从 `extraPayload` 解析上述字段，并在管理端与 BFF CRM 入口读接口统一显式返回。
- `BffPromotionController` 对 `quote/lock/confirm/release/claim/exchange/refund-return` 统一补 Feign 业务失败解析；下游返回 JSON 错误体时，优先透传原始 `code/message`。
- `BffMemberKcoinController` 对 `balance/ledgers/exchanges` 补同样的 Feign 业务失败解析，特别是 `exchanges` 不再把下游业务错误统一包装成 `INTERNAL_ERROR`。

## 前端影响

- 小程序和管理端后续可以直接依赖 `CrmEntryConfigItemView.templateNo/couponTemplateId/exchangeCode/couponQuantity` 判断入口是否已完成真实动作配置。
- BFF 仍不会替前端自动把 `itemNo` 转成 `templateNo` 或 `exchangeCode`；前端或运营仍需使用正确的动作字段发起领取/兑换。
- 本次没有新增路径，属于既有读接口字段补齐和既有写接口错误语义收紧。

## 验证

- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-bff-service,hellokitty-park-admin-config-service -am compile`
- `git diff --check`
- 运行时代码提交：`a561839 fix(multi): 收紧CRM入口动作字段和券错误透传`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,bff`
- UAT 验证：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` -> `200 UP`
  - 匿名 `GET /api/bff/crm/entries/exchanges` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/bff/member/kcoin/exchanges` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `POST /api/bff/promotion/coupons/claim` -> `401 AUTH_TOKEN_MISSING`
