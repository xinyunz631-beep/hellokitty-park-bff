# 管理端会员兑换券入口过滤

## 背景

- 管理端“会员中心资产”页面实际用于维护会员兑换券，但 `/api/admin-config/members/entries` 默认返回商城、领券、兑换、酒店和服务入口，页面文案和数据域不清晰。
- 会员兑换券页面只应展示 `EXCHANGE` 域数据，历史无效兑换入口由 `V89__trim_member_center_exchange_assets.sql` 收敛为 6 条保留记录。

## 变更

- `GET /api/admin-config/members/entries` 新增可选查询参数 `itemType`，支持按 `MALL/COUPON/EXCHANGE/HOTEL/SERVICE` 过滤。
- hkp-admin 会员兑换券页固定传 `itemType=EXCHANGE`，页面文案从“会员中心资产”调整为“会员兑换券”。
- 修复会员档案、会员兑换券列表横向滚动时固定列和长标题内容重叠。

## 影响

- 既有不传 `itemType` 的调用保持原查询口径。
- 会员兑换券页发布后只读取兑换域配置，配合 `V89` 数据迁移保留 6 条有效兑换券。

## 验证

- 待发布 `admin-config,hkp-admin` 后复验 `/api/admin-config/members/entries?itemType=EXCHANGE` 只返回 6 条兑换券。
