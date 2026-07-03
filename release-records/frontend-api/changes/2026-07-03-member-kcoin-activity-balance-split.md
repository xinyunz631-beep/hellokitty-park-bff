# 会员 K 币与活动币余额拆分

## 背景

生产会员资产里历史账户余额被合并写入 `card_balance_cent/principal_balance_cent`，小程序 K 币接口和 POS 兼容接口又读取了 `points_balance`，实际把成长值/积分当成了 K 币余额。

本次按老系统账户余额重新拆分会员资产：卡币账户作为 K 币，活动币账户作为活动币，冻结活动币进入冻结余额。成长值/积分仍保留在成长值字段，不再参与 K 币余额展示和扣减。

## 本次修正

| 模块 | 变更 |
| --- | --- |
| member-service | `/api/bff/member/kcoin/balance` 上游改读 `card_coin_balance_cent/activity_balance_cent/frozen_balance_cent` |
| member-service | K 币兑换扣减改扣 `card_coin_balance_cent`，不再扣 `points_balance` |
| member-service | 响应补充 `cardCoinBalanceCent/availableCardCoinCent/activityCoinBalanceCent/availableActivityCoinCent/frozenActivityCoinCent/totalCoinBalanceCent` |
| thirdparty-service | POS `tryCalcOrder` 的 `availCardCoin/availActCoin/cardCoin/actCoin` 分别使用卡币和活动币余额 |
| admin-config Flyway | 新增会员资产拆分列 `card_coin_balance_cent/activity_balance_cent` |

## 影响接口

- `GET /api/bff/member/kcoin/balance`
- `POST /api/bff/member/kcoin/exchanges`
- `POST /mobileapi/control/tryCalcOrder`

## 前端/POS 影响

- 小程序 K 币余额应优先使用 `availableCardCoinCent/cardCoinBalanceCent`，旧 `availablePoints/pointsBalance` 仅作兼容展示，单位仍为元。
- 活动币余额使用 `availableActivityCoinCent/activityCoinBalanceCent`，单位为分；POS 兼容响应的 `availActCoin` 会返回对应元金额。
- 成长值/积分不再等同 K 币，退款和支付产生的成长值流水不再描述为 K 币入账。

## 数据清洗

- 清洗脚本按老系统账户汇总生成拆分口径，并只更新能通过老会员卡号命中的生产会员档案。
- 命中会员重新写入：K 币/卡币、活动币、冻结活动币；原合并余额保留为总额展示，不再作为 K 币单项读取。
- 清洗 SQL 含源数据总额、生产匹配总额和更新后总额断言，断言失败会回滚。
- 2026-07-03 已完成生产清洗：命中 114,666 个会员；K 币/卡币 90,603 分，活动币 456,120,005 分，冻结活动币 60,730 分；提交后逐行复核不一致数为 0。

## 发布验证

- 发布 `admin-config` 执行迁移后，确认 `crm_member_profile` 存在 `card_coin_balance_cent/activity_balance_cent`。
- 发布 `member-service` 后，调用小程序会员 K 币余额接口，确认 K 币读取卡币账户余额，不再等于成长值/积分。
- 发布 `thirdparty-service` 后，用 POS 试算确认 `availCardCoin` 和 `availActCoin` 分别展示卡币和活动币。
