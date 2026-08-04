# 财务对账列表查询性能优化

## 变更
- 对账 SQL 按支付时间 / 未支付创建时间 / 退款时间拆成 UNION 候选集，避免 OR 条件导致 `park_order` 全表扫描
- 列表一次查询带回 `total_count`（窗口计数），减少 count + list 双次扫描
- 新增索引：`idx_park_order_recon_paid_at`、`idx_park_order_refund_effective_at`

## 前端适配
- 无接口字段变更；`GET /api/admin-config/orders/reconciliation` 响应结构不变

## 发布模块
- `admin-config`
