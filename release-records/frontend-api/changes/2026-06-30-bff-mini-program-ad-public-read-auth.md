# 小程序广告读取接口恢复公开访问

日期：2026-06-30

## 背景

小程序首页、会员码主题图、热玩项目和活动详情都依赖 BFF 小程序广告读取接口。当前 UAT 匿名访问 `GET /api/bff/content/mini-program/ads?pagecode=index` 返回 `401 AUTH_TOKEN_MISSING`，导致首页公开运营配置读取前先触发鉴权错误。

## 变更

- `GET /api/bff/content/mini-program/ads` 恢复公开读取。
- `GET /api/bff/content/mini-program/slots/{slotCode}/ads` 恢复公开读取。
- `GET /api/bff/content/mini-program/ads/{id}` 恢复公开读取。
- `GET/POST /api/bff/content/mini-program/ads/{id}/like` 仍要求登录态，避免公开读白名单误放开用户喜欢状态和写入。

## 前端影响

- 小程序读取首页运营配置、单资源位列表和广告详情时不需要等待会员登录态。
- 前端无需改路径或字段；发布 BFF 后，Network 面板不应再出现广告读取的首个匿名 `401`。
- 点赞/喜欢状态仍应在登录后调用，未登录时保持登录守卫。

## 验证

- 本地 `JwtAuthenticationFilterTest` 覆盖广告读取公开、点赞状态和写入仍受保护。
- 待发布 `bff` 后复验：
  - `GET /api/bff/content/mini-program/ads?pagecode=index` 返回 `200`。
  - `GET /api/bff/content/mini-program/slots/index_hot_project/ads` 返回 `200`。
  - `GET /api/bff/content/mini-program/ads/{id}` 返回 `200` 或稳定业务错误。
  - 匿名 `GET/POST /api/bff/content/mini-program/ads/{id}/like` 仍返回 `401 AUTH_TOKEN_MISSING`。
