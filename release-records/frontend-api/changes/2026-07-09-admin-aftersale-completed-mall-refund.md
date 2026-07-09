# 管理端售后审核允许已完成商城订单退款

## 基本信息

- 日期：2026-07-09
- 分支：uat -> prod
- 提交：随本次后端修复提交
- 发布环境：未发布；生产只读数据已复核
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为修复、无字段变更

## 变更摘要

管理端售后审核通过退款申请时，会同步调用订单服务发起真实退款。生产问题单 `AFTERSALE_20260709183140_0e0f41a2` 对应商城订单已履约完成，订单状态为 `COMPLETED`，但订单服务退款状态白名单未包含 `COMPLETED`，导致后台审核接口返回失败。本次将 `COMPLETED` 纳入后台/系统可退款订单状态，已完成商城订单可由售后审核正常进入退款流程；小程序用户直接退款仍保持原状态限制。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PATCH | `/api/admin-config/orders/aftersales/{id}/audit` | 售后类型为 `refund` 且关联订单 `orderStatus=COMPLETED` 时，审核通过触发订单退款会被订单服务拒绝 | 后台审核以 `operatorType=ADMIN` 触发退款时允许 `COMPLETED` 订单走同一退款流程，成功后订单状态更新为 `REFUNDED` 或 `PART_REFUNDED` | 无需改造 |
| POST | `/api/order/orders/{orderNo}/refunds` | 内部退款接口不接受 `COMPLETED` 状态 | 仅 `operatorType=ADMIN/SYSTEM` 的内部退款接受 `COMPLETED` 状态；默认 `USER` 仍拒绝 | 无需改造 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：`COMPLETED` 订单不再返回 `ORDER_REFUND_NOT_ALLOWED/当前订单状态不允许退款`
- 数据行为：
  - 后台售后审核通过时，已完成商城订单可以正常生成退款单。
  - 小程序默认用户退款不放开 `COMPLETED` 状态，避免绕过售后审核。
  - 全额退款成功后订单状态仍按既有逻辑更新为 `REFUNDED`。
  - 部分退款成功后订单状态仍按既有逻辑更新为 `PART_REFUNDED`。

## 前端改造

- 是否需要改造：否
- 改造点：无
- 兼容策略：前端继续提交现有 `aftersaleStatus/approvedAmount/approvedQuantity/refundMethod/refundStatus/remark`。

## 验证记录

- 环境：生产只读 PostgreSQL、本地单测
- 生产只读证据：售后单 `AFTERSALE_20260709183140_0e0f41a2` 关联订单 `MAL202607091557525359J222R`，`order_status=COMPLETED`，申请退款 `17160` 分，订单可退金额 `17160` 分，已有退款 `0` 分
- 本地验证：`mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest#refundShouldAllowCompletedMallOrderFromAdminAftersale -Dsurefire.failIfNoSpecifiedTests=false test` 通过
- 回归验证：`mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过
- 备注：待发布 `order` 后，在管理端重试该售后审核。
