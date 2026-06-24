# 管理后台营销中心原生接口

## 变更摘要

- 新增管理后台营销中心接口：`/api/admin-config/marketing/**`。
- 覆盖前端 P0 需要的 10 组能力：活动、优惠券模板、券包、券批次、券码、领券活动、发券任务、人群分组、预算与核销、互斥规则。
- 新增后台权限资源：`MARKETING_*` 页面/按钮权限和 `API_ADMIN_MARKETING_*` API 权限，`SUPER_ADMIN` 默认授权。
- 后端使用独立营销配置表保存完整前端配置快照，并抽取业务主键、标题、发布状态、运行状态用于分页筛选。

## 涉及接口

| 领域 | 接口 |
| --- | --- |
| 活动 | `GET/POST /api/admin-config/marketing/campaigns`、`GET/PUT /api/admin-config/marketing/campaigns/{id}` |
| 优惠券模板 | `GET/POST /api/admin-config/marketing/coupons`、`GET/PUT /api/admin-config/marketing/coupons/{id}` |
| 券包 | `GET/POST /api/admin-config/marketing/coupon-packages`、`PUT /api/admin-config/marketing/coupon-packages/{id}`、`POST /api/admin-config/marketing/coupon-packages/{id}/grant` |
| 券批次 | `GET/POST /api/admin-config/marketing/coupon-batches`、`PATCH /api/admin-config/marketing/coupon-batches/{id}/status`、`PATCH /api/admin-config/marketing/coupon-batches/{id}/stock` |
| 券码 | `GET /api/admin-config/marketing/coupon-codes`、`POST /api/admin-config/marketing/coupon-codes/generate`、`POST /api/admin-config/marketing/coupon-codes/import`、`PATCH /api/admin-config/marketing/coupon-codes/{id}/status` |
| 领券活动 | `GET/POST /api/admin-config/marketing/claim-activities`、`PATCH /api/admin-config/marketing/claim-activities/{id}/operation` |
| 发券任务 | `GET/POST /api/admin-config/marketing/issue-tasks`、`PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` |
| 人群分组 | `GET/POST /api/admin-config/marketing/segments` |
| 预算与核销 | `GET /api/admin-config/marketing/budgets` |
| 互斥规则 | `GET/POST /api/admin-config/marketing/mutex-schemes`、`GET/PUT /api/admin-config/marketing/mutex-schemes/{id}` |

## 前端影响

- hkp-admin 的 `src/services/marketing.ts` 应从裸 `/marketing/**` 切换为 `/admin-config/marketing/**`。
- 本地 mock 可继续通过 `/admin-config/marketing/**` 归一化到已有 `/marketing/**` mock 处理器。
- 响应结构仍按前端 `Marketing*` 类型字段展开，不新增 `payload` 包裹层。
- 券包赠送只使用手机号和发放参数，不要求前端提交或读取 `memberId/openId/externalUserId`。

## 鉴权规则

- 管理端必须携带后台控制台 `Authorization: Bearer <accessToken>`。
- API 权限由 `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_UPDATE`、`API_ADMIN_MARKETING_OPERATION` 控制。
- 不使用小程序 BFF token，不要求小程序签名。

## 验证

- 本地验证：admin-config 编译和测试通过；营销 Java 代码 SQL leak scan 无业务 SQL；hkp-admin typecheck 通过。
- UAT 发布：已通过服务器侧 Jenkins job shell fallback 发布 admin-config、order、thirdparty，分支 `uat`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`；此前已通过 hkp-admin Jenkins job shell 发布前端。
- UAT SQL：已用已部署 admin-config jar 内的 `V19__create_admin_marketing_management.sql` 补执行；数据库确认 `admin_marketing_*` 表共 10 张，营销权限已写入 `SUPER_ADMIN`。
- UAT 验证：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/admin-config/marketing/campaigns` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`；`admin-config`、`order`、`thirdparty` 内网 health 均为 `UP`。
