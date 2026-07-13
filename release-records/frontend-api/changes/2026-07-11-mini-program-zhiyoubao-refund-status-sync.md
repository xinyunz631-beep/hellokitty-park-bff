# 小程序智游宝退款校验与核销状态主动同步

- 日期：2026-07-11
- 影响端：小程序、hkp-mp
- 变更类型：退款规则收紧、订单状态主动同步、错误码新增
- 接口：
  - `POST /api/bff/orders/{orderNo}/refunds`
  - `GET /api/bff/orders/{orderNo}`
  - `GET /api/bff/orders/{orderNo}/detail`
  - `GET /api/bff/orders/{orderNo}/status-snapshot`

## 行为变化

- 小程序发起智游宝票务退款前，订单服务必须先查询智游宝订单详情。
- 智游宝 `alreadyCheckNum/usedNum` 大于 `0` 时，小程序退款返回 `ORDER_ZHIYOUBAO_ALREADY_VERIFIED`，文案为“智游宝门票已核销，不允许退款”，不会调用支付退款。
- 智游宝状态查询失败时，小程序退款返回 `ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED`，避免无法确认核销状态时误退款。
- 管理后台审核退款继续使用 `operatorType=ADMIN`：智游宝已核销、拒绝退票或查询异常均写待补偿记录和警告，但不阻断支付退款。
- 小程序读取票务订单详情或轻量状态快照时，若订单仍为待使用/部分核销，会先主动查询智游宝详情；发现已核销后更新本地订单、履约和票实例，再返回最新 `USED/FULFILLED` 状态。
- 状态主动同步失败时保留原有本地查询结果，不让订单详情页因智游宝临时不可用而整体失败。

## 兼容性

- 接口路径、请求字段和响应结构不变。
- 前端需要按新增业务错误码展示后端文案，不要继续提示可退款。
- 非智游宝票务、商城、酒店订单不触发本次主动同步。

## 发布

- 后端模块：`hellokitty-park-order-service`、`hellokitty-park-bff-service`
- 不需要数据库迁移。

## 验证

- `UnifiedOrderServiceTest` 全类 52 个用例通过。
- BFF 新增的订单详情、状态快照主动同步定向用例通过。
- `BffOrderControllerTest` 全类仍有一个基线已存在的“待评价计数”断言失败；在未修改的 `origin/uat` 上单独复跑同样失败，与本次智游宝改动无关。
- `order,bff -am -DskipTests compile` 通过。
