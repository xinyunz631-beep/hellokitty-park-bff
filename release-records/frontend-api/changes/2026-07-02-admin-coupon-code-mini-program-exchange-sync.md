# 管理端券码同步小程序兑换表

- 日期：2026-07-02
- 影响端：后端管理平台、hkp-admin、小程序、hkp-mp
- 类型：行为修复、响应字段补齐、无新增路径
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/coupon-code-mini-program-exchange-2026-07-02.md`

> 后续修订：同日 `2026-07-02-admin-coupon-code-short-exchange-code.md` 已把新生成自有码调整为独立 8 位短 `exchangeCode`。本文件保留早期“同步兑换表”背景，最新前端展示和小程序兑换口径以后续短兑换码记录为准。

## 涉及接口

| 端 | 方法 | 路径 | 变化 |
| --- | --- | --- | --- |
| 后端管理平台 | GET | `/api/admin-config/marketing/coupon-codes` | 列表记录补齐 `exchangeCode/exchangeStatus/exchangeMemberNo/exchangeMemberName/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo` |
| 后端管理平台 | POST | `/api/admin-config/marketing/coupon-codes/generate` | 生成的每条 `couponNo` 同步写入 `promotion_coupon_exchange_code`，作为小程序兑换码 |
| 后端管理平台 | POST | `/api/admin-config/marketing/coupon-codes/import` | 导入的每条 `couponNo` 同步写入 `promotion_coupon_exchange_code`，作为小程序兑换码 |
| 后端管理平台 | PATCH | `/api/admin-config/marketing/coupon-codes/{id}/status` | 停用、作废、过期状态同步影响小程序兑换可用性；已兑换记录不会被覆盖回可用 |
| 小程序 | POST | `/api/bff/promotion/coupons/exchange` | 路径和入参不变，继续提交 `{ "exchangeCode": "后台 couponNo" }` |

## 后端行为

- 管理端券码台账仍以 `admin_marketing_coupon_code.couponNo` 为运营展示码。
- 新增同步逻辑会把 `couponNo` 写入 `promotion_coupon_exchange_code.exchange_code`，`couponTemplateId/templateNo/templateId` 写入 `template_no`。
- 后台 `codeStatus` 映射为小程序兑换表状态：可用类状态写 `AVAILABLE`，过期写 `EXPIRED`，停用/作废写 `DISABLED`，已兑换保持 `USED`。
- 券码列表和详情通过 `promotion_coupon_exchange_code` 回显兑换运行态；历史未同步数据返回 `exchangeStatus=NOT_SYNCED`。

## 前端影响

- hkp-admin 不需要新增接口；券码列表/详情可直接读取新增兑换运行态字段。
- hkp-mp 不需要新增接口；兑换中心继续调用 `/api/bff/promotion/coupons/exchange`，输入后台导出的 `couponNo`。
- 对历史未同步券码，管理端可展示 `NOT_SYNCED` 或“待后端同步”。

## 鉴权和签名

- 管理端接口继续由 admin gateway 或 console 权限层鉴权，不使用小程序 JWT。
- 小程序兑换接口保持 `登录+签名`：`Authorization: Bearer <accessToken>`，写请求携带 `X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature`。

## 验证

- 本轮只做代码和契约记录更新，未执行本地编译或生产接口验证。
- 发布 `admin-config` 后建议验证：后台生成 1 条券码，使用返回的 `couponNo` 调小程序兑换接口，预期兑换成功并在后台券码列表看到 `exchangeStatus=USED`、`issuedCouponNo` 有值。
