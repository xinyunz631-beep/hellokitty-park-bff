# 小程序订单评价草稿返回已提交详情

## 基本信息

- 日期：2026-07-03
- 分支：`uat`
- 发布环境：待发布
- 影响端：小程序 / hkp-mp
- 变更类型：响应字段补齐 / 评价详情入口修复 / 无新增路径

## 变更摘要

小程序商城订单已提交评价后，订单列表和订单详情需要进入该订单商品的评价详情，而不是跳到商品评价列表或显示“已提交不可评价”空态。本轮保持原有草稿接口路径不变，在已提交评价场景扩展返回评价详情字段。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/orders/reviews/draft` | 已提交评价时只返回 `alreadySubmitted=true` 和提示文案 | 已提交评价时追加 `reviewId/reviewStatus/rating/tags/content/imageUrls/anonymous/createdAt` | `hkp-mp` 评价页按 `alreadySubmitted=true` 渲染只读详情 |
| GET | `/api/bff/mall/reviews/mine` | 仅用于订单待评价分流 | 保持不变 | 订单列表继续用它判断按钮文案，`查看评价` 改跳订单评价详情页 |

## 响应字段变化

`GET /api/bff/orders/reviews/draft` 在 `alreadySubmitted=true` 时新增：

```json
{
  "reviewId": "RV-HKP-202607030001",
  "reviewStatus": "pendingReview",
  "rating": 5,
  "tags": ["好评"],
  "content": "111",
  "imageUrls": ["https://hellokitty-uat.yoursite.xin/review/1.jpg"],
  "anonymous": false,
  "createdAt": "2026-07-03 21:37"
}
```

## 前端影响

- `hkp-mp` 订单列表中 `查看评价` 跳转到 `/pkg-order/pages/review-create/index?orderId=...&itemId=...`。
- 评价页读取 `alreadySubmitted=true` 后展示只读评价详情，保留商品、评分、标签、内容、图片和匿名状态，不显示提交按钮。
- 订单详情页已评价商城订单也展示 `查看评价` 入口。

## 验证记录

- 本地先新增失败用例 `BffOrderReviewServiceTest#draftShouldReturnSubmittedReviewDetailForCurrentMember`，确认旧响应缺少详情字段。
- 本地 BFF 单测已通过：
  - `~/.local/bin/mvn -q -pl hellokitty-park-bff-service -am -Dtest=BffOrderReviewServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 小程序验证已通过：
  - `npm run typecheck`
  - `npm run build:weapp:local`

## 发布提示

- 需要发布后端模块：`hellokitty-park-bff-service`
- 需要上传小程序：`hkp-mp`
