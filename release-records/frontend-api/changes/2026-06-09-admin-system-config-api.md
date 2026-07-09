# 管理后台系统配置接口

日期：2026-06-09

## 变更

- 新增 `GET /api/admin-config/system/configs`：分页查询系统设置配置。
- 新增 `POST /api/admin-config/system/configs`：新增系统设置配置。
- 新增 `PUT /api/admin-config/system/configs/{id}`：编辑系统设置配置，`id` 为 `configId`。
- 新增 `admin_system_config` 表，使用索引列加 JSONB 快照保存前端 `SystemConfigRecord` 完整字段。
- 新增权限资源 `SYSTEM_CONFIG`、`SYSTEM_CONFIG_EDIT`、`API_ADMIN_SYSTEM_CONFIG_READ`、`API_ADMIN_SYSTEM_CONFIG_CREATE`、`API_ADMIN_SYSTEM_CONFIG_UPDATE`，默认授予 `SUPER_ADMIN`。

## 前端影响

- `hkp-admin/src/services/system-config.ts` 需要从裸 `/system/configs` 切换为 `/admin-config/system/configs`。
- 设备、字典、素材、通知、导出、集成、消息渠道、消息模板、消息记录、事件主题、事件场景、元事件和任务页可以共用该后端接口。
- 后端响应直接返回前端 `SystemConfigRecord` 字段形状；差异字段保存在 JSONB 快照中，不需要页面层按表结构适配。
- 本次不向 UAT 写入 mock 样例配置，发布后列表可能为空；测试数据应由营运工程师或前端联调时创建。

## 鉴权

- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`。
- 查询需要 `API_ADMIN_SYSTEM_CONFIG_READ`。
- 新增需要 `API_ADMIN_SYSTEM_CONFIG_CREATE`。
- 编辑需要 `API_ADMIN_SYSTEM_CONFIG_UPDATE`。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- UAT 已通过 Jenkins server-side job shell fallback 发布 `admin-config`，发布标识 `codex-admin-config-system-config-9a91f65`。
- UAT 健康检查：`GET http://127.0.0.1:8086/actuator/health` 返回 `200`、`status=UP`。
- UAT 已补执行 `V21__create_admin_system_config.sql`；`admin_system_config` 表存在，`API_ADMIN_SYSTEM_CONFIG_READ/CREATE/UPDATE` 权限资源存在并授予 `SUPER_ADMIN`。
- UAT 鉴权验证：匿名 `GET /api/admin-config/system/configs?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态验证：`GET /api/admin-config/system/configs?kind=devices&page=1&size=5` 返回 `200 OK`，当前 `total=0`。
- UAT 写接口无污染验证：`POST /api/admin-config/system/configs` 使用非法 `kind` 返回 `400 ADMIN_SYSTEM_CONFIG_KIND_INVALID`；`PUT /api/admin-config/system/configs/codex_missing_no_write` 返回 `400 ADMIN_SYSTEM_CONFIG_NOT_FOUND`；验证后 `admin_system_config` 行数仍为 `0`。
