# 管理端订单工作台状态显示名补齐

日期：2026-07-01

影响端：后端管理平台、hkp-admin

## 背景

订单工作台 `GET /api/admin-config/orders/workbench` 的待办列表中，`status` 是给前端筛选和跳转用的原始枚举。页面“业务信息”列如果直接展示 `status`，会出现 `cancelled`、`pendingPayment` 等英文枚举。

## 后端变更

- 工作台 `todoItems[]` 保留原始字段：
  - `status`
  - `statusCode`
- 工作台 `todoItems[]` 继续返回并补准显示字段：
  - `statusDisplay`
- `statusDisplay` 按 `todoType` 使用对应状态字典：
  - `payment/order/risk`：订单状态字典
  - `aftersale`：售后状态字典
  - `fulfillment`：物流履约状态字典
  - `review`：评价状态字典
- 订单状态显示名区分：
  - `cancelled` -> `已取消`
  - `closed` -> `已关闭`

## 前端影响

- 前端无需改请求路径和参数。
- hkp-admin 订单工作台“业务信息”状态标签应优先展示 `statusDisplay`；不要直接展示 `status`。
- 兼容策略：若旧后端暂未返回 `statusDisplay`，前端可临时使用本地枚举映射兜底。

## 验证

- 新增 `OrderAdminRepositoryTest#workbenchMapsTodoStatusDisplayByTodoType` 覆盖售后、履约、评价 todo 状态显示名。
- 补充 `cancelled/closed` 工作台状态断言。

## 待发布

- 需要发布 `admin-config`。
