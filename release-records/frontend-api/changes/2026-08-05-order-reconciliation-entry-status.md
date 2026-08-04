# 财务对账分录状态按收款/退款行区分

## 变更
- 收款行：`paymentStatus=paid`（未支付仍为 unpaid），避免支付状态再显示「退款成功」
- 收款行：`refundStatus` 仍跟订单实际退款结果（如 `succeeded` → 退款成功），不再写死 `none`
- 退款行：保留 `paymentStatus=refunded/refunding` 与实际 `refundStatus`
- 筛选「支付状态=退款成功」时只命中退款分录，不再误命中收款行

## 前端适配
- 无字段变更；刷新对账列表即可

## 发布模块
- `admin-config`
