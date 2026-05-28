# 2026-05-28 Jenkins CI 部署记录

本次更新在测试环境服务器 `47.99.149.184` 上补齐 Jenkins，用于后续打包、上传和回归验证，减少手工传包成本。

## 1. 部署信息

| 项目 | 内容 |
| --- | --- |
| 服务名 | `hellokitty-jenkins` |
| 监听端口 | `127.0.0.1:8088` |
| 对外入口 | `https://hellokitty-uat.yoursite.xin/jenkins/` |
| 运行方式 | `supervisor` 托管 |
| Java Runtime | Java 21 |
| Jenkins Home | `/opt/hellokitty-park/jenkins_home` |
| War 文件 | `/opt/hellokitty-park/jenkins/jenkins.war` |
| Nginx 入口 | 80/443 反代到 `127.0.0.1:8088` |

## 2. 当前状态

- `supervisorctl status hellokitty-jenkins` 为 `RUNNING`
- `curl -I http://127.0.0.1:8088/jenkins/` 可返回 Jenkins 响应
- `curl -I https://hellokitty-uat.yoursite.xin/jenkins/` 可通过域名访问
- 初始化安装向导可通过 `initialAdminPassword` 文件继续完成

## 3. 初始登录

首次安装密码保存在：

```text
/opt/hellokitty-park/jenkins_home/secrets/initialAdminPassword
```

Jenkins 初始访问地址：

```text
https://hellokitty-uat.yoursite.xin/jenkins/
```

## 4. 托管方式

```bash
supervisorctl status hellokitty-jenkins
supervisorctl start hellokitty-jenkins
supervisorctl stop hellokitty-jenkins
supervisorctl restart hellokitty-jenkins
tail -f /opt/hellokitty-park/logs/jenkins/supervisor.log
```

## 5. 用途

1. 拉取 GitHub 仓库代码。
2. 执行 Maven 打包。
3. 产出测试环境可直接部署的 jar 包。
4. 减少人工传包和重复上传。
