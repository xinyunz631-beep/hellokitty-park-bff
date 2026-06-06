# 管理后台登录图形验证码新增

## 基本信息

- 日期：2026-06-06
- 影响端：后端管理平台
- 变更类型：鉴权变更 / 新增接口 / 请求字段变更
- 来源模块：`hellokitty-park-admin-config-service`
- 来源代码：
  - `src/main/java/com/example/hellokitty/adminconfig/controller/AdminConsoleAuthController.java`
  - `src/main/java/com/example/hellokitty/adminconfig/auth/AdminConsoleLoginRequest.java`
  - `src/main/java/com/example/hellokitty/adminconfig/service/AdminConsoleCaptchaService.java`
  - `src/main/resources/db/migration/V8__seed_uat_admin_account.sql`

## 变更摘要

管理后台登录新增简单图形验证码。前端登录页先调用公开验证码接口获取 `captchaKey` 和 PNG Base64 图片，登录时必须提交 `captchaKey` 与用户输入的 `captchaCode`。验证码服务端内存保存，5 分钟过期，登录校验时一次性消费。

同时新增一个 UAT 简单超级管理员账号 `admin`，绑定 `SUPER_ADMIN` 角色；口令按交付口令设置，不写入接口记录。

## 新增接口

| 方法 | Path | 鉴权 | 请求 | 响应 | 前端动作 |
| --- | --- | --- | --- | --- | --- |
| GET | `/api/admin-config/auth/captcha` | 公开 | 无 | `AdminConsoleCaptchaResponse` | 登录页加载和刷新验证码时调用 |

### `AdminConsoleCaptchaResponse`

| 字段 | 说明 |
| --- | --- |
| `captchaKey` | 验证码标识，登录时随 `captchaCode` 一起提交 |
| `imageBase64` | PNG 图片 Base64，不包含 `data:image/png;base64,` 前缀 |
| `expiresIn` | 有效秒数，当前为 300 |

## 登录请求变化

| 字段 | 变更前 | 变更后 |
| --- | --- | --- |
| `username` | 必填 | 必填 |
| `password` | 必填 | 必填 |
| `captchaKey` | 无 | 必填 |
| `captchaCode` | 无 | 必填 |

## 前端必须处理

- 登录页进入时调用 `/api/admin-config/auth/captcha`。
- 将 `imageBase64` 拼成 `data:image/png;base64,<imageBase64>` 显示。
- 用户点击验证码图片或验证码错误后重新调用验证码接口。
- 登录请求体提交 `username`、`password`、`captchaKey`、`captchaCode`。
- 验证码一次性消费；即使用户名或密码错误，也建议刷新验证码后再重试。

## 主要错误码

| HTTP | code | 说明 |
| --- | --- | --- |
| 400 | `ADMIN_AUTH_CAPTCHA_REQUIRED` | 未提交验证码标识或验证码 |
| 400 | `ADMIN_AUTH_CAPTCHA_EXPIRED` | 验证码不存在或已过期 |
| 400 | `ADMIN_AUTH_CAPTCHA_INVALID` | 验证码输入错误 |
| 400 | `ADMIN_AUTH_CAPTCHA_BUILD_FAILED` | 服务端生成验证码图片失败 |
| 400 | `ADMIN_AUTH_LOGIN_FAILED` | 用户名或密码错误 |

## 验证

- 本地 Maven 编译验证：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- UAT 部署后需验证：
  - `GET /api/admin-config/auth/captcha` 返回 `200 OK`、`captchaKey`、`imageBase64`。
  - 登录不传验证码返回 `400 ADMIN_AUTH_CAPTCHA_REQUIRED` 或参数校验错误。
  - 登录传错验证码返回 `400 ADMIN_AUTH_CAPTCHA_INVALID`。
  - 使用正确验证码和 UAT 管理账号登录返回 `200 OK`。
