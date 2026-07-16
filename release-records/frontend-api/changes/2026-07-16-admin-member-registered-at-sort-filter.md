# 管理端会员档案注册时间筛选与列表口径

## 基本信息

- 日期：2026-07-16
- 分支：codex/member-registered-at-20260716
- 提交：pending
- 发布环境：uat / prod
- 影响端：后端管理平台 / hkp-admin
- 变更类型：行为变更 / 字段展示变更

## 变更摘要

会员档案列表默认按注册时间倒序；注册时间筛选对历史 `registered_at` 为空的会员按 `created_at` 生效；列表列与导出统一展示有效注册时间。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/members/profiles` | 默认按 `updatedAt` 倒序；注册时间筛选只比 `registered_at`；列表主列展示更新时间 | 默认按 `COALESCE(registered_at, created_at)` 倒序；筛选同口径；响应 `registeredAt` 对空值回填 `createdAt` | 会员池列表列改为展示 `registeredAt`（注册时间） |
| POST | `/api/admin-config/members/exports`（档案导出） | 导出 `registeredAt` 可能为空 | 导出 `registeredAt` 回填 `createdAt`；行序随列表改为注册时间倒序 | 无需改导出字段名 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无
- 筛选参数仍为 `registeredStartAt` / `registeredEndAt`

## 响应变化

- 新增字段：无
- 删除字段：无
- 数据行为：
  - `registeredAt`：历史空值按 `createdAt` 回填展示/导出
  - 列表默认排序改为注册时间倒序
  - Flyway `V102` 回填库内 `registered_at = created_at`（`registered_at IS NULL`）
  - 小程序新建档写入 `registered_at`

## 前端改造

- 是否需要改造：是
- 改造点：会员池列表「更新时间」列改为「注册时间」，`dataIndex` 使用 `registeredAt`
- 兼容策略：详情抽屉仍可同时展示注册时间与更新时间；筛选字段名不变

## 验证建议

1. 不设筛选打开会员档案：最新注册会员排最前，列显示注册时间
2. 按注册时间范围筛选：有结果，不再因历史 NULL 全空
3. 导出 Excel：注册时间列有分散真实时间
4. 新注册小程序会员：`crm_member_profile.registered_at` 非空
