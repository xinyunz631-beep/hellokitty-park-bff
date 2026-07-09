# 管理后台订单中心契约硬化

## 变更日期

2026-06-09

## 影响端

后端管理平台

## 变更类型

字段兜底 / 写接口校验 / 错误码补齐

## 涉及接口

| 模块 | 方法 | Path | 变化 |
| --- | --- | --- | --- |
| 售后审核 | PATCH | `/api/admin-config/orders/aftersales/{id}/audit` | 校验 `remark`、`approvedAmount`、`approvedQuantity`，返回补齐 `orderId` |
| 物流处理 | GET | `/api/admin-config/orders/logistics` | 新增兼容查询参数 `logisticsStatus`，保留 `statusText` |
| 物流处理 | PATCH | `/api/admin-config/orders/logistics/{id}` | 校验物流公司、运单号、备注、异常原因；同步 `tracking_number` 查询列；`statusText` 由后端按枚举生成 |
| 评价审核 | PATCH | `/api/admin-config/orders/reviews/{id}/status` | 屏蔽评价必须提交 `blockedReason`；恢复展示时清空历史屏蔽原因 |

## 前端影响

- `hkp-admin` 可以按 `codex/contracts/admin-api-requirements/order-center.md` 作为订单中心联调契约。
- 售后审核弹窗必须提交处理备注，核准金额和核准数量不能超过申请值。
- 物流处理弹窗必须提交物流公司、运单号、物流状态和备注；选择物流异常时必须提交异常原因。
- 前端可继续用 `statusText` 查询物流，也可以改用稳定枚举 `logisticsStatus`。
- 评价屏蔽必须提交屏蔽原因；评价恢复展示后后端不再回显旧屏蔽原因。

## 错误码

| 错误码 | 场景 |
| --- | --- |
| `ADMIN_ORDER_REMARK_REQUIRED` | 售后或物流处理备注为空 |
| `ADMIN_ORDER_AMOUNT_INVALID` | 核准金额或核准数量为负数、格式非法或超过申请值 |
| `ADMIN_ORDER_LOGISTICS_COMPANY_REQUIRED` | 物流公司为空 |
| `ADMIN_ORDER_LOGISTICS_TRACKING_REQUIRED` | 运单号为空 |
| `ADMIN_ORDER_LOGISTICS_EXCEPTION_REASON_REQUIRED` | 物流异常未填写原因 |
| `ADMIN_ORDER_REVIEW_BLOCK_REASON_REQUIRED` | 屏蔽评价未填写原因 |

## 验证

- 新增 `OrderAdminRepositoryTest` 覆盖售后金额越界、物流异常原因、物流运单同步、评价屏蔽原因和恢复展示清理。
- 本地已通过：`~/.local/bin/mvn -q -Dtest=OrderAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-admin-config-service -am test`。
- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- UAT 需发布 `admin-config` 后验证写接口正向数据回读。
