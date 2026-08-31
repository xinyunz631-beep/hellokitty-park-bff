# 管理后台酒店生效时间兼容 YYYY-MM-DD

## 背景

生产房型套餐编辑页生效时间可填 `2026-09-01`（只有日期）。后端原先只接受 `YYYY-MM-DD HH:mm` 或 ISO-8601，保存返回 `400 ADMIN_HOTEL_TIME_INVALID`。

## 影响接口

| 方法 | 路径 | 鉴权 |
| --- | --- | --- |
| POST | `/api/admin-config/hotel/profiles` | 控制台登录 |
| PUT | `/api/admin-config/hotel/profiles/{id}` | 控制台登录 |
| POST | `/api/admin-config/hotel/rooms` | 控制台登录 |
| PUT | `/api/admin-config/hotel/rooms/{id}` | 控制台登录 |
| POST | `/api/admin-config/hotel/rules` | 控制台登录 |
| PUT | `/api/admin-config/hotel/rules/{id}` | 控制台登录 |

`effectiveAt` / `expiredAt` 现可提交：

- `YYYY-MM-DD`（按东八区当天 `00:00`）
- `YYYY-MM-DD HH:mm`
- `YYYY-MM-DD HH:mm:ss`
- ISO-8601

非法格式仍返回 `400 ADMIN_HOTEL_TIME_INVALID`。响应时间字段仍格式化为 `YYYY-MM-DD HH:mm`。

## 前端约束

1. 路径、方法、鉴权不变。
2. 房型套餐发布设置继续可填 `2026-09-01`，不必先改成日期时间选择器。
3. 需要精确到分钟时仍提交 `YYYY-MM-DD HH:mm`。

## 发布

- 待发生产 `admin-config`
