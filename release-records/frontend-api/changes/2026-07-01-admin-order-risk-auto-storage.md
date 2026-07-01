# 管理端订单风险自动入库

- 日期：2026-07-01
- 影响端：后端管理平台、hkp-admin
- 影响接口：`GET /api/admin-config/orders/risks`、`PATCH /api/admin-config/orders/{id}/risk`、`PATCH /api/admin-config/orders/risks/{riskId}`
- 类型：行为修复 / 风险记录入库 / 无新增路径

## 背景

生产 `admin_order_risk` 表存在但无任何记录，财务风控页只读取该表，导致页面长期空态。后端也没有把订单退款、售后状态转为风险记录的入库逻辑。

## 行为变更

- `GET /api/admin-config/orders/risks` 在查询列表前，会按请求的 `startAt/endAt` 时间窗同步订单退款风险候选到 `admin_order_risk`。
- 自动入库范围收敛在退款/售后相关风险：
  - 退款中、售后中：`medium / pending`
  - 已退款：`medium / pending`
  - 退款失败或拒绝：`high / pending`
- 自动风险使用确定性 `riskId=RISK-ORDER-{orderNo}`，重复查询只做幂等 upsert，不重复插入。
- 已处理为 `resolved` 或 `ignored` 的风险不会被自动同步重新打开。
- 旧路径 `PATCH /api/admin-config/orders/{id}/risk` 改为真正写入或更新 `admin_order_risk`，用于手动标记订单风险，不再返回 `ADMIN_ORDER_RISK_STORAGE_REQUIRED`。
- `PATCH /api/admin-config/orders/risks/{riskId}` 继续用于处理已入库风险记录。

## 前端影响

- 财务风控页继续使用现有列表和处理接口，不需要新增字段。
- 查询时间窗仍建议由前端传入，后端只在有明确时间窗时同步候选风险，避免无边界扫描历史订单。
- 风险处理提交 `riskStatus/handleRemark` 的逻辑不变。

## 验证

- 本地先写失败测试覆盖列表查询前自动同步和旧风险 PATCH 入库。
- 本地 `admin-config -am -DskipTests compile` 通过。
- `OrderAdminMapper.xml` 通过 XML 语法校验。
- Java 业务 SQL 扫描通过，新增 SQL 均在 MyBatis XML。
- 定向 JUnit 被仓库既有 testCompile 缺类阻断，阻断项包括 `InternalMiniProgramTicketControllerTest`、`CouponVerificationServiceTest` 等，与本次改动无关。
- 待发布 `admin-config` 后，用生产登录态查询最近 7 天财务风控页，并确认 `admin_order_risk` 有退款风险记录入库。
