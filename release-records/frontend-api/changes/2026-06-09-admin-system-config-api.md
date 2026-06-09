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
- 待发布 UAT 后验证：匿名 `GET /api/admin-config/system/configs` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`；登录态列表、最小新增和编辑返回 `200 OK`；`V21__create_admin_system_config.sql` 表和权限数据生效。
