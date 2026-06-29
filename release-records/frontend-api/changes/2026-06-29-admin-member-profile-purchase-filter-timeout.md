# 管理端会员档案购买行为筛选超时修复

日期：2026-06-29

影响端：后端管理平台、hkp-admin

## 背景

会员档案列表 `GET /api/admin-config/members/profiles` 使用 `hasPurchasedAnnualCard=true` 并传入购买统计窗口时，列表查询会超时。典型请求：

```text
GET /api/admin-config/members/profiles?current=1&pageSize=8&hasPurchasedAnnualCard=true&purchaseStartAt=2026-06-01+00:00:00&purchaseEndAt=2026-06-29+00:00:00
```

## 后端变更

- 购买行为筛选 `hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard` 改为 `EXISTS/NOT EXISTS` 过滤。
- `countProfiles` 和分页 ID 查询阶段不再因为购买行为筛选提前加载会员购买统计 LATERAL。
- 生产复查后，`hasPurchasedAnnualCard=true` 进一步改为从订单年卡买家集合反查会员 id，避免 49 万会员外层顺序扫描。
- 购买统计详情仍在分页后的少量会员行上计算，响应字段不变。
- 新增订单查询索引，覆盖会员档案购买筛选所需的 `user_id/external_user_id + paid_at` 查询形态。
- 新增会员 `external_user_id` 反查索引，覆盖订单买家 key 到会员档案的匹配。

## 前端影响

- 前端不用改接口路径、请求参数或响应字段。
- 发布 `admin-config` 并执行迁移后，会员档案中“买过年卡 + 购买统计窗口”筛选应不再超时。

## 鉴权

- 仍走管理端控制台登录态：`Authorization: Bearer <accessToken>`。

## 错误码

- 不新增业务错误码。

## 验证

- 结构测试覆盖：购买行为筛选不会在 count 和分页 ID 阶段加载购买统计 LATERAL。
- 生产只读 `EXPLAIN ANALYZE` 验证：
  - 旧 `EXISTS` 年卡 count 仍会顺序扫描约 49 万会员，单次 DB 执行约 700ms。
  - 新 `annual_purchase_user` 订单侧驱动 SQL 在同一生产窗口下约 0.5ms。
- 本轮新增 Flyway：
  - `V69__optimize_member_profile_purchase_filters.sql`
  - `V70__optimize_member_profile_external_user_lookup.sql`

## 待发布

- 需要发布 `admin-config`。
