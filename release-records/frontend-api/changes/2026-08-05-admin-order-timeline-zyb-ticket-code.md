# 订单时间线：状态中文与智游宝核销券码

## 基本信息

- 日期：2026-08-05
- 分支：uat / prod
- 提交：`d924ba67`
- 发布环境：生产待发布
- 影响端：后端管理平台
- 变更类型：字段变更 / 行为变更

## 变更摘要

订单详情时间线中，状态标签改为中文；智游宝核销回调的业务号优先展示单位票/券码，便于多二维码回调区分。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin/orders/{orderNo}/timeline`（以现网订单时间线接口为准） | `eventStatus` 常为 `PART_USED`/`WAIT_USE`/`FULFILLED`；智游宝回调 `bizNo` 多为订单号 | 提供中文 `eventStatusDisplay`；智游宝回调 `bizNo` 优先为 `localTicketCode`/`ticketCode`/`voucherCode` | 继续优先渲染 `eventStatusDisplay`；`bizNo` 按券码展示与复制 |

## 请求变化

- 无

## 响应变化

- `events[].eventStatusDisplay`：订单/履约态中文（如部分核销、待核销、已履约）
- `events[].bizNo`：智游宝核销/忽略回调优先返回单位票码
- 数据行为：多张二维码对应多条回调时，`bizNo` 可区分

## 前端改造

- 是否需要改造：建议小改（复制完整券码）；不改也可消费 `eventStatusDisplay`
- 改造点：时间线 `bizNo` 使用 `copyable={{ text: event.bizNo }}`
- 兼容策略：无 `eventStatusDisplay` 时仍回退 `eventStatus`

## 验证建议

- 打开多票订单详情时间线，确认状态中文、智游宝核销回调展示 `...-1-1` / `...-1-2` 等券码
