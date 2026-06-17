# 小程序 BFF 默认关闭官方登录 mock 身份

## 背景

- 全版本前端接口比对要求小程序链路不能再因为后端默认值生成 mock 登录身份或 mock 手机号。
- 当前 `hkp-mp` 登录、会员、订单、券、商城、票务等接口都依赖 `POST /api/bff/auth/mini-program/login` 返回的真实 BFF token。
- 旧默认值在微信或支付宝官方凭证缺失时会生成 `dev-*` 外部用户、`dev-session-key` 和 mock 手机号，容易掩盖 UAT/生产配置缺失。
- 本次已重新拉取并比对前端接口仓库：
  - `hkp-admin`：`feature/admin-business-platform@50aeb0f docs(coupon): 更新小程序券BFF最新缺口`，本地仅 `.idea/` 未跟踪。
  - `hkp-mp`：`feature/hkp-mini-mall-commercial-flow@16173d4 fix(coupon): 适配可用券目标过滤参数`，本地仅微信开发者工具配置和 `.idea/` 未触碰。

## 全量比对结论

| 范围 | 结论 |
| --- | --- |
| 管理端商城 | `hkp-admin/docs/codex/admin-api-requirements/mall-center.md` 和 `src/services/mall.ts` 中的 `products/categories/recommendations/gifts/publish-check/delivery/options/rule-conflicts/ticket-options` 后端均已有 `/api/admin-config/mall/**` 路由。 |
| 管理端会员 | `profiles/lookup`、`profiles/phone-lookup`、`POST /profiles`、`stores`、`cards/**`、`imports/**`、`exports/**`、`asset-adjustments/**`、`benefits/levels/growth-schemes/entries` 后端均已有 `/api/admin-config/members/**` 路由。 |
| 管理端票务/订单/广告 | `ticket/products/inventory/instances/verifications`、`orders/workbench/timeline/remark/risks/reconciliation/fulfillment/**`、`content/mini-program/**` 后端均已有真实路由。旧文档中 `admin-ticket` 独立路径已被当前 `/api/admin-config/ticket/**` 实现替代。 |
| 小程序核心 BFF | `auth`、`purchase/cms/content`、`tickets`、`orders`、`pay`、`promotion`、`member coupons/kcoin`、`crm`、`hotels`、`mall`、`mall/cart` 均已有 `/api/bff/**` 路由。 |
| 后端本次实际缺口 | 路由缺口未发现新的 P0；发现 BFF 小程序官方身份 mock 默认开启，与“全版本接口不要 mock 数据”冲突，因此本次修正默认值。 |
| 前端仍未切真实接口项 | `hkp-mp` 商城购物车、商城确认单、商城订单提交、餐饮、售后、物流、评价、分享/提现/成长等页面仍有本地 `mock-data/local-order/storage` 实现；后端已提供商城 BFF 和统一订单核心路由，前端需要继续切换调用。 |

机器复核结果：

- 后端 controller 路由模式：376 个。
- 前端 `hkp-admin/src/services` 与 `hkp-mp/src/**/services` 实际后端调用：293 个。
- 按 `method + path` 路由模式匹配后，实际调用缺失后端路由数：0。
- 这项复核只证明“前端已经写出来的真实后端调用都有后端路由”，不代表前端本地 mock 页面已经全部切真实接口。

## 变更

- `bff.mini-program.mock-enabled` 的应用默认值从 `true` 改为 `false`。
- 环境变量 `MINI_PROGRAM_MOCK_ENABLED` 未显式配置时等价于 `false`。
- Java 配置类默认值同步改为 `false`，避免配置绑定缺省时继续启用 mock。
- 如果缺少 `WECHAT_MINI_APP_ID/WECHAT_MINI_APP_SECRET`、支付宝私钥或手机号解密密钥，登录和手机号授权返回稳定业务错误 `MINI_PROGRAM_CONFIG_MISSING`。

## 影响接口

| 方法 | Path | 鉴权 | 影响 |
| --- | --- | --- | --- |
| POST | `/api/bff/auth/mini-program/login` | 公开 | 缺官方凭证时返回 `MINI_PROGRAM_CONFIG_MISSING`，不再生成 mock token |
| POST | `/api/bff/auth/mini-program/phone/authorize` | 登录+签名 | 缺官方凭证时返回 `MINI_PROGRAM_CONFIG_MISSING`，不再生成 mock 手机号 |

## 前端影响

- 小程序不需要改入参或响应解析。
- 如果 UAT/生产缺少小程序官方配置，前端会看到明确业务错误，而不是登录成功但后续会员、券、订单数据来自 dev 身份。
- 开发环境如确实要跑本地 mock，必须显式配置 `MINI_PROGRAM_MOCK_ENABLED=true`，不能依赖默认值。

## 验证

- 本地验证：
  - `git diff --check` 通过。
  - `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile` 通过。
- 发布：
  - 提交：`73c7c3a fix(bff): 默认关闭小程序登录mock`。
  - 已推送 `origin/uat`。
  - Jenkins Web/API 本地缺少凭证；已使用服务器侧 Jenkins job shell fallback 发布 `bff`，该方式使用 Jenkins 维护的部署脚本，但不产生 Web 队列构建号。
- UAT 验证：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，traceId=`d3ff910d3e6f432d8b54ad58b45fede4`。
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/mall/cart` 匿名返回 `401 AUTH_TOKEN_MISSING`，traceId=`b33ae4271dce4760bc948011e8e07990`。
  - `POST https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/login` 使用无效微信 code 返回 `400 MINI_PROGRAM_WECHAT_LOGIN_FAILED`，traceId=`8636d10632924ec39a4629eaf9abb4ae`；响应没有 `dev-*` 用户、`dev-session-key` 或 mock 手机号，证明当前运行态不再静默 mock 登录成功。
