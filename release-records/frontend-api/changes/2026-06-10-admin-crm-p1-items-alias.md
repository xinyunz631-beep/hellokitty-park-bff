# CRM P1 入口配置路径兼容

## 背景

`hkp-admin` 提交 `fbfd4973e763d9d155764dfc58f74562ce7e83ed` 的 `admin-config.ts` 调用 `/api/admin-config/crm/p1/items/**`，后端当前规范路径为 `/api/admin-config/crm/entries/items/**`。前端仓库只读，本次由后端补兼容别名。

## 变更范围

| 场景 | 兼容 Path | 等价真实 Path | 前端动作 |
| --- | --- | --- | --- |
| 查询会员功能入口全量配置 | `GET /api/admin-config/crm/p1/items` | `GET /api/admin-config/crm/entries/items` | 无需改前端 |
| 查询启用会员功能入口配置 | `GET /api/admin-config/crm/p1/items/active` | `GET /api/admin-config/crm/entries/items/active` | 无需改前端 |
| 查询会员功能入口配置详情 | `GET /api/admin-config/crm/p1/items/{itemNo}` | `GET /api/admin-config/crm/entries/items/{itemNo}` | 无需改前端 |
| 保存会员功能入口配置 | `POST /api/admin-config/crm/p1/items` | `POST /api/admin-config/crm/entries/items` | 无需改前端 |
| 删除会员功能入口配置 | `DELETE /api/admin-config/crm/p1/items/{itemNo}` | `DELETE /api/admin-config/crm/entries/items/{itemNo}` | 无需改前端 |

## 请求、响应和权限

- 请求 DTO 不变：保存接口仍使用 `CrmEntryConfigItemUpsertRequest`。
- 响应结构不变：读取和保存接口仍返回 `CrmEntryConfigItemView`，删除接口返回 `ApiResponse.ok(null)`。
- 业务逻辑不变：兼容路径与真实路径共用 `CrmConfigController` 方法和 `CrmConfigService` 调用。
- 权限不变：`/api/admin-config/crm/p1/items/**` 在权限校验前映射为 `/api/admin-config/crm/entries/items/**`，复用 `API_ADMIN_CRM_ENTRY_ITEM_READ`、`API_ADMIN_CRM_ENTRY_ITEM_WRITE`、`API_ADMIN_CRM_ENTRY_ITEM_DELETE`。
- 管理端鉴权口径不变：管理后台写接口仍要求控制台 `Authorization: Bearer <accessToken>`；`GET /active` 和详情读取保持与 entries 路径一致的内部读取放行规则。

## 验证

- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 相关单测通过：`~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -Dtest=AdminConsolePermissionServiceTest,AdminConsoleSecurityPropertiesTest test`
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，提交 `9568edc`，模块 `admin-config,bff`。该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- UAT 兼容路径验证：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/crm/p1/items/active` 返回 `200 OK`，当前返回 5 条启用服务入口，traceId=`ceb57369598140fcbe8c481fb83f52b8`。
