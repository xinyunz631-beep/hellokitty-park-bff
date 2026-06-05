# HelloKitty 乐园 Backend

这是一个 Spring Boot 多模块后端技术框架，面向 HelloKitty 乐园业务拆分。当前形态是 BFF 转发聚合 + 独立业务服务：BFF 不连接数据库，只负责内部接口转发、聚合、Redis 和 MQ；除 `hellokitty-park-common` 外，各业务模块都作为独立服务启动，并拥有自己的数据库、Redis、RabbitMQ 配置。

## 技术栈

- JDK: 23
- Spring Boot: 4.0.6
- Spring Cloud: 2025.1.1
- Spring Cloud Alibaba: 2025.1.0.0
- 服务注册/配置中心: Nacos
- 内部 RPC 调用: Spring Cloud OpenFeign + Nacos + LoadBalancer
- 外部 HTTP 调用: Spring RestClient
- 缓存/分布式能力: Redis + Redisson
- 消息队列: RabbitMQ
- 数据库: PostgreSQL
- ORM: MyBatis-Plus
- 任务调度: XXL-JOB 3.4.0
- 限流组件: Sentinel
- 规则引擎: Drools 10.1.0
- 接口文档: springdoc-openapi 3.0.3
- 日志链路: SLF4J MDC + `X-Trace-Id`
- API 安全: 小程序 code 登录 + JWT + Redis refreshToken + HMAC-SHA256 请求签名

## 模块命名

| 模块 | 定位 |
| --- | --- |
| `hellokitty-park-bff-service` | BFF 启动入口，只做内部接口转发聚合、Redis、MQ，不连接数据库 |
| `hellokitty-park-order-service` | 订单独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-promotion-service` | 营销/促销独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-member-service` | 会员独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-pay-service` | 支付独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-menu-service` | 菜单/导航/权限菜单独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-admin-config-service` | 后台配置独立服务，连接数据库和 Redis |
| `hellokitty-park-xxl-job-service` | XXL-JOB 独立服务，连接数据库、Redis、RabbitMQ |
| `hellokitty-park-thirdparty-service` | 三方外部系统对接服务，放供应商 HTTP Client、Controller 和配置 |
| `hellokitty-park-common` | 公共响应、异常、限流、规则引擎基础配置，以及跨服务共享 DTO/接口契约 |

## 本地基础设施

```bash
./scripts/start-local-infra.sh
./scripts/stop-local-infra.sh
```

默认端口：

- BFF: `8080`
- Order: `8081`
- Promotion: `8082`
- Member: `8083`
- Pay: `8084`
- Menu: `8085`
- Admin Config: `8086`
- XXL-JOB Service: `8087`
- Thirdparty: `8089`
- Nacos API: `8848`, 控制台 `18848`
- PostgreSQL: `5432`
- Redis: `6379`
- RabbitMQ: `5672`, 管理台 `15672`
- XXL-JOB Admin: `8088`

Nacos 控制台地址：`http://localhost:18848`。控制台账号密码为 `nacos` / `nacos`；`./scripts/start-local-infra.sh` 会在首次启动时自动初始化这个本地管理员账号。
XXL-JOB 后台地址：`http://localhost:8088/xxl-job-admin`，账号密码为 `admin` / `123456`。本地初始化时已创建执行器 `HelloKitty Park Job Executor` 和节假日任务 `holidaySyncJobHandler`。

RabbitMQ 本地镜像会启用 `rabbitmq_delayed_message_exchange` 延时消息插件，支持 `x-delayed-message` 交换机。完整本地组件说明见：[infra/README.md](infra/README.md)。

测试环境公网中间件连接信息见：[docs/test-env-middleware.md](docs/test-env-middleware.md)。本地服务要连接测试环境时先导入：

```bash
set -a
source infra/test.env.example
set +a
```

测试环境 BFF 前端入口：

```text
https://hellokitty-uat.yoursite.xin
http://47.99.149.184:8080
```

BFF 在测试服务器上由 supervisor 托管，进程名为 `hellokitty-bff`；备案 HTTPS 域名由 Nginx 配置证书并反代到 BFF `8080`。ngrok 免费域名只作为临时兜底入口。

## Git 分支约定

| 分支 | 角色 | 说明 |
| --- | --- | --- |
| `dev` | 开发分支 | 日常开发入口 |
| `uat` | 测试分支 | 联调和验收 |
| `prod` | 预发布分支 | 生产发布候选 |
| `main` | 主分支 | 稳定基线，最终归档 |

分支流转顺序：

```text
dev -> uat -> prod -> main -> dev
```

每次更新和提交都记录在根目录的 [release-records](release-records/README.md) 里：

- [上传记录](release-records/upload-log.md)
- [提交版本记录](release-records/commit-log.md)

## 本地测试域名

无需注册账号的稳定本地域名已接入 `sslip.io`，BFF 可以直接用：

```text
http://bff.127-0-0-1.sslip.io:8080
```

查看当前本机、局域网和公网 IP 对应的测试域名：

```bash
scripts/print-test-domains.sh
```

如果需要 `xxx.duckdns.org` 这种自定义免费子域名，先在 DuckDNS 创建域名并拿到 token，然后执行：

```bash
DUCKDNS_DOMAIN=hellokitty-park DUCKDNS_TOKEN=your-token scripts/update-duckdns.sh
```

详细说明见：[Local Test Domain](docs/local-test-domain.md)。

需要给别人、手机或微信回调访问本地 BFF 时，可以启动公网 HTTPS 隧道：

```bash
scripts/start-ngrok-tunnel.sh
```

当前公网测试主域名：

```text
https://hellokitty-uat.yoursite.xin
```

ngrok 免费静态域名作为临时兜底：

```text
https://probiotic-bounce-feisty.ngrok-free.dev
```

接口测试时如果遇到 ngrok 免费版浏览器提示页，可以加请求头：

```text
ngrok-skip-browser-warning: 1
```

停止 ngrok 隧道：

```bash
scripts/stop-ngrok-tunnel.sh
```

也可以使用临时隧道：

```bash
scripts/start-localhostrun-tunnel.sh
```

如果当前网络可连 Cloudflare，也可以用 Cloudflare Quick Tunnel：

```bash
scripts/start-cloudflare-tunnel.sh
```

停止隧道：

```bash
scripts/stop-localhostrun-tunnel.sh
scripts/stop-cloudflare-tunnel.sh
```

## 启动示例

```bash
mvn -pl hellokitty-park-bff-service -am spring-boot:run
mvn -pl hellokitty-park-order-service -am spring-boot:run
mvn -pl hellokitty-park-promotion-service -am spring-boot:run
mvn -pl hellokitty-park-member-service -am spring-boot:run
mvn -pl hellokitty-park-pay-service -am spring-boot:run
mvn -pl hellokitty-park-menu-service -am spring-boot:run
mvn -pl hellokitty-park-admin-config-service -am spring-boot:run
mvn -pl hellokitty-park-xxl-job-service -am spring-boot:run
mvn -pl hellokitty-park-thirdparty-service -am spring-boot:run
```

打包示例：

```bash
mvn package
```

最终 jar：

```text
hellokitty-park-bff-service/target/hellokitty-park-bff-service.jar
hellokitty-park-order-service/target/hellokitty-park-order-service.jar
hellokitty-park-promotion-service/target/hellokitty-park-promotion-service.jar
hellokitty-park-member-service/target/hellokitty-park-member-service.jar
hellokitty-park-pay-service/target/hellokitty-park-pay-service.jar
hellokitty-park-menu-service/target/hellokitty-park-menu-service.jar
hellokitty-park-admin-config-service/target/hellokitty-park-admin-config-service.jar
hellokitty-park-xxl-job-service/target/hellokitty-park-xxl-job-service.jar
hellokitty-park-thirdparty-service/target/hellokitty-park-thirdparty-service.jar
```

## BFF 小程序 API 安全

BFF 对外接口默认需要 `Authorization: Bearer <accessToken>`。本地开发时，如果没有配置微信/支付宝密钥，`MINI_PROGRAM_MOCK_ENABLED` 默认为 `true`，可以用任意 code 走通登录流程；生产环境需要关闭 mock 并配置真实小程序密钥。

完整时序图见：[BFF 小程序接口安全时序图](docs/bff-mini-program-security-sequence.md)，图片文件放在 `docs/images`，Mermaid 源文件放在 `docs/diagrams`。

小程序登录：

```bash
curl -X POST http://localhost:8080/api/bff/auth/mini-program/login \
  -H "Content-Type: application/json" \
  -d '{"platform":"WECHAT","code":"dev-code"}'
```

返回值里包含：

- `accessToken`: 访问 BFF 接口时放到 `Authorization: Bearer ...`
- `refreshToken`: accessToken 过期后调用 `/api/bff/auth/refresh` 轮换
- `signSecret`: 高风险写接口的 HMAC-SHA256 签名密钥

高风险写接口需要额外请求头：

```text
X-Timestamp: 毫秒级时间戳
X-Nonce: 随机字符串
X-Body-Sha256: 请求体 SHA-256 小写十六进制摘要
X-Signature: HMAC-SHA256 签名，Base64URL 无 padding
```

签名原文：

```text
METHOD
PATH
QUERY
TIMESTAMP
NONCE
BODY_SHA256
```

模块状态接口示例：

```bash
curl -H "Authorization: Bearer ${ACCESS_TOKEN}" http://localhost:8080/api/bff/modules
curl http://localhost:8081/api/order/status
curl http://localhost:8082/api/promotion/status
curl http://localhost:8083/api/member/status
curl http://localhost:8084/api/pay/status
curl http://localhost:8085/api/menu/status
curl -H "Authorization: Bearer ${ACCESS_TOKEN}" http://localhost:8080/api/bff/admin-config/defaults
curl http://localhost:8086/api/admin-config/defaults
curl http://localhost:8087/api/xxl-job/status
curl http://localhost:8089/api/thirdparty/order/status
```

## Pay 支付集成

`hellokitty-park-pay-service` 已接入微信支付、支付宝支付预支付和回调处理，支付流水表由 Flyway 脚本维护：

```text
hellokitty-park-pay-service/src/main/resources/db/migration/V1__create_pay_payment_record.sql
```

完整说明见：[Pay 模块支付集成说明](docs/pay-module-payment-integration.md)。

BFF 预支付入口：

```bash
curl -X POST http://localhost:8080/api/bff/pay/prepay \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"orderNo":"ORDER202604260001","channel":"WECHAT","amountCent":9900,"subject":"HelloKitty 乐园门票","userUuid":"MEMBER-UUID-001","channelOpenId":"openid-or-user-id"}'
```

主动查询支付状态：

```bash
curl -H "Authorization: Bearer ${ACCESS_TOKEN}" http://localhost:8080/api/bff/pay/payments/PAY202604261030001234567890ab
```

支付成功回调后，pay 服务会向 `hellokitty.order.exchange` 发送路由键为 `order.payment.paid` 的 MQ 消息；订单服务消费逻辑后续补。

## Promotion 促销规则引擎

`hellokitty-park-promotion-service` 后续促销能力按规则引擎命中、互斥过滤、最优折扣计算、优惠快照锁定和支付后核销拆分。

完整技术设计见：[Promotion 通用促销引擎技术设计](docs/promotion-engine-technical-design.md)。

完整时序图见：[Promotion 促销规则引擎时序图](docs/promotion-discount-sequence.md)，图片文件放在 `docs/images`，Mermaid 源文件放在 `docs/diagrams`。

## BFF 调用内部服务

BFF 不引用业务服务 jar，内部调用保留 Spring Cloud OpenFeign；Feign Client 只声明服务名和路径，由 Nacos 注册中心发现实例并通过 Spring Cloud LoadBalancer 发起 RPC 式调用。

内部服务名需要和各模块 `spring.application.name` 保持一致：

```text
hellokitty-park-order-service
hellokitty-park-promotion-service
hellokitty-park-member-service
hellokitty-park-pay-service
hellokitty-park-menu-service
hellokitty-park-admin-config-service
hellokitty-park-xxl-job-service
hellokitty-park-thirdparty-service
```

本地启动时先执行 `scripts/start-local-infra.sh` 启动 Nacos，再启动需要被调用的业务服务，最后启动 BFF：

```bash
mvn -pl hellokitty-park-bff-service -am spring-boot:run
```

## TraceId 日志

所有可启动服务都会读取请求头 `X-Trace-Id`，如果请求没有传入则自动生成，并写入响应头和日志 MDC。BFF 通过 Feign 调内部服务时会继续透传该请求头。控制台日志格式已统一包含 `traceId=...`，方便按一次请求串联排查。

```bash
curl -H "Authorization: Bearer ${ACCESS_TOKEN}" -H "X-Trace-Id: demo-trace-001" http://localhost:8080/api/bff/modules
```

## Swagger 文档

启动 BFF 后访问：

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

项目内静态 Swagger/OpenAPI 文档：

- BFF: `docs/swagger/hellokitty-park-bff-service-openapi.json`
- Promotion: `docs/swagger/hellokitty-park-promotion-service-openapi.json`
- Pay: `docs/swagger/hellokitty-park-pay-service-openapi.json`

服务启动后可以自动导出最新接口文档：

```bash
./scripts/export-swagger-docs.sh
```

## XXL-JOB

`hellokitty-park-xxl-job-service` 已接入 `XxlJobSpringExecutor`，默认不启用，避免本地未部署 admin 时影响启动。

```bash
XXL_JOB_ENABLED=true XXL_JOB_ADMIN_ADDRESSES=http://127.0.0.1:8088/xxl-job-admin XXL_JOB_EXECUTOR_ADDRESS=http://host.docker.internal:9997 mvn -pl hellokitty-park-xxl-job-service -am spring-boot:run
```

如果从 IntelliJ 启动 `XxlJobApplication`，也要在启动配置的环境变量里加：

```text
XXL_JOB_ENABLED=true
XXL_JOB_ADMIN_ADDRESSES=http://127.0.0.1:8088/xxl-job-admin
XXL_JOB_EXECUTOR_ADDRESS=http://host.docker.internal:9997
```

本地后台登录：

- 地址：`http://localhost:8088/xxl-job-admin`
- 账号：`admin`
- 密码：`123456`

执行节假日同步：进入 `任务管理`，选择 `HelloKitty Park Job Executor`，执行器地址列表应为 `http://host.docker.internal:9997`；找到 `Sync holiday calendar to promotion_holiday_calendar`，点 `执行一次`。任务参数可以填 `2026`、`2026,2027` 或 `2026-2028`。

也可以直接调用执行器接口：

```bash
curl -X POST 'http://localhost:8087/api/xxl-job/holiday/sync?years=2026,2027'
```

## 三方外部系统服务

三方对接只保留一个可启动模块：

- `hellokitty-park-thirdparty-service`：放真实外部供应商调用实现、内部 Controller、供应商配置类。深大、智游宝这类外部接口都在这里实现。
- `hellokitty-park-common`：放跨服务共享的 `ThirdPartyOrderApi` 契约和深大/智游宝 DTO，避免额外保留一个三方契约模块。

包结构规则：

```text
hellokitty-park-common
  com.example.hellokitty.thirdparty.api              # 内部共享接口契约
  com.example.hellokitty.thirdparty.dto.shenda       # 深大 DTO
  com.example.hellokitty.thirdparty.dto.zhiyoubao    # 智游宝 DTO

hellokitty-park-thirdparty-service
  com.example.hellokitty.thirdparty.controller       # 暴露给内部服务的 REST 接口
  com.example.hellokitty.thirdparty.client.shenda    # 深大外部 HTTP Client
  com.example.hellokitty.thirdparty.client.zhiyoubao # 智游宝外部 HTTP Client
  com.example.hellokitty.thirdparty.config.shenda    # 深大 Nacos 配置映射
  com.example.hellokitty.thirdparty.config.zhiyoubao # 智游宝 Nacos 配置映射

hellokitty-park-order-service
  com.example.hellokitty.order.client.ThirdPartyOrderClient        # 订单侧 Feign Client
  com.example.hellokitty.order.service.OrderThirdPartyService      # 订单侧实际调用 ThirdPartyOrderClient
  com.example.hellokitty.order.controller.OrderThirdPartyController # 订单侧暴露 /api/order/thirdparty/*
```

当前已补充深大/HS 和智游宝/票务宝对接骨架：

- 深大：`ShendaMobileApiClient`，覆盖登录、订单试算、确认下单、退货试算、确认退货。
- 智游宝：`ZhiyoubaoGatewayClient`，统一提交 `xmlMsg` / `sign`，覆盖下单发码、查询检票、取消订单、发码图片、短信/彩信、部分退票、批量退票、订单查询、检票记录、到付取消、退票状态查询。

`ThirdPartyOrderApi` 的服务端实现类是 `ThirdPartyOrderController`，Controller 显式 `implements ThirdPartyOrderApi`。`hellokitty-park-order-service` 已开启 OpenFeign，订单模块通过 `OrderThirdPartyService` 注入并调用 `ThirdPartyOrderClient`，不要直接引用供应商 Client。

订单侧内部入口统一在 `/api/order/thirdparty/*`，例如：

```bash
curl http://localhost:8081/api/order/thirdparty/status
```

外部接口真实参数不要写入源码或 `application.yml`，统一放到 Nacos 的 `hellokitty-park-thirdparty-service.yaml`。配置模板见：

- `docs/nacos/hellokitty-park-thirdparty-service.yaml`
