# 2026-05-30 订单下单链路发布记录

## 1. 本次目标

补齐 `order-service` 下单链路，避免小程序只能查购票/CRM 配置但无法真正提交订单。

## 2. 本次交付

| 类型 | 内容 |
| --- | --- |
| BFF 接口 | `POST /api/bff/orders/submit`、`GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders` |
| order-service 接口 | `POST /api/order/orders`、`GET /api/order/orders/{orderNo}`、`GET /api/order/orders` |
| 下单编排 | BFF 促销试算 -> 促销锁定 -> 订单落库 -> 预支付 |
| SQL | 新增 `park_order`、`park_order_item` |
| 缓存 | 订单详情和列表查询走 Redis -> PostgreSQL -> 回填 Redis |

## 3. 文件清单

| 文件 | 说明 |
| --- | --- |
| `release-records/uploads/2026-05-30-order-checkout/order-checkout-api.md` | 订单下单链路接口文档 |
| `release-records/uploads/2026-05-30-order-checkout/order-checkout.sql` | 测试环境手工 SQL |
| `hellokitty-park-order-service/src/main/resources/db/migration/V1__create_order_tables.sql` | Flyway 迁移 |

## 4. 测试环境 SQL

已执行：

```bash
release-records/uploads/2026-05-30-order-checkout/order-checkout.sql
```

执行后验证：

```sql
SELECT COUNT(*)
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name IN ('park_order', 'park_order_item');
-- 2
```

当前测试库已验证存在：

```text
park_order
park_order_item
```

## 5. 需要部署模块

| 模块 | 原因 |
| --- | --- |
| `order` | 新增订单表、订单落库、订单列表/详情 |
| `bff` | 新增小程序下单编排接口 |

如果 Jenkins 任务未包含 `order` 勾选项，需要先补 Jenkins job 参数和部署脚本，再发布。
