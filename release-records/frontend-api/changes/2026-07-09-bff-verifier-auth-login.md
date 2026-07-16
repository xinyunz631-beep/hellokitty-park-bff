# 商米核销 App BFF 登录鉴权

> 2026-07-15 起内部登录链路已改为 `BFF -> order-service`，不再代理 `admin-config`；对外接口保持不变，详见 [BFF 与 admin-config 运行时彻底解耦](2026-07-15-bff-admin-config-verifier-auth-decoupling.md)。

## 背景

2026-06-10 起商米核销 BFF 改为设备号匿名核销。现恢复核销员账号登录，核销和记录查询需携带 admin-config 签发的 Bearer Token。

## 变更摘要

| 方法 | Path | 变更前 | 变更后 |
| --- | --- | --- | --- |
| POST | `/api/bff/verifier/auth/login` | 不存在 | 公开；代理 `POST /api/admin-config/verifier/auth/login` |
| POST | `/api/bff/verifier/ticket-verifications/verify` | 公开 | Bearer 核销 Token |
| GET | `/api/bff/verifier/ticket-verifications` | 公开 | Bearer 核销 Token |
| POST | `/api/bff/verifier/coupon-verifications/verify` | 公开 | Bearer 核销 Token |
| GET | `/api/bff/verifier/coupon-verifications` | 公开 | Bearer 核销 Token |
| GET | `/api/bff/verifier/app/config` | 公开 | 公开（不变） |

## 登录

```http
POST /api/bff/verifier/auth/login
Content-Type: application/json

{
  "username": "verifier01",
  "password": "******"
}
```

成功响应 `data` 结构与 admin-config 一致，APK 保存 `accessToken` 并在后续核销接口发送：

```http
Authorization: Bearer <accessToken>
```

## 操作员标识

BFF 在校验 Token 后，将 order-service 请求的 `operatorName` 写为：

```text
{username}@{deviceNo}
```

APK 仍提交 `deviceNo`，无需传 `operatorName`。

## 错误码

| code | 说明 |
| --- | --- |
| `VERIFIER_AUTH_TOKEN_MISSING` | 未携带 Bearer Token |
| `VERIFIER_AUTH_TOKEN_INVALID` | Token 格式或签名不正确 |
| `VERIFIER_AUTH_TOKEN_EXPIRED` | Token 已过期 |
| `ADMIN_AUTH_LOGIN_FAILED` | 登录账号或密码错误（来自 admin-config 代理） |

## 影响端

- hkp-verifier-app：需登录后核销，v0.3.7+
- bff-service：新增 Feign、过滤器、登录代理
- order-service：`VerifyCouponRequest` 新增可选 `operatorName`

## 验证

- `VerifierJwtAuthenticationFilterTest`：Token 校验与路径豁免
- `JwtAuthenticationFilterTest`：公开路径与 verifier 路径分工
- APK `testDebugUnitTest`：AuthInterceptor 与 SessionStorage

## 发布记录（2026-07-09 PROD）

| 项 | 结果 |
| --- | --- |
| 后端模块 | `bff`、`order`、`pay`、`promotion`、`thirdparty` 双机 RUNNING |
| APK | `hkp-verifier-v0.3.7-release-signed.apk` 已上传 NG |
| `GET /api/bff/verifier/app/config` | 200，`latestVersionCode=10`，`v0.3.7` |
| 无 Token `POST .../ticket-verifications/verify` | 401 |
| APK 下载 | `https://ty.hellokittypark.cn/ng/hkp-verifier/apk/hkp-verifier-v0.3.7-release-signed.apk` 200 |

登录后真实核销联调待业务侧下单验收。
