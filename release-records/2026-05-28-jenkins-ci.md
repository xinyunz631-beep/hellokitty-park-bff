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

## 6. 任务参数补充

Jenkins 任务 `hellokitty-park-deploy` 已补充分支和模块勾选参数：

| 参数 | 类型 | 可选值/示例 | 说明 |
| --- | --- | --- | --- |
| `GIT_BRANCH` | 下拉选择 | `uat`、`prod`、`main` | 从 GitHub 拉取指定分支构建，默认优先使用 `uat` |
| `DEPLOY_MENU` | 勾选框 | 勾选/不勾选 | 是否部署 `menu` 模块 |
| `DEPLOY_MEMBER` | 勾选框 | 勾选/不勾选 | 是否部署 `member` 模块 |
| `DEPLOY_ADMIN_CONFIG` | 勾选框 | 勾选/不勾选 | 是否部署 `admin-config` 模块 |
| `DEPLOY_BFF` | 勾选框 | 勾选/不勾选 | 是否部署 `bff` 模块 |

模块参数现在是页面上的勾选列表。勾选一个模块就是单模块部署，勾选多个模块就是多模块部署；如果一个模块都不勾选，构建脚本会直接失败并提示至少选择一个模块。

当前已接入部署模块：

| 模块参数 | Maven 模块 | Supervisor 服务 | Jar 部署路径 |
| --- | --- | --- | --- |
| `menu` | `hellokitty-park-menu-service` | `hellokitty-menu` | `/opt/hellokitty-park/apps/menu/hellokitty-park-menu-service.jar` |
| `member` | `hellokitty-park-member-service` | `hellokitty-member` | `/opt/hellokitty-park/apps/member/hellokitty-park-member-service.jar` |
| `admin-config` | `hellokitty-park-admin-config-service` | `hellokitty-admin-config` | `/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar` |
| `bff` | `hellokitty-park-bff-service` | `hellokitty-bff` | `/opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar` |

Jenkins 构建环境已补齐 JDK 21：

```text
/usr/lib/jvm/java-21-alibaba-dragonwell-21.0.10.0.10-1.1.alnx4.x86_64
```

构建脚本会使用 `JAVA_HOME` 指向该 JDK，并用 `artifact*.jar` 匹配 Spring Boot 重新打包后的可执行 jar，排除 `.original` 文件。

Jenkins GitHub 拉取仍使用服务器上的 deploy key：

```text
/opt/hellokitty-park/jenkins_home/.ssh/id_ed25519
```

本次修改前的 Jenkins job 配置已备份到：

```text
/opt/hellokitty-park/jenkins_home/jobs/hellokitty-park-deploy/config.xml.bak-20260528-branch-module
/opt/hellokitty-park/jenkins_home/jobs/hellokitty-park-deploy/config.xml.bak-20260528-checkbox-modules
/opt/hellokitty-park/jenkins_home/jobs/hellokitty-park-deploy/config.xml.bak-20260528-member-checkbox
```

## 7. 发布失败修正

一次 BFF 单模块发布失败，控制台显示：

```text
Jar not found for module: bff
```

原因是 Jenkins 进程仍在使用旧脚本，旧脚本按 `artifact-*.jar` 查找产物；实际 Spring Boot 产物为 `hellokitty-park-bff-service.jar`。重启 `hellokitty-jenkins` 后，Jenkins 已加载新的 `artifact*.jar` 匹配规则。

已重新触发 `uat` 分支只发布 `bff` 的第 3 次构建，结果为 `SUCCESS`，并确认发布脚本安装的是：

```text
hellokitty-park-bff-service/target/hellokitty-park-bff-service.jar
```

## 8. 启动健康检查补强

BFF 发布后曾出现 Jenkins 构建结束时服务仍处于 `STARTING` 的情况。现已补强 Jenkins job 脚本：

1. 每个被选择的模块重启后，都会等待对应 `/actuator/health` 返回成功。
2. BFF 发布时会额外检查本机依赖端口：`member:8083`、`menu:8085`、`admin-config:8086`。
3. 如果健康检查超时，Jenkins 构建会失败，不再提前显示发布成功。

BFF 启动脚本也已补充对 `8085` 和 `8086` 的等待，避免 BFF 在本机依赖未就绪时提前启动。

相关备份：

```text
/opt/hellokitty-park/jenkins_home/jobs/hellokitty-park-deploy/config.xml.bak-20260528-health-wait
/opt/hellokitty-park/apps/bff/run-bff.sh.before-admin-wait.*
```

已重新触发 `uat` 分支只发布 `bff` 的第 5 次构建，结果为 `SUCCESS`，日志确认已等待 BFF、member、menu、admin-config 健康检查。
