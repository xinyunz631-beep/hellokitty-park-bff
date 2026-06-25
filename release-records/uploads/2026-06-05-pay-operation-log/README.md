# Pay 支付操作留痕数据库脚本

## 文件

- `pay-operation-log.sql`

## 作用

新增 `pay_payment_operation_log` 表，用于记录每次预支付拉起、渠道回调、主动支付订单查询的请求、响应、状态、错误和耗时。

该 SQL 与 pay 服务 Flyway 迁移 `V2__create_pay_payment_operation_log.sql` 保持一致，并使用 `IF NOT EXISTS`，可在 UAT 手工先执行，服务发布后 Flyway 再执行不会冲突。
