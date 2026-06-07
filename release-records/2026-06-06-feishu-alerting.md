# 2026-06-06 飞书发布与服务器告警接入

## 范围

- Jenkins 发布成功/失败消息卡片
- 9 个 Java 服务的 Supervisor 和 Actuator 健康检查
- PostgreSQL、Redis、RabbitMQ、Nacos、XXL-JOB 容器和端口检查
- CPU、内存、根磁盘阈值检查
- 9 个服务 ERROR 日志五分钟聚合告警
- 异常恢复通知
- 严重异常飞书电话加急：默认覆盖 CPU 高、服务进程异常、健康检查异常；
  告警群保留卡片记录，电话加急改为逐个 `open_id` 单聊卡片后触发
- 外部探活脚本：部署到非 UAT 主机后可发现整机 down 或公网入口不可达

## 安全要求

- App ID、App Secret、Chat ID 不进入 Git。
- 电话加急目标人员只配置 `open_id`，真实值不进入 Git。
- UAT 凭证保存在 `/etc/hellokitty-alerting/feishu.env`，权限为 `0600`。
- Jenkins Job XML 只调用通知脚本，不包含飞书凭证。

## UAT 部署

```text
/opt/hellokitty-park/alerting
/etc/hellokitty-alerting
/var/lib/hellokitty-alerting
/etc/systemd/system/hellokitty-alert-monitor.service
/etc/systemd/system/hellokitty-alert-monitor.timer
```

电话加急和外部探活新增文件：

```text
/opt/hellokitty-park/alerting/external_probe.py
/etc/hellokitty-alerting/external-probe.env
/etc/systemd/system/hellokitty-external-probe.service
/etc/systemd/system/hellokitty-external-probe.timer
```

首次检查结果：

- 31 个服务、容器、端口和资源检查项正常
- 9 个 ERROR 日志文件完成游标初始化
- 未发送历史 ERROR 日志
- 飞书群 `HelloKitty告警群` 绑定成功
- systemd timer 已启用，每分钟自动执行，自动触发结果为 `SUCCESS`
- 接入成功、Jenkins 发布成功和模拟服务器异常三类测试卡片发送成功

Jenkins `hellokitty-park-deploy` 已加入退出陷阱，发布通知失败不会改变原构建结果。
修改前 Job XML 已在 Jenkins Home 内生成带时间戳的备份。

电话加急需要飞书自建应用额外开通 `im:message.urgent:phone` 权限，并确保目标用户在告警群里。
电话加急会消耗企业短信/电话加急额度，默认配置文件中保持关闭，需要上线时显式设置
`ALERT_URGENT_PHONE_ENABLED=true`。
为降低群消息批量加急被运营商拦截的概率，严重告警不再对群消息做多人电话加急，
而是逐个 `open_id` 发送单聊卡片并加急该单聊消息。

## 待完成

- 获取生产服务器地址和 SSH 登录方式后部署同一套监控，设置 `ALERT_ENV=PROD`。
- 将 `external_probe.py` 部署到 UAT 之外的机器或 CI 定时任务，验证整机 down 电话加急。
