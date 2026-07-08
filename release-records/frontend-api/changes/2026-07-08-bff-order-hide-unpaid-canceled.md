# 小程序订单中心隐藏未支付取消单

## 背景

小程序订单中心请求 `GET /api/bff/orders/page?sceneType=ALL&status=pendingPay` 时，业务期望未支付且已取消/已关闭的订单不再出现在订单列表中。

生产只读核对发现，相关订单主状态已经是 `CANCELED`，`paid_at` 为空，且 `canceled_at` 有值。此类订单属于未支付取消单，不应继续出现在小程序订单中心列表和角标计数里。

## 变更

- order-service 订单中心列表查询新增公共可见性过滤：
  - 隐藏超 30 分钟仍停留在 `PENDING_PAYMENT/PAYING` 的待支付订单。
  - 隐藏 `CANCELED/CANCELLED/CLOSED` 且 `paid_at IS NULL` 的未支付取消/关闭订单。
- 过滤范围覆盖：
  - 分页列表。
  - 分页总数。
  - 订单中心 `tabCounts/statusCounts/sceneCounts/tabs` 聚合。
  - 旧版状态角标查询。

## 前端影响

- 路径、入参、响应字段不变。
- 前端不需要新增参数或改字段消费逻辑。
- 小程序订单中心不会再展示“已取消 + 未支付”的订单；这类订单也不再计入待支付/售后/全部 tab 数字。
- 已支付后关闭或进入退款售后的订单不受影响，仍按现有售后/订单状态展示。

## 发布验证

- 待发布模块：`hellokitty-park-order-service`。
- 发布后用小程序订单中心复验：
  - `GET /api/bff/orders/page?sceneType=ALL&status=pendingPay&page=1&pageSize=10`
  - 返回列表不包含 `orderStatus=CANCELED/CANCELLED/CLOSED` 且 `paidAt=null` 的订单。
- 本地验证：
  - `OrderLifecycleMapperXmlTest` 覆盖 mapper 可见性过滤片段。
