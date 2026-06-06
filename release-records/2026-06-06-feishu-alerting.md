# 2026-06-06 飞书发布与服务器告警接入

## 范围

- Jenkins 发布成功/失败消息卡片
- 9 个 Java 服务的 Supervisor 和 Actuator 健康检查
- PostgreSQL、Redis、RabbitMQ、Nacos、XXL-JOB 容器和端口检查
- CPU、内存、根磁盘阈值检查
- 9 个服务 ERROR 日志五分钟聚合告警
- 异常恢复通知

## 安全要求

- App ID、App Secret、Chat ID 不进入 Git。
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

首次检查结果：

- 31 个服务、容器、端口和资源检查项正常
- 9 个 ERROR 日志文件完成游标初始化
- 未发送历史 ERROR 日志
- 飞书群 `HelloKitty告警群` 绑定成功
- systemd timer 已启用，每分钟自动执行，自动触发结果为 `SUCCESS`
- 接入成功、Jenkins 发布成功和模拟服务器异常三类测试卡片发送成功

Jenkins `hellokitty-park-deploy` 已加入退出陷阱，发布通知失败不会改变原构建结果。
修改前 Job XML 已在 Jenkins Home 内生成带时间戳的备份。

## 待完成

- 获取生产服务器地址和 SSH 登录方式后部署同一套监控，设置 `ALERT_ENV=PROD`。
