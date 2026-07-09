# 管理端小程序广告接口前缀收口

- 日期：2026-06-26
- 影响端：后端管理平台、hkp-admin
- 类型：接口路径前缀变更 / 控制台边界收口 / 前端适配要求
- 后端模块：`hellokitty-park-admin-config-service`

## 背景

小程序运行态读取已从 admin-config 拆出，控制台 API 前缀统一归属 `/api/admin-config`。管理端小程序广告配置属于后台控制台能力，不再使用旧的 `/api/content/mini-program/**` 作为前端调用前缀。

## 路径变更

| 能力 | 旧 Path | 新 Path |
| --- | --- | --- |
| 广告页面 | `/api/content/mini-program/ad-pages` | `/api/admin-config/content/mini-program/ad-pages` |
| 广告页面详情/编辑/状态/删除 | `/api/content/mini-program/ad-pages/{id}` | `/api/admin-config/content/mini-program/ad-pages/{id}` |
| 广告资源位 | `/api/content/mini-program/ad-slots` | `/api/admin-config/content/mini-program/ad-slots` |
| 广告资源位详情/编辑/状态/删除 | `/api/content/mini-program/ad-slots/{id}` | `/api/admin-config/content/mini-program/ad-slots/{id}` |
| 广告列表/页面聚合 | `/api/content/mini-program/ads` | `/api/admin-config/content/mini-program/ads` |
| 广告详情/编辑/状态/删除 | `/api/content/mini-program/ads/{id}` | `/api/admin-config/content/mini-program/ads/{id}` |
| 广告排序 | `/api/content/mini-program/ads/sort` | `/api/admin-config/content/mini-program/ads/sort` |

## 前端适配

- `hkp-admin` 的小程序广告配置 service 需要把所有 `/content/mini-program/**` 请求改成 `/admin-config/content/mini-program/**`。
- 请求仍携带控制台登录态 `Authorization: Bearer <accessToken>`。
- 请求体、query、响应字段和错误码不因本次前缀收口变化。
- 小程序 C 端广告展示继续调用 `/api/bff/content/mini-program/**`，不调用 admin-config。

## 发布和验证

- 待发布模块：`admin-config`
- 数据库权限需要同步把 `API_ADMIN_MINI_PROGRAM_AD_*` 的 `apiPath` 更新到 `/api/admin-config/content/mini-program/**`。
- UAT 验证建议：
  - 匿名 `GET /api/admin-config/content/mini-program/ad-slots?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态 `GET /api/admin-config/content/mini-program/ad-slots?page=1&size=1` 返回 `200 success=true`。
  - 登录态旧路径 `/api/content/mini-program/ad-slots` 不再作为前端依赖。
