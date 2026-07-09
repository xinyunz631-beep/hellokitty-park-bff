# 管理端售后审核触发真实退款退券链路

## 基本信息

- 日期：2026-06-25
- 分支：uat -> prod
- 提交：待提交
- 发布环境：生产
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为变更 / 错误码补齐 / 无新增路径

## 变更摘要

管理端退款售后审核通过或完成时，不再只更新 `admin_order_aftersale` 状态，而是同步调用订单服务统一退款接口，推进支付原路退款、票务退票、库存释放和券返还。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PATCH | `/api/admin-config/orders/aftersales/{id}/audit` | 审核表单可把售后记录标成 `approved/succeeded`，但不会触发支付退款或券返还 | `aftersaleType=refund` 且 `aftersaleStatus=approved/completed` 时，后端调用订单服务退款链路；失败返回业务错误，不伪造成功 | 无新增字段必填；失败时按业务错误提示，成功后以返回的后端退款字段展示 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无，仍要求 `remark`
- Header/鉴权变化：无，继续走管理端鉴权和 `API_ADMIN_ORDER_OPERATION`

## 响应变化

- 新增字段：退款售后响应可能回填 `backendRefundNo/refundNo/payRefundNo/orderRefundAmountCent/orderRefundResult/payRefundStatus`
- 删除字段：无
- 业务码/错误码：新增 `ADMIN_ORDER_REFUND_FAILED`
- 数据行为：退款售后审核成功后，支付退款和券返还以后端订单服务事实为准；前端传入的 `refundStatus` 不再代表真实退款已发生；支付退款初次返回 `PROCESSING` 时，订单服务会短轮询支付服务，若确认 `SUCCESS` 会继续完成订单退款和券返还

## 前端改造

- 是否需要改造：建议按业务错误和后端退款字段展示
- 改造点：售后审核成功后刷新售后单、订单详情或支付流水；如返回 `ADMIN_ORDER_REFUND_FAILED`，保留当前弹窗错误提示，不应展示退款成功
- 兼容策略：路径、方法、请求字段保持不变

## 验证记录

- 环境：本地
- 请求：`mvn -pl hellokitty-park-admin-config-service,hellokitty-park-order-service -am -DskipTests -Dcode.quality.skip=true compile`
- 结果：通过
- 备注：待生产发布后回查问题售后单退款、退款单和券状态
