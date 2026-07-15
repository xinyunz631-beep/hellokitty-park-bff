# BFF 与 admin-config 运行时彻底解耦

## 背景

核销登录曾由 BFF 通过 Feign 直接代理 `admin-config`，破坏了“BFF 只调用运行时业务服务，admin-config 只负责后台管理”的服务边界。本次全量扫描确认这是源码中最后一条 BFF 到 admin-config 的调用。

## 对外接口

APK 对外协议保持不变：

```http
POST /api/bff/verifier/auth/login
Content-Type: application/json

{
  "username": "verifier01",
  "password": "******"
}
```

请求字段、成功响应结构和业务错误码均不变。

## 内部链路

调整前：

```text
核券 APK -> BFF -> admin-config
```

调整后：

```text
核券 APK -> BFF -> order-service/runtime/verifier/auth
                    -> admin_access_account/role/permission
```

- `order-service` 校验账号密码、账号状态和 `VERIFIER_OPERATOR` 角色。
- BFF 签发并校验核销 Token，不再依赖 admin-config 的登录接口。
- BFF 新签发 Token 使用 `issuer=hellokitty-park-bff-service`；过渡期继续接受旧 `hellokitty-park-admin-config-service` issuer，避免已登录设备立刻失效。
- `admin-config` 删除 `/api/admin-config/verifier/auth/login` Controller 和公开白名单，只保留后台账号、角色、权限管理能力。

## 配置

- 新增推荐配置 `VERIFIER_JWT_SECRET`，仅用于 BFF 核销 Token。
- 未配置时兼容回退到现有 `ADMIN_CONSOLE_JWT_SECRET`，当前生产发布不要求同步新增密钥。
- 可选配置：`VERIFIER_JWT_ISSUER`、`VERIFIER_ACCESS_TOKEN_TTL`、`VERIFIER_REFRESH_TOKEN_TTL`。

## 发布

- 需要发布：`order`、`bff`、`admin-config`；`common` 变更随服务构建打包，不是独立运行模块。
- 先发布 `order`，再发布 `bff`，最后发布 `admin-config`；避免 BFF 已切换但 order 新认证接口尚未就绪。
- 不需要数据库迁移。
