# 2026-06-03 微信小程序登录 500 修复发布记录

## 背景

小程序调用：

```text
POST /bff/api/bff/auth/mini-program/login
```

公网返回：

```json
{"success":false,"code":"INTERNAL_ERROR","message":"/api/bff/auth/mini-program/login failed","data":null}
```

服务端日志显示根因：

```text
UnknownContentTypeException: Could not extract response: no suitable HttpMessageConverter found for response type [java.util.Map<java.lang.String, java.lang.Object>] and content type [text/plain]
```

## 根因

微信 `jscode2session` 接口返回的是 JSON 文本，但 `Content-Type` 为 `text/plain`。

原代码直接使用 `RestClient` 将响应反序列化为 `Map<String, Object>`，Spring 找不到 `text/plain -> Map` 的转换器，导致进入全局异常并返回 500。

## 修复

- 微信登录响应先按 `String` 接收。
- 使用项目统一 `tools.jackson.databind.ObjectMapper` 解析 JSON 文本。
- 微信返回 `errcode` 时抛出业务异常 `MINI_PROGRAM_WECHAT_LOGIN_FAILED`，不再返回 `INTERNAL_ERROR`。
- 空响应返回 `MINI_PROGRAM_WECHAT_EMPTY_RESPONSE`。
- 非 JSON 响应返回 `MINI_PROGRAM_WECHAT_RESPONSE_INVALID`。
- BFF 日志保留业务 DEBUG，但关闭 Apache HttpClient 底层 wire/header DEBUG，避免微信请求 URL 中的 app secret 继续进入日志。
- 在 `application.yml` 中补充 Spring Boot 日志级别，避免运行态日志级别覆盖 logback 配置。

## 影响接口

```text
POST https://hellokitty-uat.yoursite.xin/bff/api/bff/auth/mini-program/login
```

## 验证

本地验证：

```text
mvn -pl hellokitty-park-bff-service -am test
```

结果：

```text
BUILD SUCCESS
```

## 提交

```text
4370ca1 fix(bff): 修复微信登录响应解析
5c8be5e fix(bff): 禁止 HttpClient wire debug 泄露密钥
c85408f fix(bff): 强制关闭 HttpClient 敏感调试日志
```
