# 管理后台小程序广告删除接口

日期：2026-06-09

## 变更

- 新增 `DELETE /api/content/mini-program/ad-pages/{id}`：逻辑删除广告页面，`id` 支持 `page.id`、`pageCode`、`pageNo`。
- 新增 `DELETE /api/content/mini-program/ad-slots/{id}`：逻辑删除广告资源位，`id` 支持 `slot.id`、`slotCode`、`slotNo`。
- 新增 `DELETE /api/content/mini-program/ads/{id}`：逻辑删除广告，`id` 支持 `ad.id`、`adNo`。
- 新增管理后台权限 `CONTENT_MINI_PROGRAM_AD_DELETE` 和 `API_ADMIN_MINI_PROGRAM_AD_DELETE`，`SUPER_ADMIN` 默认拥有。

## 前端影响

- 广告页、资源位、广告列表可接入删除按钮。
- 删除接口响应为 `ApiResponse<Void>`，业务数据为 `null`。
- 删除为逻辑删除：后端将本实体 `deleted=true`、`status=DISABLED`，列表、详情、排序和小程序读取均不返回已删除记录。
- 资源位和广告查询会过滤已删除父级页面或资源位，避免展示无父级配置。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 需要后端管理平台账号具备 `API_ADMIN_MINI_PROGRAM_AD_DELETE` API 权限；删除按钮可按 `CONTENT_MINI_PROGRAM_AD_DELETE` 控制显示。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 本地已通过：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am test`。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `admin-config,order,thirdparty`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`。
- UAT SQL：已用已部署 admin-config jar 内的 `V14__add_mini_program_ad_delete_permissions.sql` 补执行权限数据。
- UAT 验证补充（2026-06-09）：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/content/mini-program/ad-pages?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态列表已验证：`GET /api/content/mini-program/ad-pages?page=1&size=1`、`/ad-slots`、`/ads` 均返回 `200 OK`，且响应包含前端所需 `id/pageId/slotId/operator/fieldConfig/adName` 等字段。
- UAT 登录态安全删除路由已验证：对不存在 ID 执行 `DELETE /api/content/mini-program/ad-pages/codex-nonexistent-20260609`、`/ad-slots/codex-nonexistent-20260609`、`/ads/codex-nonexistent-20260609` 分别返回 `400 ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND`、`400 ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND`、`400 ADMIN_MINI_PROGRAM_AD_NOT_FOUND`。
- 登录态真实删除需准备可删除测试数据后复验，避免误删 UAT 正在展示的广告配置。
