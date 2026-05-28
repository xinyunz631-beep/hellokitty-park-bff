# Jenkins CI 上传记录

本目录用于记录本次 Jenkins 部署相关的配置说明和上线归档。

## 归档内容

- Jenkins 运行在测试环境服务器 `47.99.149.184`
- `supervisor` 托管名：`hellokitty-jenkins`
- 本机监听：`127.0.0.1:8088`
- 域名入口：`https://hellokitty-uat.yoursite.xin/jenkins/`
- 初始密码文件：`/opt/hellokitty-park/jenkins_home/secrets/initialAdminPassword`

## 用途

后续如果 Jenkins 配置、任务脚本、Nginx 反代路径或 supervisor 启动方式有更新，都继续追加到这里。

## 2026-05-28 参数补充

- `hellokitty-park-deploy` 已补充 `GIT_BRANCH` 下拉参数：`main`、`dev`、`uat`、`prod`
- 模块参数已从文本输入框改为勾选列表：`DEPLOY_MENU`、`DEPLOY_MEMBER`、`DEPLOY_ADMIN_CONFIG`、`DEPLOY_BFF`
- 勾选一个模块就是单模块部署，勾选多个模块就是多模块部署
- 已接入模块会按选择执行 Maven 构建、替换对应 jar 并重启对应 supervisor 服务
- Jenkins 构建环境已补齐 JDK 21：`/usr/lib/jvm/java-21-alibaba-dragonwell-21.0.10.0.10-1.1.alnx4.x86_64`
- 构建脚本会匹配 Spring Boot 可执行 jar，并排除 `.original` 文件
- 原 Jenkins job 配置已备份为 `/opt/hellokitty-park/jenkins_home/jobs/hellokitty-park-deploy/config.xml.bak-20260528-checkbox-modules`
- BFF 单模块发布失败后已重启 Jenkins 重新加载脚本，第 3 次构建验证 `SUCCESS`
- Jenkins 发布脚本已补充模块 `/actuator/health` 等待逻辑，BFF 发布会额外等待 `member:8083`、`menu:8085`、`admin-config:8086`
- BFF 启动脚本已补充等待 `8085`、`8086`，第 5 次 BFF 单模块构建验证 `SUCCESS`
