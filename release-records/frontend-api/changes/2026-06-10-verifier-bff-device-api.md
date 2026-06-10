# 商米核销 App BFF 免登录设备接口

## 基本信息

- 日期：2026-06-10
- 环境：UAT
- 影响端：商米核销 App
- 变更类型：接口路径调整/鉴权调整/设备号交易员

## 变更摘要

商米核销 App 不再走员工账号密码登录，不保存 Bearer Token。APK 以本机生成的 `deviceNo` 作为交易员标识，请求统一切到 BFF 入口：

```text
POST /api/bff/verifier/coupon-verifications/verify
GET  /api/bff/verifier/coupon-verifications?page=1&pageSize=100&deviceNo=...
```

BFF 入口为公开设备接口，不要求小程序 JWT 和签名；后端继续由 admin-config 核销服务保存核销记录、处理重复核销锁，再调用 `hellokitty-park-thirdparty-service` 转发智游宝真实核销。

## 请求变化

核销请求：

```json
{
  "couponCode": "TICKET-2026-001",
  "deviceNo": "SUNMI-T2-a1b2c3d4e5f60708"
}
```

兼容字段：

- `couponNo` 兼容 `couponCode`
- `deviceCode`、`terminalNo` 兼容 `deviceNo`

## 前端影响

- APK 启动后直接进入核销页，不再展示登录页。
- “我的”页展示 `设备-{deviceNo}` 和设备号。
- 核销和服务端记录刷新都必须传 `deviceNo`。
- 响应字段保持 `verificationNo/couponCode/couponName/status/operatorName/verifiedAt/message` 不变。

## 验证记录

- BFF 本地编译通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile`。
- APK 本地构建通过：`./gradlew testDebugUnitTest assembleDebug`。
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 BFF，并启动 `hellokitty-park-thirdparty-service`；两个服务 health 均为 `UP`。
- UAT 匿名 `GET /api/bff/verifier/coupon-verifications?page=1&pageSize=3&deviceNo=SUNMI-TEST-DEVICE` 返回 200，按设备号返回当前设备核销记录。
- UAT 匿名 `POST /api/bff/verifier/coupon-verifications/verify` 已进入 `BFF -> admin-config -> thirdparty-service -> 智游宝` 链路；当前返回 `ADMIN_COUPON_THIRDPARTY_UNAVAILABLE`，服务端日志显示缺少智游宝核销交易名配置。
