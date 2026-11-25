# 会员券到账与到期订阅通知

- 日期：2026-11-25
- 分支：`uat`
- 发布环境：UAT
- 影响端：HelloKitty 小程序、会员营销后端、XXL-JOB
- 影响模块：`admin-config`、`xxl-job`；thirdparty 使用已有发送接口
- 状态：代码完成，待 UAT 发布与运行配置核对

## 变更摘要

- CRM 会员券实例创建时，在同一数据库事务中写入到账通知 outbox；管理服务通过 RabbitMQ 异步发送 `coupon-issued` 模板。
- XXL-JOB 每天北京时间 09:00 扫描三天后到期且仍可用/锁定的券，将到期提醒写入同一 outbox，再由 MQ 异步发送 `coupon-expiry-reminder` 模板。
- 发送端按事件编号幂等；用户未授权、身份缺失、模板配置错误或微信发送结果不明时记录状态，不回滚已发放的券，也不对不明结果盲目重发。
- 小程序在用户主动领券或兑换操作中申请两个模板的订阅授权；拒绝授权不阻断领券/兑换。
- XXL-JOB 成功、失败结果复用现有飞书告警卡片，成功摘要包含目标到期日、候选券数、入队数和 dry-run 状态。

## 模板字段

- `coupon-issued`：模板 ID `H0eITDitKIaBfCCbO3CnIWm7iqDtTwAg1SS_S-wf2oc`；`thing1/amount2/time3/thing4/time6` 由真实券实例和券模板生成。
- `coupon-expiry-reminder`：模板 ID `P3XQDhzLckqPwjXpIltmK6edTDJQ0xxlIOJt4C1u7KQ`；`thing1/time3/number5/thing4` 由真实券实例生成。
- 每日任务的 JobHandler：`memberCouponExpiryReminderJobHandler`。
- 推荐 Cron：`0 0 9 * * ?`；例如 20 日到期的券在 17 日 09:00 提醒。
- 试运行参数：`{"dryRun":true,"targetDate":"2026-11-28"}`；只统计候选券并发送 XXL-JOB 飞书执行卡片，不写入通知队列。

## API 语义

- `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant-and-notify` 路径及请求结构保持兼容。
- 发券成功后首次响应的 `messageStatus=IN_PROGRESS` 表示到账通知已异步排队；后续幂等重放读取当前状态。
- 消息模板内容取服务端券实例/模板事实；`data` 字段为兼容旧调用保留，不再决定实际消息文案。
- 不新增 BFF 公开接口；内部订阅消息发送接口复用已有 thirdparty-service 路由。

## UAT 配置与验收

- thirdparty-service Nacos 配置需包含两个模板的 allowlist，且 AppID、模板 ID 与 UAT 当前使用的小程序一致。
- 微信一次性订阅授权由微信侧控制；每次接受只提供对应模板的一次发送机会，用户拒绝时券操作照常完成。
- XXL-JOB 注册任务后先用 dry-run 手动触发，确认 Feishu 卡片环境为 UAT，再启用每日调度。
- 发布结果、任务编号、飞书告警截图和最终 Nacos 核对结果在完成 UAT 发布后补录。
