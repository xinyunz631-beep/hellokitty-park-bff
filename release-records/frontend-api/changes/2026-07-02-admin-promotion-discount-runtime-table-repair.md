# 管理端促销折扣运行表幂等修复

- 日期：2026-07-02
- 影响端：后端管理平台、hkp-admin
- 类型：运行态修复、无新增路径
- 来源契约：`hkp-admin@feature/admin-business-platform:docs/codex/admin-api-requirements/promotion-discount-uat-runtime-gap-2026-07-01.md`

## 背景

前端复验 `GET /api/admin-config/activity-center/promotion-discount-activities` 时，匿名请求已能命中路由并返回 `ADMIN_AUTH_TOKEN_MISSING`，但登录态列表请求仍返回 `500 INTERNAL_ERROR`。同 token 访问免费领券活动接口正常，问题范围收敛在促销折扣新接口运行态。

## 后端修复

- 新增 `V81__ensure_admin_promotion_discount_activity.sql` 幂等迁移。
- 重新确保 `admin_marketing_promotion_discount_activity` 表、必要列、唯一约束、发布状态约束、索引和表注释存在。
- 重新确保促销折扣四类 API 权限和 `SUPER_ADMIN` 授权存在。
- 该迁移用于处理 `V75` 已发布过但运行库表/权限缺失或不完整的场景，避免列表接口因底层表缺失继续 500。

## 前端影响

- 不新增接口，不改请求参数和响应字段。
- hkp-admin 继续调用现有 `/api/admin-config/activity-center/promotion-discount-activities/**`。
- 发布 `admin-config` 并应用迁移后，空列表应返回标准 `PageResult`，不能返回 500。

## 鉴权

- 管理端接口继续由 admin gateway 或 console 权限层鉴权。
- 匿名访问仍应返回 `401 ADMIN_AUTH_TOKEN_MISSING`。

## 验证

- 本轮只提交幂等迁移和 API 记录，未执行本地编译或 UAT 接口验证。
- 发布后建议复验：登录态 `GET /api/admin-config/activity-center/promotion-discount-activities?page=1&size=5` 返回 `200 OK`，空数据时返回 `total=0` 和空列表。
