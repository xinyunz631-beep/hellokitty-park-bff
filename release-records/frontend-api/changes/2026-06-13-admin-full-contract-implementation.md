# hkp-admin 全量接口缺口补齐

## 影响端

- 后端管理平台
- hkp-admin

## 变更类型

- 新增接口
- 路径兼容
- 字段契约补齐
- 无前端 mock 兜底验收

## 涉及接口

- `POST /api/admin-config/mall/products/{id}/publish-check`
- `GET /api/admin-config/mall/categories/tree`
- `GET /api/admin-config/mall/delivery/options`
- `GET /api/admin-config/mall/rule-conflicts`
- `GET /api/admin-config/ticket/verifications`
- `POST /api/admin-config/ticket/verifications/manual`
- `GET /api/content/{resourceType}`
- `POST /api/content/{resourceType}`
- `PUT /api/content/{resourceType}/{id}`
- `PATCH /api/content/{resourceType}/{id}/status`
- `GET /api/domains/summary`
- `GET /api/domains/publish-statuses`
- `GET /api/dashboard/overview`
- `GET /api/modules/{moduleKey}/records`
- `POST /api/modules/{moduleKey}/records`
- `GET /api/system/configs`
- `POST /api/system/configs`
- `PUT /api/system/configs/{id}`

## 前端影响

- hkp-admin `feature/admin-business-platform` 最新远端同步后仍为 `391d296`。
- 最新 `src/services/*.ts` 全量接口重新比对：前端唯一接口 217 个，后端唯一接口 385 个，缺口 0。
- 商城发布检查、分类树、配送选项、规则冲突不再 404。
- 票务核销流水和后台人工核销不再 404；人工核销会扣减票码剩余次数、更新状态并写入 `verify` 操作流水。
- `/api/system/configs` 兼容旧路径，复用 `/api/admin-config/system/configs` 真实系统配置仓库。
- `/api/content/**`、`/api/modules/**` 兼容路径复用系统配置 JSONB 快照持久化，不在前端造本地 mock。
- `/api/domains/**`、`/api/dashboard/overview` 返回后端统一结构，前端无需本地 mock。

## 后端行为

- Mall 发布检查按商品基础信息、分类、图片、SKU、库存、配送和票务关联生成检查项。
- Mall 规则冲突按已保存推荐位和赠品规则做时间及范围碰撞识别。
- Ticket 人工核销仅允许 `unused/partiallyUsed` 且剩余次数大于 0 的票码，过期、作废、退款等状态返回稳定业务错误。
- 兼容内容和模块记录通过 `AdminSystemConfigRepository` 持久化，刷新后可继续读取。

## 验证

- `git pull --ff-only` 走 SSH 失败，改用 HTTPS fetch 同步前端远端分支；本地分支已是最新。
- 全量接口比对结果：`FRONTEND_UNIQUE=217`、`BACKEND_UNIQUE=385`、`MISSING_TOTAL=0`。
- `mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- UAT `/api/admin-config/status` 返回 200，`hellokitty-park-admin-config-service` 为 `UP`。
- UAT OpenAPI 精确校验本次 18 个新增/兼容路径全部存在，`MISSING_TOTAL=0`。

## 发布

- 已提交 `5dc8430 feat(admin-config): 补齐前端全量接口` 并推送 `uat`。
- 标准 Jenkins API 缺本机凭据，按项目既有 fallback 执行服务器侧 `hellokitty-park-deploy` job shell；分支 `uat`，模块 `admin-config`。
- fallback 不创建 Jenkins Web 队列/build 记录；运行时已完成 stop/start，`hellokitty-admin-config` 进程 `RUNNING`。
