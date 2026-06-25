# 小程序运行态接口从 admin-config 拆出

- 日期：2026-06-26
- 分支：uat
- 提交：见本次提交
- 发布环境：未发布
- 影响端：小程序、hkp-mp、后端管理平台、hkp-admin
- 类型：内部上游迁移 / 管理端路径边界收口 / 无小程序外部路径变更

## 背景

BFF 小程序接口前缀是 `/api/bff`，控制台接口前缀是 `/api/admin-config`。此前 BFF 的 `AdminConfigClient` 把票务、酒店、商城、CMS 广告、CRM 入口、营销新人礼和验票核销等小程序运行态读取统一转发到 admin-config，导致控制台服务承担了运行态职责。

## 行为变更

- BFF 不再注入 `AdminConfigClient`，`client` 目录下删除 admin-config 专用客户端。
- 票务、酒店、商城展示、年卡、订单评价和验票核销改走 order-service runtime。
- CMS 资源位和小程序广告展示改走 menu-service runtime。
- CRM 入口展示改走 member-service runtime。
- 领券活动和新人礼弹窗改走 promotion-service runtime。
- admin-config 删除旧的 `/api/admin-config/mini-program/**`、`/api/admin-config/content/mini-program/**` 公共运行态承接入口和设备核销入口。
- 后台广告管理接口归一到 `/api/admin-config/content/mini-program/**`，需要控制台登录态。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| 多个 | `/api/bff/**` | BFF 内部转发 admin-config | BFF 内部转发 order/menu/member/promotion runtime | 小程序调用路径不变 |
| 多个 | `/api/admin-config/mini-program/**` | admin-config 公共运行态接口 | 删除 | 小程序不得直接调用 |
| 多个 | `/api/admin-config/content/mini-program/**` | 曾作为公开广告运行态读取 | 后台广告管理接口，控制台鉴权 | 管理端按控制台登录态调用 |
| POST/GET | `/api/admin-config/coupon-verifications/**`、`/api/admin-config/ticket-verifications/**` | admin-config 承接设备核销 | 删除，BFF 走 order runtime | APK/小程序不要再打 admin-config |

## 前端影响

- 小程序侧 `/api/bff` 调用路径、请求字段和响应字段不变。
- 管理端继续走 `/api/admin-config`；广告配置接口前缀统一到 `/api/admin-config/content/mini-program`。
- 后续如果有前端绕过 BFF 直连 `/api/admin-config/mini-program/**`，会失败，需要改回 `/api/bff/**`。

## 验证

- 本地边界扫描确认 BFF 不再引用 `AdminConfigClient/AdminConfigSnapshot/adminConfigClient`。
- 本地边界扫描确认新 runtime 代码不再引用 `com.example.hellokitty.adminconfig` 包。
- 本地 `bff,order,menu,member,promotion,admin-config -am compile` 通过。
