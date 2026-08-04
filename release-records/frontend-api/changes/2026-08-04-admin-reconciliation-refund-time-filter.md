# 财务对账增加退款时间筛选

## 变更

- `GET /orders/reconciliation` 新增可选参数 `refundStartAt` / `refundEndAt`。
- 与支付时间 `startAt` / `endAt` 同时传入时，按 **OR** 命中：支付时间落在区间，或存在退款时间落在区间。
- 仅传退款时间时，只按退款时间过滤。
- 导出任务 `filters` 同样支持 `refundStartAt` / `refundEndAt`。

## 前端

- 财务对账搜索区在「支付时间」旁增加「退款时间」筛选（可清空）。

## 发布模块

- `admin-config`
- 管理端前端 `hkp-admin`
