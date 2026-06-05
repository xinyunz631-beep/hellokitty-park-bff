# 2026-06-05 Pay 支付操作留痕发布记录

## 1. 本次目标

补齐 pay 模块支付链路审计留痕，确保每次预支付拉起、支付渠道回调、主动查询支付订单都能写入数据库，便于排查渠道调用、回调验签/解析、金额校验和重复回调问题。

## 2. 本次交付

| 类型 | 内容 |
| --- | --- |
| 数据库 | 新增 `pay_payment_operation_log` 支付操作明细表 |
| 代码 | 新增支付操作日志实体、Mapper、独立事务写入服务 |
| 预支付 | 成功/失败都记录请求、响应、状态、错误和耗时 |
| 回调 | 成功、重复、未支付、解析/验签失败、金额不匹配都记录 |
| 主动查询 | 每次查询记录本地状态、渠道响应、支付状态和耗时 |
| 运行修复 | JSONB 字段更新显式使用 `::jsonb` cast，避免 LambdaUpdate 按 varchar 写入 |
| 文档 | 更新 pay 模块支付集成说明 |

## 3. 文件清单

| 文件 | 说明 |
| --- | --- |
| `hellokitty-park-pay-service/src/main/resources/db/migration/V2__create_pay_payment_operation_log.sql` | Flyway 迁移 |
| `release-records/uploads/2026-06-05-pay-operation-log/pay-operation-log.sql` | UAT 手工 SQL |
| `release-records/uploads/2026-06-05-pay-operation-log/README.md` | SQL 说明 |
| `docs/pay-module-payment-integration.md` | 支付表结构与链路说明 |

## 4. UAT 数据库执行

已在 UAT PostgreSQL `hellokitty_park` 执行：

```bash
release-records/uploads/2026-06-05-pay-operation-log/pay-operation-log.sql
```

执行结果：

```text
CREATE TABLE
CREATE INDEX
CREATE INDEX
CREATE INDEX
CREATE INDEX
CREATE INDEX
```

验证结果：

```text
pay_payment_operation_log 表存在 15 个字段
pay_payment_operation_log_pkey
idx_pay_payment_operation_log_channel_type_created
idx_pay_payment_operation_log_created_at
idx_pay_payment_operation_log_order_no
idx_pay_payment_operation_log_pay_no
idx_pay_payment_operation_log_status
```

## 5. 本地验证

主工作区存在无关未跟踪 `* 2.java` 重复类文件，直接 Maven 编译会失败。已使用干净临时 worktree 验证本次 pay 改动：

```bash
mvn -q -pl hellokitty-park-pay-service -am -DskipTests compile
git diff --check -- hellokitty-park-pay-service docs/pay-module-payment-integration.md release-records/uploads/2026-06-05-pay-operation-log
```

结果：通过。

## 6. UAT 发布后验证

第一次 Jenkins 发布后，UAT mock 预支付验证发现 `payment_params` 更新 JSONB 字段时被 MyBatis-Plus `LambdaUpdateWrapper` 按 varchar 传参，PostgreSQL 返回类型错误。

已补充修复：

```text
payment_params = {0}::jsonb
callback_payload = {0}::jsonb
```

## 7. 需要部署模块

| 模块 | 原因 |
| --- | --- |
| `pay` | 新增支付操作留痕写入逻辑和 Flyway 迁移 |
