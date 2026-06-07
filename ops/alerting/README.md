# HelloKitty 飞书告警

本目录提供三类告警：

- Jenkins 发布成功和失败通知
- Java 服务、Supervisor、中间件容器和服务器资源异常/恢复通知
- 各服务 `*-error.log` 新增 ERROR 日志的五分钟聚合通知
- 严重异常电话加急通知
- 从外部机器探测 UAT 整机和公网入口存活

## 飞书应用要求

1. 企业自建应用启用机器人能力并发布。
2. 应用开通 `im:message:send_as_bot` 权限。
3. 如需电话加急，开通 `im:message.urgent:phone` 权限，并确认企业有短信/电话加急额度。
4. 将机器人加入目标告警群，群设置允许机器人加急消息。
5. 使用 `feishu_alert.py list-chats` 获取目标群 `chat_id`。
6. 使用 `feishu_alert.py list-chat-members --chat-id <chat_id>` 获取需要电话加急人员的 `open_id`，
   写入 `FEISHU_URGENT_OPEN_IDS`，多个用户用英文逗号分隔。

真实的 App ID、App Secret 和 Chat ID 只能写入服务器上的
`/etc/hellokitty-alerting/feishu.env`，文件权限必须为 `0600`。

## 服务器目录

```text
/opt/hellokitty-park/alerting/
/etc/hellokitty-alerting/feishu.env
/etc/hellokitty-alerting/monitor.env
/etc/hellokitty-alerting/external-probe.env
/var/lib/hellokitty-alerting/state.json
/var/lib/hellokitty-alerting/external-probe-state.json
```

监控通过 `hellokitty-alert-monitor.timer` 每分钟执行一次。第一次运行只记录
ERROR 日志文件当前位置，不发送历史日志。

本机监控默认只发飞书卡片。设置 `ALERT_URGENT_PHONE_ENABLED=true` 且配置
`FEISHU_URGENT_OPEN_IDS` 后，下列严重异常会先在告警群发卡片，再逐个给
`open_id` 发送单聊卡片，并对每条单聊卡片追加飞书电话加急：

- `ALERT_URGENT_CATEGORIES` 中的类别，默认是服务进程异常、服务健康检查异常
- `ALERT_URGENT_KEYS` 中的检查项，默认是 `resource:cpu`

恢复通知不打电话，避免恢复阶段重复打扰。

## 外部探活

整台 UAT 服务器 down 时，本机 timer 也会停止，所以需要把 `external_probe.py`
部署到另一台机器或 CI 定时任务上。它会探测：

- `https://hellokitty-uat.yoursite.xin/bff/actuator/health`
- `http://47.99.149.184:8086/actuator/health`
- `tcp://47.99.149.184:22`

目标通过 `EXTERNAL_PROBE_TARGETS` 配置，格式为：

```text
名称=HTTP_URL,名称=tcp://host:port
```

外部探活发现连续失败达到 `EXTERNAL_PROBE_FAILURE_THRESHOLD` 后发送飞书卡片；
如果 `ALERT_URGENT_PHONE_ENABLED=true`，会同时逐个单聊电话加急指定用户。

## Jenkins 接入

在 Jenkins Shell 构建脚本顶部设置退出陷阱：

```bash
ALERT_BUILD_STARTED_AT=$(date +%s)
release_notify() {
  rc=$?
  trap - EXIT
  set +e
  DEPLOY_ENV=UAT python3 /opt/hellokitty-park/alerting/jenkins_notify.py \
    --exit-code "$rc" \
    --started-at "$ALERT_BUILD_STARTED_AT"
  exit "$rc"
}
trap release_notify EXIT
```

凭证不写入 Jenkins Job XML，通知器统一读取服务器受限配置文件。
