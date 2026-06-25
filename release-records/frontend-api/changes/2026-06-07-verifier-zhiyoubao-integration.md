# 商米核销 App 接入智游宝

## 基本信息

- 日期：2026-06-07
- 分支：`uat`
- 提交：`b0020b1 feat(verifier): 新增智游宝券码核销链路`
- 发布环境：UAT
- 影响端：商米核销 App
- 变更类型：新增接口、鉴权、权限数据、数据表

## 变更摘要

新增商米核销 App 专用账号密码登录、券码核销和本人核销记录接口。智游宝网关调用由后端 `thirdparty-service` 完成，APK 不保存供应商凭据。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/verifier/auth/login` | APK 演示登录 | 使用拥有 `VERIFIER_OPERATOR` 角色的后台账号密码换取 Token | 保存 `data.accessToken`，后续发送 Bearer Token |
| POST | `/api/admin-config/coupon-verifications/verify` | APK 本地模拟核销 | 服务端防重复并调用智游宝主动核销交易 | 提交原始券码和设备唯一标识 |
| GET | `/api/admin-config/coupon-verifications` | 仅本机 Room 记录 | 返回当前操作员的服务端核销记录 | 登录后或进入记录页时同步 |

## 请求变化

- 新增字段：核销请求 `couponCode`、`deviceNo`
- 删除字段：无
- 必填变化：登录 `username`、`password` 必填；核销 `couponCode`、`deviceNo` 必填
- Header/鉴权变化：核销和记录接口必须携带 `Authorization: Bearer <accessToken>`
- 权限变化：新增 `VERIFIER_OPERATOR` 角色、`API_ADMIN_COUPON_VERIFY` 和 `API_ADMIN_COUPON_RECORD_READ`

## 响应变化

- 新增字段：`verificationNo`、`couponCode`、`couponName`、`status`、`operatorName`、`verifiedAt`、`message`
- 删除字段：无
- 业务码/错误码：`ADMIN_AUTH_VERIFIER_ROLE_REQUIRED`、`ADMIN_COUPON_ALREADY_VERIFIED`、`ADMIN_COUPON_VERIFICATION_BUSY`、`ADMIN_COUPON_VERIFICATION_REJECTED`、`ADMIN_COUPON_THIRDPARTY_UNAVAILABLE`
- 数据行为：成功券码不可重复核销；失败记录可重试；记录接口只返回当前操作员数据

## 前端改造

- 是否需要改造：是
- 改造点：关闭默认演示模式，切换真实 UAT HTTPS 地址和专用登录接口；核销及记录请求发送 Bearer Token
- 兼容策略：Debug 构建仍可通过 `-PHKP_DEMO_MODE=true` 显式启用离线演示

## 服务端配置

- 必须配置智游宝 `gateway-url`、`corp-code`、`username`、`private-key`
- 必须由智游宝提供主动核销 `transaction-name` 和包含 `${couponCode}`、`${deviceNo}` 的 XML 业务报文模板
- 禁止使用核销状态查询交易代替主动核销交易

## 验证记录

- 后端：Java 23 执行 admin-config、thirdparty 及依赖模块测试通过，新增测试 6 个
- APK：执行 `./gradlew testDebugUnitTest assembleDebug` 通过
- Jenkins：`hellokitty-park-deploy #20`，分支 `uat`，模块 `admin-config`、`thirdparty`，结果 `SUCCESS`
- 服务状态：`admin-config` 和 `thirdparty` 均由 Supervisor 管理并恢复 `RUNNING`；8086、8089 健康检查均为 `UP`
- 公网状态：`GET /api/admin-config/status` 返回 HTTP 200
- 登录边界：无效账号调用 `POST /api/admin-config/verifier/auth/login` 返回 HTTP 400、`ADMIN_AUTH_LOGIN_FAILED`
- 鉴权边界：匿名调用核销记录接口返回 HTTP 401、`ADMIN_AUTH_TOKEN_MISSING`
- 待联调：UAT 仍需配置智游宝网关凭据、主动核销交易名、XML 模板，并使用供应商测试券完成真实核销
