# 核销 APK 登录错误透传修复

## 现象

`POST /api/bff/verifier/auth/login` 调用 admin-config 返回账号、密码或角色业务错误时，Feign 熔断包装异常未被 BFF 识别，外部响应被统一转换为 HTTP 500 和路径失败提示。

## 调整

- BFF 登录控制器沿异常链查找真实 `FeignException`。
- 恢复透传 admin-config 的业务错误码和中文提示。
- 非 Feign 的未知运行时异常仍按原有全局异常逻辑处理。

## 发布范围

- `hellokitty-park-bff-service`

生产 `admin` 核销账号的密码和 `VERIFIER_OPERATOR` 角色属于运行数据校准，不写入代码或 APK。

## 生产运行配置

- `admin-config.env` 与 `bff.env` 必须配置相同的 `ADMIN_CONSOLE_JWT_SECRET`。
- 否则登录接口虽然能返回 Token，后续核销和记录接口会返回 `VERIFIER_AUTH_TOKEN_INVALID`，提示“核销登录令牌签名不正确”。
