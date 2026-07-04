# 管理端会员详情 SQL 兼容与成长值方案展示修复

## 背景

生产会员详情 `GET /api/admin-config/members/profiles/MBRYA5XT3NEGJZ2PTRHY` 报错排查时确认，上一轮会员详情交易记录 SQL 使用了生产 `park_order` 不存在的 `total_amount_cent` 字段。

同时会员体系的成长值方案列表存在两类展示/数据问题：

- `growth_default_trade` 的交易类型、计算口径、渠道等字段容易展示 raw 枚举。
- `growth_default_trade` 已启用积分联动，但 `pointsMultiplier` 为空，页面显示不明确；业务口径应默认 `1x 积分`。
- 生产仍残留 `growth_ticket_paid_mock/growth_fastpass_mock/growth_mall_mock` 三条 UAT mock 成长值方案。

## 变更

- `GET /api/admin-config/members/profiles/{memberNo}`：
  - 交易记录优惠金额兜底改用生产真实字段 `original_amount_cent - payable_amount_cent`，不再引用不存在的 `total_amount_cent`。
- `GET /api/admin-config/members/growth-schemes` 和 `GET /api/admin-config/members/growth-schemes/{id}`：
  - 响应补充 `transactionTypeDisplays`、`settlementBaseDisplay`、`pointsMultiplierDisplay`、`expireModeDisplay`、`downgradePolicyDisplay`、`channelDisplays`。
  - `rules[]` 补充 `sourceTypeDisplay`、`transactionTypeDisplay`、`settlementBaseDisplay`、`effectiveAfterDisplay`。
  - `pointsLinked=true` 但 `pointsMultiplier` 为空时，后端兜底为 `1`，展示为 `1x 积分`。
- 生产数据：
  - `growth_default_trade.points_multiplier` 已补为 `1`。
  - `growth_ticket_paid_mock/growth_fastpass_mock/growth_mall_mock` 已软删并下线。

## 前端影响

- 成长值方案列表/详情可直接展示中文交易类型、计算口径、生效渠道和积分联动倍率。
- `growth_default_trade` 的 `ticketOrder/mallOrder/hotelOrder` 不再因为只有一条 `rules[]` 而出现空标签。
- 快速通成长值不再依赖 mock 方案；快速通订单在成长值服务中仍按 `TICKET -> ticketOrder` 归入默认交易成长值方案，成长值和普通票务一致。

## 验证

- 生产 PostgreSQL 只读确认 `park_order` 存在 `original_amount_cent/discount_amount_cent/payable_amount_cent`，不存在 `total_amount_cent`。
- 生产等价 SQL 探针执行通过，不再引用不存在字段。
- 生产确认 active mock 成长值方案数为 `0`。
- 生产确认 `growth_default_trade.points_multiplier=1`、`growth_value=1`。
- 本地 `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
- 本地 hkp-admin `corepack yarn --ignore-engines typecheck` 通过。
