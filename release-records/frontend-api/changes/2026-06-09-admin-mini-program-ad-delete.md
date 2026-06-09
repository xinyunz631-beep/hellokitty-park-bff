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
- UAT 待发布工程师发布 admin-config 后验证：登录管理后台后分别调用 3 个 DELETE 接口，再确认对应列表/详情不返回已删除记录。
