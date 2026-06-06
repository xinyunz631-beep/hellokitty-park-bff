# HelloKitty 飞书告警

本目录提供三类告警：

- Jenkins 发布成功和失败通知
- Java 服务、Supervisor、中间件容器和服务器资源异常/恢复通知
- 各服务 `*-error.log` 新增 ERROR 日志的五分钟聚合通知

## 飞书应用要求

1. 企业自建应用启用机器人能力并发布。
2. 应用开通 `im:message:send_as_bot` 权限。
3. 将机器人加入目标告警群。
4. 使用 `feishu_alert.py list-chats` 获取目标群 `chat_id`。

真实的 App ID、App Secret 和 Chat ID 只能写入服务器上的
`/etc/hellokitty-alerting/feishu.env`，文件权限必须为 `0600`。

## 服务器目录

```text
/opt/hellokitty-park/alerting/
/etc/hellokitty-alerting/feishu.env
/etc/hellokitty-alerting/monitor.env
/var/lib/hellokitty-alerting/state.json
```

监控通过 `hellokitty-alert-monitor.timer` 每分钟执行一次。第一次运行只记录
ERROR 日志文件当前位置，不发送历史日志。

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
