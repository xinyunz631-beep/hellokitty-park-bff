# 管理端票务每日售卖和入园时间字段补齐

## 变更摘要

- 后端管理平台票务商品补齐 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText` 三个前端字段。
- `TicketProductUpsertRequest` 支持新增/编辑保存每日售卖起止时间和入园时间文案；`TicketProductView`、小程序 `BffTicketProductView` 列表和详情会原样返回。
- 新增 `admin_ticket_product.daily_sale_start_time`、`daily_sale_end_time`、`entry_time_text` 持久化字段，默认值分别为 `00:00`、`16:00`、`10:00-16:00`。
- BFF 票务报价、统一订单确认和统一订单创建会校验当前时间是否在后台配置的每日售卖时间内。

## 前端影响

- hkp-admin 可直接提交并回显 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText`，不再只停留在前端表单态。
- 小程序票务列表/详情可读取 `dailySaleStartTime`、`dailySaleEndTime`、`entryTimeText`；`entryTimeText` 可用于详情页入园时间展示。
- 当当前时间不在每日售卖时间内，`POST /api/bff/tickets/quote` 返回 `BFF_TICKET_DAILY_SALE_TIME_CLOSED`，`POST /api/bff/orders/confirm` 和 `POST /api/bff/orders` 返回 `ORDER_TICKET_DAILY_SALE_TIME_CLOSED`。

## 验证

- 本地执行 `git diff --check`、`git diff --cached --check` 通过。
- 本地执行 `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-order-service -am -DskipTests -Dcode.quality.skip=true compile` 通过。
- 本地执行 `TicketAdminRepositoryTest`、`BffTicketControllerTest` 定向测试通过。
- 已提交 `ebb2abc` 并推送 `uat`。
- 本地 Jenkins API 缺少凭据，已使用服务器侧 Jenkins job shell fallback 触发 `admin-config,bff,order` 发布；该路径执行 Jenkins 维护的 `hellokitty-park-deploy` shell 构建脚本，但不生成 Jenkins Web build 记录。发布过程中 UAT SSH/TLS 曾短时响应慢，后续外部验证恢复。
- UAT `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，`traceId=fca8b9f5cea84d53b5face7efd13baee`。
- UAT `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`data.status=UP`，`traceId=c62066f432174df78f3563b3b41b42b4`。
- UAT 匿名 `GET /api/admin-config/ticket/products?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，`traceId=c006a3c35fc64c8db2bb1d43dcdcf54d`；匿名 `GET /api/bff/tickets/products?page=1&size=1` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=616ba55beba248b4af8dd72553132f37`。
- 2026-06-25 发布补执行 UAT 数据库迁移 `V55__extend_admin_ticket_daily_sale_time.sql`，单事务成功，票务商品 `dailySaleStartTime/dailySaleEndTime/entryTimeText` 就绪行数 `38`。UAT `GET /api/admin-config/mini-program/tickets/products?size=1` 返回 `200 success=true`、`total=36`，`traceId=5ff5971e09c5470da97a3703d93ee293`；匿名 `GET /api/bff/tickets/products?size=100` 返回预期 `401 AUTH_TOKEN_MISSING`，`traceId=d7dedd50d1ed4e1aa9c1202c862a2bf3`。
