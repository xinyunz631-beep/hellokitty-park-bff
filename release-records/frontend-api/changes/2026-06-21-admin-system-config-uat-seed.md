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

## UAT 验证

- `GET /api/admin-config/auth/captcha` 返回 `200 OK`
- `POST /api/admin-config/auth/login` 使用 `admin` 登录返回 `200 OK`
- 登录态 `POST /api/admin-config/system/configs` 批量写入 11 条样例均返回 `200 OK`
- 登录态回查：
  - `notifications=1` -> `NOTICE-REFUND-RESULT`
  - `dictionaries=1` -> `DICT-ORDER-STATUS`
  - `messageTemplates=1` -> `MSG-TPL-COUPON-EXPIRE`
  - `messageChannels=1` -> `MSG-CHANNEL-WXA-HKITTY`
  - `messageRecords=1` -> `MSG-RECORD-SUB-COUPON-EXPIRE`
  - `eventTopics=1` -> `EVENT-TOPIC-MEMBER`
  - `eventScenes=1` -> `EVENT-SCENE-COUPON`
  - `events=1` -> `EVENT-META-COUPON-WILL-EXPIRE`
  - `tasks=1` -> `TASK-COUPON-EXPIRE-NOTICE`
  - `integrations=1` -> `INT-WECHAT-MINI`
  - `exports=1` -> `EXPORT-MEMBER-COUPON-0604`
