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
- UAT 验证：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `DELETE /api/content/mini-program/ads/999999999` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- 登录态删除业务流需前端联调时再验证，避免误删真实配置。
