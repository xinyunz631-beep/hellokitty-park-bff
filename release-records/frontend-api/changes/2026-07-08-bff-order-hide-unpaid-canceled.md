# 小程序订单中心隐藏未支付取消单

## 背景

小程序订单中心请求 `GET /api/bff/orders/page?sceneType=ALL&status=pendingPay` 时，业务期望未支付且已取消/已关闭的订单不再出现在订单列表中。

生产只读核对发现，相关订单主状态已经是 `CANCELED`，`paid_at` 为空，且 `canceled_at` 有值。此类订单属于未支付取消单，不应继续出现在小程序订单中心列表和角标计数里。

同时，APPID 切换后，同一会员历史订单可能保留旧 openId。订单中心会员范围查询必须继续按当前会员号/手机号合并查询历史会员订单，不能只依赖当前正式 APPID openId。

## 变更

- order-service 订单中心会员范围查询调整：
  - 非会员订单仍按当前登录 `userId/openId` 隔离。
  - 会员订单按 `memberNo/memberPhone/contactPhone` 合并查询，兼容旧 APPID openId 的历史会员订单。
- order-service 订单中心待支付判断调整：
  - 隐藏超 30 分钟仍停留在 `PENDING_PAYMENT/PAYING` 的待支付订单。
  - 订单中心基础列表隐藏 `CANCELED/CANCELLED/CLOSED` 且 `paid_at IS NULL` 的未支付取消/关闭订单。
  - `pendingPay` 仅统计/展示 `PENDING_PAYMENT/PAYING`、`paid_at IS NULL`、`canceled_at IS NULL` 且履约未取消的订单。
- 过滤范围覆盖：
  - 全部列表和分页总数中的未支付取消/关闭订单。
  - `status=pendingPay` 分页列表和分页总数。
  - 订单中心 `tabCounts/statusCounts/sceneCounts/tabs` 的待支付数字。
  - 旧版状态角标查询的待支付数字。

## 前端影响

- 路径、入参、响应字段不变。
- 前端不需要新增参数或改字段消费逻辑。
- 小程序 `status=pendingPay` 不再展示“已取消 + 未支付”的订单。
- 小程序 `sceneType=ALL` 不再展示“已取消 + 未支付”的订单。
- 小程序 `sceneType=ALL` 或售后/退款相关列表继续展示已支付后的已退款、退款中、售后订单。
- 同手机号/会员号下旧 APPID openId 产生的会员订单会继续合并到当前会员订单中心。
- 已支付后关闭或进入退款售后的订单不受影响，仍按现有售后/订单状态展示。

## 发布验证

- 待发布模块：`hellokitty-park-order-service`。
- 发布后用小程序订单中心复验：
  - `GET /api/bff/orders/page?sceneType=ALL&status=pendingPay&page=1&pageSize=10`
  - 返回列表不包含已取消且未支付的订单。
  - `GET /api/bff/orders/page?sceneType=ALL&page=1&pageSize=10`
  - 不包含已取消且未支付的订单。
  - 仍可看到同手机号/会员号下的已退款、退款中订单。
- 本地验证：
  - `OrderLifecycleMapperXmlTest` 覆盖 mapper 会员范围查询和待支付过滤片段。
