# 测试环境中间件连接信息

测试环境公网 IP：`47.99.149.184`

## 组件地址

| 组件 | 地址 | 库名/说明 | 账号 | 密码 |
| --- | --- | --- | --- | --- |
| PostgreSQL | `47.99.149.184:5432` | `hellokitty_park` | `hellokitty` | `hellokitty` |
| Redis | `47.99.149.184:6379` | 无密码 | - | - |
| RabbitMQ | `47.99.149.184:5672` | AMQP | `hellokitty` | `hellokitty` |
| RabbitMQ UI | `http://47.99.149.184:15672` | 管理台 | `hellokitty` | `hellokitty` |
| Nacos API | `47.99.149.184:8848` | 服务注册/配置中心 API | - | - |
| Nacos Console | `http://47.99.149.184:18848` | 控制台 | `nacos` | `nacos` |
| Nacos gRPC | `47.99.149.184:9848` | 客户端 gRPC | - | - |
| Nacos gRPC | `47.99.149.184:9849` | 服务端 gRPC/Raft | - | - |
| BFF | `http://47.99.149.184:8080` | 前端测试入口，直连 Java 端口 | - | - |
| BFF | `http://47.99.149.184` | Nginx 反代入口，80 -> 8080 | - | - |
| BFF HTTPS | `https://hellokitty-uat.yoursite.xin` | 当前备案主测试入口，Nginx 443 -> BFF 8080 | - | - |
| Jenkins | `https://hellokitty-uat.yoursite.xin/jenkins/` | CI/CD 控制台，Nginx 443 -> 127.0.0.1:8088 | - | 首次安装密码见 `/opt/hellokitty-park/jenkins_home/secrets/initialAdminPassword` |
| BFF 临时 HTTPS | `https://probiotic-bounce-feisty.ngrok-free.dev` | ngrok 免费域名，临时兜底入口 | - | - |
| BFF 历史 HTTPS | `https://hellokitty-uat.wrwdb.cn` | 历史域名，不再作为前端主入口 | - | - |

## 本地业务服务地址

| 服务 | 地址 | 说明 |
| --- | --- | --- |
| menu-service | `http://localhost:8085` | 购票列表、菜单读接口 |
| admin-config-service | `http://localhost:8086` | CMS 资源位、后台配置和发布接口 |
| promotion-service | `http://localhost:8082` | 通用促销试算和核销 |
| pay-service | `http://localhost:8084` | 支付预下单和回调 |
| xxl-job-service | `http://localhost:8087` | 节假日同步调度 |

## 本地连接测试环境

项目的各服务 `application.yml` 已经使用环境变量读取 PostgreSQL、Redis、RabbitMQ、Nacos 地址。启动服务前先导入测试环境变量：

```bash
set -a
source infra/test.env.example
set +a
```

然后按需启动服务，例如：

```bash
mvn -pl hellokitty-park-bff-service -am spring-boot:run
mvn -pl hellokitty-park-promotion-service -am spring-boot:run
```

## 直连检查

```bash
psql "postgresql://hellokitty:hellokitty@47.99.149.184:5432/hellokitty_park"
redis-cli -h 47.99.149.184 -p 6379 ping
curl -I http://47.99.149.184:15672
curl -I http://47.99.149.184:18848
curl http://47.99.149.184:8080/actuator/health
curl https://hellokitty-uat.yoursite.xin/bff/actuator/health
```

## 测试服务器业务服务托管

BFF、menu-service、admin-config-service 已部署到测试服务器，并由 supervisor 托管：

```bash
supervisorctl status hellokitty-menu
supervisorctl restart hellokitty-menu
supervisorctl status hellokitty-admin-config
supervisorctl restart hellokitty-admin-config
supervisorctl status hellokitty-bff
supervisorctl restart hellokitty-bff
supervisorctl stop hellokitty-bff
supervisorctl start hellokitty-bff
tail -f /opt/hellokitty-park/logs/menu/supervisor.log
tail -f /opt/hellokitty-park/logs/admin-config/supervisor.log
tail -f /opt/hellokitty-park/logs/bff/supervisor.log
```

Jenkins 也由 supervisor 托管，必要时手动启动：

```bash
supervisorctl status hellokitty-jenkins
supervisorctl start hellokitty-jenkins
supervisorctl stop hellokitty-jenkins
supervisorctl restart hellokitty-jenkins
tail -f /opt/hellokitty-park/logs/jenkins/supervisor.log
```

应用日志按级别分开写入文件。`LOG_PATH` 默认是 `./logs/${spring.application.name}`，测试环境按服务分别设置到 `/opt/hellokitty-park/logs/{service}`：

```bash
tail -f /opt/hellokitty-park/logs/menu/hellokitty-park-menu-service-info.log
tail -f /opt/hellokitty-park/logs/admin-config/hellokitty-park-admin-config-service-info.log
tail -f /opt/hellokitty-park/logs/bff/hellokitty-park-bff-service-info.log
tail -f /opt/hellokitty-park/logs/bff/hellokitty-park-bff-service-debug.log
tail -f /opt/hellokitty-park/logs/bff/hellokitty-park-bff-service-error.log
```

部署路径：

```text
/opt/hellokitty-park/apps/menu/hellokitty-park-menu-service.jar
/opt/hellokitty-park/apps/menu/menu.env
/opt/hellokitty-park/apps/menu/run-menu.sh
/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar
/opt/hellokitty-park/apps/admin-config/admin-config.env
/opt/hellokitty-park/apps/admin-config/run-admin-config.sh
/opt/hellokitty-park/apps/bff/hellokitty-park-bff-service.jar
/opt/hellokitty-park/apps/bff/bff.env
/opt/hellokitty-park/jenkins/jenkins.war
/opt/hellokitty-park/jenkins_home/
/etc/supervisord.d/hellokitty-menu.ini
/etc/supervisord.d/hellokitty-admin-config.ini
/etc/supervisord.d/hellokitty-bff.ini
/etc/supervisord.d/hellokitty-jenkins.ini
/etc/supervisord.d/hellokitty-ngrok.ini
/etc/nginx/conf.d/hellokitty-bff.conf
/etc/nginx/ssl/hellokitty-uat.xyz/fullchain.pem
/etc/nginx/ssl/hellokitty-uat.xyz/privkey.key
/etc/nginx/conf.d/hellokitty-bff-wrwdb.conf
/etc/nginx/ssl/hellokitty-uat.wrwdb.cn/fullchain.pem
/etc/nginx/ssl/hellokitty-uat.wrwdb.cn/privkey.key
/etc/nginx/conf.d/hellokitty-bff-yoursite.conf
/etc/nginx/ssl/hellokitty-uat.yoursite.xin/hellokitty-uat.yoursite.xin.pem
/etc/nginx/ssl/hellokitty-uat.yoursite.xin/hellokitty-uat.yoursite.xin.key
```

当前测试机 Java Runtime 是 Java 21。项目主 `pom.xml` 使用 Java 23，发布测试环境 jar 时需要临时按 Java 21 编译：

```bash
mvn -Djava.version=21 -pl hellokitty-park-menu-service,hellokitty-park-admin-config-service,hellokitty-park-bff-service -am clean test
mvn -Djava.version=21 -pl hellokitty-park-menu-service,hellokitty-park-admin-config-service,hellokitty-park-bff-service -am package -DskipTests
```

测试机当前以本机端口直连方式运行：`menu-service` 监听 `8085`，`admin-config-service` 监听 `8086`，`bff-service` 监听 `8080`。由于当前测试机 Nacos gRPC 在应用启动自注册阶段偶发 `Client not connected`，supervisor 启动参数临时关闭了三个应用的 Nacos config/discovery 自注册，BFF 通过 OpenFeign URL 直连 `127.0.0.1:8085` 和 `127.0.0.1:8086`。代码仍保留 Nacos/Feign 能力，后续升级测试机 Nacos 或 JDK 后可恢复注册。

BFF 启动脚本会先等待本机 Redis、RabbitMQ、Nacos 端口可用，再额外等待一段缓冲时间启动 Java。当前测试机内存较小，BFF JVM 已限制为 `-Xmx256m`，menu/admin-config JVM 限制为 `-Xmx192m`。

HTTPS 证书已部署到 Nginx，当前主测试域名证书包含 `hellokitty-uat.yoursite.xin` 和 `www.hellokitty-uat.yoursite.xin`，有效期到 `2026-08-19 23:59:59 GMT`。历史 `.xyz`、`.wrwdb.cn` 域名证书仍保留，但不再作为前端主入口。

Jenkins 当前监听 `127.0.0.1:8088`，通过 Nginx 的 `/jenkins/` 前缀对外暴露。首次安装密码文件位于 `/opt/hellokitty-park/jenkins_home/secrets/initialAdminPassword`。

## 测试域名说明

杭州 ECS 属于中国大陆地域，HTTP/HTTPS 通过域名访问时会受 ICP 备案策略影响。`sslip.io`、`ngrok-free.dev` 这类免费域名不能直接作为 A 记录绑定到这台 ECS 后稳定访问；实测 `http://bff.47-99-149-184.sslip.io:8080` 会被阿里云未备案域名页面拦截。

`hellokitty-uat.yoursite.xin` 已解析到 `47.99.149.184`，服务器已配置 Nginx 将 80/443 反代到 BFF `8080`，并已部署备案域名证书。前端/API 工具优先使用这个域名。

ngrok 已在测试服务器上由 supervisor 托管：

```bash
supervisorctl status hellokitty-ngrok
supervisorctl restart hellokitty-ngrok
tail -f /opt/hellokitty-park/logs/ngrok-supervisor.log
```

前端当前可直接使用：

```text
https://hellokitty-uat.yoursite.xin
http://47.99.149.184
http://47.99.149.184:8080
```

前端不要使用 `http://hellokitty-uat.wrwdb.cn`，该地址是历史域名，不再作为主入口。

Nginx 已兼容 `/bff/` 前缀，以下两个登录地址等价：

```text
POST https://hellokitty-uat.yoursite.xin/api/bff/auth/mini-program/login
POST https://hellokitty-uat.yoursite.xin/bff/api/bff/auth/mini-program/login
```

Postman 登录示例：

```http
POST https://hellokitty-uat.yoursite.xin/bff/api/bff/auth/mini-program/login
Content-Type: application/json

{"platform":"WECHAT","code":"test-code"}
```

注意 `https://hellokitty-uat.yoursite.xin/bff/api/bff/auth` 不是登录接口，直接访问会返回 `AUTH_TOKEN_MISSING`，只能说明请求到达了 BFF。
