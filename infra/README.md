# Local Infrastructure

本地开发组件都在 `docker-compose.yml` 中，默认连接参数与各服务 `application.yml` 的默认值一致。

```bash
./scripts/start-local-infra.sh
./scripts/stop-local-infra.sh
```

组件默认地址：

| Component | Address | Username | Password |
| --- | --- | --- | --- |
| PostgreSQL | `127.0.0.1:5432/hellokitty_park` | `hellokitty` | `hellokitty` |
| Redis | `127.0.0.1:6379` | - | - |
| RabbitMQ | `127.0.0.1:5672` | `hellokitty` | `hellokitty` |
| RabbitMQ Management | `http://localhost:15672` | `hellokitty` | `hellokitty` |
| Nacos API | `127.0.0.1:8848` | - | - |
| Nacos Console | `http://localhost:18848` | `nacos` | `nacos` |
| XXL-JOB Admin | `http://localhost:8088/xxl-job-admin` | `admin` | `123456` |

RabbitMQ 使用 `infra/rabbitmq/Dockerfile` 构建本地镜像，已离线启用 `rabbitmq_delayed_message_exchange`，可以声明 `x-delayed-message` 交换机。
Nacos 3 本地模式即使关闭 API 鉴权也需要提供一个 Base64 token，`docker-compose.yml` 已内置仅供本地开发使用的默认值。Nacos 控制台地址为 `http://localhost:18848`，账号密码为 `nacos` / `nacos`；`./scripts/start-local-infra.sh` 会在首次启动时自动初始化这个本地管理员账号。
XXL-JOB Admin 使用独立 MySQL 容器保存调度元数据，初始化脚本在 `infra/xxl-job/mysql-init/01_xxl_job.sql`。默认已创建执行器 `HelloKitty Park Job Executor`，并初始化 `holidaySyncJobHandler`（任务参数 `2026,2027`，Cron `0 30 2 * * ?`）、`orderUnpaidTimeoutCloseJobHandler`（任务参数 `30`，Cron `0 0 1 * * ?`）和 `zhiyoubaoStatusSyncJobHandler`（任务参数 `limit=100`，Cron `0 0/5 * * * ?`）。本地执行器地址列表使用 `http://host.docker.internal:9997`，这是 Docker 容器访问宿主机 IntelliJ 进程的地址。

如果需要显式导出本地环境变量：

```bash
set -a
source infra/local.env.example
set +a
```

测试环境公网中间件连接信息放在 `infra/test.env.example`，详细说明见 `../docs/test-env-middleware.md`。

```bash
set -a
source infra/test.env.example
set +a
```

检查 RabbitMQ 延时插件：

```bash
docker exec hellokitty-park-rabbitmq rabbitmq-plugins list -e rabbitmq_delayed_message_exchange
```

手动执行节假日同步也可以绕过 XXL-JOB 后台，直接调用执行器接口：

```bash
curl -X POST 'http://localhost:8087/api/xxl-job/holiday/sync?years=2026,2027'
```

如果要从 XXL-JOB Admin 页面触发任务，`hellokitty-park-xxl-job-service` 需要用 `XXL_JOB_ENABLED=true` 启动，否则执行器不会注册到后台：

```bash
XXL_JOB_ENABLED=true XXL_JOB_ADMIN_ADDRESSES=http://127.0.0.1:8088/xxl-job-admin XXL_JOB_EXECUTOR_ADDRESS=http://host.docker.internal:9997 mvn -pl hellokitty-park-xxl-job-service -am spring-boot:run
```

如果需要删除本地数据库、Redis、RabbitMQ 数据卷：

```bash
./scripts/stop-local-infra.sh --volumes
```
