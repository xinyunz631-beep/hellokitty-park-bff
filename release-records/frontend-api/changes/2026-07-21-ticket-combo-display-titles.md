# 套餐订单详情按成人/儿童拆条展示

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp
- 变更类型：响应展示拆分 / 无新增路径
- 关联：`2026-07-21-ticket-combo-hide-qr-all.md`

## 变更摘要

套餐订单详情 `items[]` 按订单项快照 `packageComposition` 拆成多条展示项，标题追加角色后缀；二维码仍不返回。

示例（`成人×2,儿童×1`，购买 1 份）：

1. `当日暑期家庭票(1日升级2日)-成人`
2. `当日暑期家庭票(1日升级2日)-成人`
3. `当日暑期家庭票(1日升级2日)-儿童`

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}`、`/detail`、订单列表中的票务订单 | `items[]` 对 `productType=combo` 按组成拆条；`ticketVouchers[]` 仍为空 |

## 前端动作

- 继续按 `items[]` 渲染门票信息卡片；套餐会看到多张卡片标题，无需改路径。

## 发布与验证

- 需发布：`order`
- 定向：`detailShouldExpandComboPackageCompositionTitles`
