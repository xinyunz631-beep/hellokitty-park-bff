# 会员券到账与到期订阅通知

- 日期：2026-11-25
- 分支：`uat`
- 发布环境：UAT
- 影响端：HelloKitty 小程序、会员营销后端、XXL-JOB
- 影响模块：`admin-config`、`xxl-job`；thirdparty 使用已有发送接口
- 状态：UAT 代码已发布；真实微信模板尚未配置，定时任务保持禁用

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

- 后端提交：`309cdd55`，分支 `uat`；飞书卡片时区修复 `4ee60de2`；未合入或发布 `prod`。
- UAT Jenkins：`hellokitty-park-uat-deploy #71`（`admin-config,thirdparty,xxl-job`）、`#72`、`#73`（均为 `xxl-job`）均为 `SUCCESS`。
- UAT 运行核验：`admin-config/status` 返回 `200 UP`；`xxl-job:8087/actuator/health` 与 `thirdparty:8089/actuator/health` 均返回 `200 UP`；Flyway `V129` 成功；RabbitMQ 队列 `hellokitty.marketing.coupon-notification.queue` 已创建。
- UAT XXL-JOB 元数据库与 Admin 容器此前为 `Exited (137)`，本次按任务发布需要启动；两个容器当前均为 `RUNNING`。UAT 主机可用内存较低，启动后容器仍受原有 memory limits 限制。
- UAT 执行器环境备份：`/opt/hellokitty-park/apps/xxl-job/xxl-job.env.bak.20261125-1825`；新增 `XXL_JOB_EXECUTOR_IP=172.18.0.1`。XXL 执行器组地址从旧 `host.docker.internal:9997` 修正为 `172.18.0.1:9997`，回滚记录保存在本机 `/tmp/hkp-uat-xxl-job-group-1-20261125-rollback.json`。
- 为发送用户要求的 UAT 飞书告警，在 UAT 创建 `/etc/hellokitty-alerting/feishu.env`，权限 `0640 root:ubuntu`；UAT 服务 `ALERT_ENV=UAT`。
- XXL-JOB：注册 `id=3`、`jobHandler=memberCouponExpiryReminderJobHandler`、Cron `0 0 9 * * ?`、任务组 `hellokitty-park-xxl-job-service`。UAT 执行器地址修正为 `172.18.0.1:9997`；旧任务原本均禁用。新任务当前 `trigger_status=0`，等待 UAT 模板配置后启用。
- Feishu dry-run：手动参数 `{"dryRun":true,"targetDate":"2026-11-28"}` 执行成功，`candidateCount=0`、`queuedCount=0`；UAT Feishu 卡片已发送到 HelloKitty 告警群。时区修复后事件 ID `HKP-XXL-20261125191117790-0510F0E0`，开始/结束时间按 Asia/Shanghai 格式化；截图由用户在对话中提供。
- UAT 小程序 AppID `wx72b9e08ce45d3e79` 的微信模板列表当前为 0，两个用户提供的模板 ID 都未登记；UAT Nacos 中也没有 `hellokitty-park-thirdparty-service.yaml`。因此本次未启用定时任务，也未执行真实微信发送。需先在 UAT 小程序登记到账和到期模板，并配置匹配的模板 ID / AppID allowlist 后再启用。
- 小程序授权入口已提交到 `hkp-mp` 分支 `feature/coupon-subscribe-notifications-uat`（`bc6d533`），尚未上传 UAT/微信预览版；`check:package-boundary` 通过，整体 `typecheck` 仍被未修改的订单详情类型错误阻断。
- 外部 UAT HTTPS 健康检查因证书过期未通过；本次服务健康核验使用 UAT 主机内网端口完成。
