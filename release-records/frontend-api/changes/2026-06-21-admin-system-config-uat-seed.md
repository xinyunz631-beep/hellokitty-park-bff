# 管理后台系统配置 UAT 首批样例数据补齐

日期：2026-06-21

## 影响范围

- 管理端系统设置列表：
  - `GET /api/admin-config/system/configs?kind=notifications`
  - `GET /api/admin-config/system/configs?kind=dictionaries`
  - `GET /api/admin-config/system/configs?kind=messageTemplates`
  - `GET /api/admin-config/system/configs?kind=messageChannels`
  - `GET /api/admin-config/system/configs?kind=messageRecords`
  - `GET /api/admin-config/system/configs?kind=eventTopics`
  - `GET /api/admin-config/system/configs?kind=eventScenes`
  - `GET /api/admin-config/system/configs?kind=events`
  - `GET /api/admin-config/system/configs?kind=tasks`
  - `GET /api/admin-config/system/configs?kind=integrations`
  - `GET /api/admin-config/system/configs?kind=exports`

## 变更内容

- 补充首批 11 类系统设置样例数据，每类 1 条，字段形状与 `hkp-admin` 当前 `SystemConfigRecord` 预期一致。
- 新增 Flyway 迁移 `V50__seed_admin_system_config_mock_records.sql`，后续环境重建时可自动补齐同批样例。
- 本次不改接口契约、不改前端代码，只补 UAT 后端数据层和仓库种子记录。

## 前端影响

- 系统设置相关页面不再全部空表。
- 这批页面继续走现有 `Authorization: Bearer <accessToken>` 管理端登录态，不新增请求参数。
- 由于样例直接复用前端 mock 字段形状，列表列和详情抽屉不需要做额外兼容。

## 鉴权

- `/api/admin-config/system/configs`
  - 管理端控制台登录态
  - 匿名访问仍返回 `401 ADMIN_AUTH_TOKEN_MISSING`

## UAT 发布结果

- 2026-06-22 已通过服务器侧 Jenkins job shell fallback 以 `BUILD_NUMBER=codex-uat-20260622-1b48fb5-cb62172-838c141` 发布 `admin-config,bff,order,member`。
- 外部 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`X-Trace-Id=e38439a4994a4f10a1afd36fd4597c64`。
- 外部匿名 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/system/configs?kind=notifications&page=1&size=5` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`X-Trace-Id=7eb37963bb7a4a8d8b1a506c91621df8`，说明系统配置列表路由和管理端鉴权仍正常。
- 本发布窗口未持有后台登录态，11 类样例值的登录态回读没有在此窗口执行；如需逐项确认 `NOTICE-REFUND-RESULT`、`DICT-ORDER-STATUS` 等样例键值，需用控制台 token 补查。
