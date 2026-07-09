# 微信小程序登录 500 修复归档

## 变更文件

```text
hellokitty-park-bff-service/src/main/java/com/example/hellokitty/bff/miniprogram/DefaultMiniProgramIdentityClient.java
hellokitty-park-bff-service/src/main/resources/application.yml
hellokitty-park-bff-service/src/main/resources/logback-spring.xml
```

## 修复点

- 兼容微信 `jscode2session` 返回 `Content-Type: text/plain` 的 JSON 文本。
- 避免 Spring `UnknownContentTypeException` 导致 BFF 返回 500。
- 微信 code 过期、已使用、无效等场景返回业务错误码。
- 禁止 Apache HttpClient 底层 DEBUG 输出，避免微信 app secret 继续落日志。
- 同时在 Spring Boot `logging.level` 和 logback 中压制敏感底层 HTTP 日志。

## 无数据库变更

本次不涉及 SQL。
