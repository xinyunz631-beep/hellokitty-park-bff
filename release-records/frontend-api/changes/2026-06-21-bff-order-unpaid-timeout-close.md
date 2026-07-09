# 小程序未支付订单 30 分钟超时隐藏与关闭

## 背景

我的订单页待付款列表会展示历史未支付订单。业务要求创建超过 30 分钟的未支付订单不再在小程序展示，并由 XXL-JOB 定时关闭当天超时未支付订单。

## 后端变更

- `GET /api/bff/orders`：订单列表不再返回 `PENDING_PAYMENT/PAYING` 且 `created_at <= 当前时间 - 30 分钟` 的订单。
- 新增 XXL-JOB Handler：`orderUnpaidTimeoutCloseJobHandler`。
- 推荐 XXL-JOB 配置：`Cron = 0 0 1 * * ?`，每天凌晨 01:00 执行；`JobParam = 30`，阻塞处理使用单机串行。
- 定时任务只处理当天创建且超过支付窗口的未支付订单，避免误关刚创建、仍在支付窗口内的订单。
- 定时任务会写入 `PAYMENT_TIMEOUT_CLOSE` 状态事件，释放库存锁，释放促销券锁和促销快照，最后把订单状态置为 `CLOSED`、履约状态置为 `CANCELED`。

## 前端影响

- 小程序待付款 Tab 继续使用既有 `GET /api/bff/orders?sceneType=...` 数据做本地筛选即可。
- 超过 30 分钟仍未支付的订单会从订单列表消失；无需额外调用 `/api/bff/mall/reviews/mine` 处理待支付单。
- `/api/bff/mall/reviews/mine` 仍只用于商城完成单的待评价查重，不承载订单列表和待支付过滤。

## 鉴权和签名

- `GET /api/bff/orders` 仍为登录接口，`GET` 不需要签名。
- XXL-JOB Handler 为服务端内部调度入口，不暴露给小程序。

## 验证

- 本地编译通过：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-order-service,hellokitty-park-xxl-job-service -am compile`。
- UAT 已发布 `order`、`xxl-job`，外部 `GET /bff/actuator/health` 返回 `200 UP`，服务端 `order:8081`、`xxl-job:8087` Actuator 均返回 `UP`。
- UAT XXL-JOB 已配置并启用任务 `orderUnpaidTimeoutCloseJobHandler`：`Cron = 0 0 1 * * ?`，`JobParam = 30`，阻塞策略 `SERIAL_EXECUTION`。
- UAT 自动调度验证：`2026-06-21 21:45:00` 曾按旧配置验证 `trigger_code=200`、`handle_code=200`；当前推荐配置调整为每天凌晨 01:00 执行，降低高频扫描开销。
- UAT 数据验证：调度前当天超过 30 分钟未支付订单 4 单；调度后剩余 0 单，4 单均置为 `CLOSED/CANCELED`，并写入 `PAYMENT_TIMEOUT_CLOSE` 状态事件。
