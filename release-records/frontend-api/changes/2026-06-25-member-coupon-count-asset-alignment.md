# 会员券资产默认口径与后台券数对齐

日期：2026-06-25

## 背景

生产数据核对发现，手机号 `13451896732` 在后台会员池显示 `7 张券`，但小程序 `GET /api/bff/member/coupons?page=1&size=100` 返回全状态券资产，包含 `AVAILABLE/LOCKED/USED/EXPIRED` 等状态，导致前后端看到的券数口径不一致。

## 变更

- 小程序 `GET /api/bff/member/coupons` 不传 `status` 时，BFF 默认转发 `status=AVAILABLE`，默认列表只返回可用券。
- 若前端显式传 `status=LOCKED/USED/EXPIRED/VOIDED/RETURNED/FROZEN/DISABLED`，仍按传入状态查询。
- 响应里的 `statusCounts` 仍按当前用户全量券资产统计，供前端状态 Tab 展示。
- 后台 `GET /api/admin-config/members/profiles` 返回的 `ProfileView.couponCount` 改为按会员 `externalUserId` 在 `promotion_member_coupon` 中的 `AVAILABLE` 且未过期券数统计，和小程序默认券资产列表使用同一事实表。

## 前端影响

- 小程序不需要改请求参数；未传 `status` 的默认券列表会从“全状态”收敛为“可用券”。
- 后台会员池“积分与券”列的券数会和小程序默认我的券列表对齐。
- 如果页面需要展示已锁定、已使用、已过期券，需要显式带 `status` 查询。

## 验证

- 已核对生产数据：会员 `MBR_A1330DA3B4AD4BF5` 的 CRM 主券表可用券为 `7`；小程序实际读取的 `promotion_member_coupon` 以 openId 为 `user_id`，全量为 `18`，其中 `AVAILABLE=12`、`LOCKED=2`、`USED=2`、`EXPIRED=2`。
- 本地 `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile` 通过。
- 按新后台列表统计 SQL 回放，`13451896732` 的当前小程序会员 `MBR_A1330DA3B4AD4BF5` 可用未过期券数为 `12`。
