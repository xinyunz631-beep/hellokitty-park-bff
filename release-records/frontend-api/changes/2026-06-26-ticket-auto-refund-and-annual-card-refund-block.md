# 2026-06-26 票务自动退款与年卡退款拦截

## 背景

- 新增 XXL-JOB 每天 00:30 同步深大商城/酒店库存。
- 新增 XXL-JOB 每天 02:00 退款上一自然日未核销门票/快速通。
- 小程序年卡类订单不允许在线申请退款。

## 后端变更

- `hellokitty-park-xxl-job-service`
  - `shendaMallInventorySyncJobHandler` 推荐 Cron：`0 30 0 * * ?`
  - `ticketNoShowAutoRefundJobHandler` 推荐 Cron：`0 0 2 * * ?`
  - 新增手动触发：`POST /api/xxl-job/orders/tickets/no-show-refunds`
- `hellokitty-park-order-service`
  - 新增内部任务接口：`POST /api/order/jobs/tickets/no-show-refunds`
  - 年卡类退款返回：`ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED`
  - 返回文案：`年卡类订单暂不支持在线退款，请联系客服`
- `hellokitty-park-thirdparty-service`
  - 深大三方调用日志 `thirdparty_api_call_log.endpoint` 记录最终 URL，包含主机和端口。

## 配置

- 新增 Nacos 模板：`docs/nacos/hellokitty-park-xxl-job-service.yaml`
- 深大库存同步配置：
  - `shenda.inventory-sync.thirdparty-base-url`
  - `shenda.inventory-sync.mall-method-name`
  - `shenda.inventory-sync.hotel-method-name`
- 自动退款配置：
  - `order.auto-ticket-refund.order-service-base-url`
  - `order.auto-ticket-refund.default-limit`

## 验证

- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-common,hellokitty-park-order-service,hellokitty-park-bff-service,hellokitty-park-thirdparty-service,hellokitty-park-xxl-job-service -am compile`
- `~/.local/bin/mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-order-service -am -Dtest=OrderLifecycleMapperXmlTest test`
- `git diff --check`
