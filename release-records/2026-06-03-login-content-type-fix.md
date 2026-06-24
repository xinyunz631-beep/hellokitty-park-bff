# 2026-06-03 小程序登录请求 Content-Type 500 修复记录

## 背景

小程序登录接口在请求体是 JSON 字符串但未正确声明 `Content-Type: application/json` 时，公网 UAT 返回：

```json
{"success":false,"code":"INTERNAL_ERROR","message":"/api/bff/auth/mini-program/login failed","data":null}
```

复现请求：

```text
POST https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/login
```

## 根因一：请求 Content-Type 错误

`AuthController` 使用 `@RequestBody MiniProgramLoginRequest` 接收 JSON 请求体。

当客户端以错误的媒体类型提交请求时，Spring 会抛出请求体不可读或媒体类型不支持异常；原全局异常处理器没有单独处理这类客户端请求错误，最终落入通用异常处理并返回 `INTERNAL_ERROR` 500。

## 根因二：登录后置阶段异常未转义

使用新 code 且正确传递 `Content-Type: application/json` 后，请求能通过微信 code 交换阶段，但仍在 BFF 签发/保存登录态阶段返回通用 500。

该阶段包含 JWT 签名和 Redis 登录态存储。原代码对 JWT secret 空配置、Redis 运行时异常缺少明确业务异常转义，基础设施或配置问题会继续落入 `INTERNAL_ERROR`。

## 修复

- `HttpMessageNotReadableException` 返回 `400 REQUEST_BODY_INVALID`。
- `HttpMediaTypeNotSupportedException` 返回 `415 UNSUPPORTED_MEDIA_TYPE`。
- JWT secret 为空时返回 `AUTH_TOKEN_SECRET_MISSING`。
- JWT 签名失败时返回 `AUTH_TOKEN_SIGN_FAILED`。
- Redis 登录态读写异常返回 `AUTH_TOKEN_STORE_UNAVAILABLE`。
- 保留未知异常的 `500 INTERNAL_ERROR` 兜底，不改变业务登录逻辑。

## 验证

原工作区存在未跟踪的 `* 2.java` 副本，直接 Maven 会因重复类失败；已在干净临时 worktree 中验证：

```text
mvn -pl hellokitty-park-bff-service -am test
```

结果：

```text
BUILD SUCCESS
```

## 前端注意

正常调用仍应显式传：

```text
Content-Type: application/json
```
