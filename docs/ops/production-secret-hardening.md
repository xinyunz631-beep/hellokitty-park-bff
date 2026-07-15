# HelloKitty 生产密钥加固说明

更新时间：2026-07-09  
适用环境：PROD

> 明文凭证不在本文件存放。生产连接账号与密码见本机敏感文件 `docs/ops/production-middleware-access.local.md`（已 gitignore）。

## 背景

`hellokitty-park-common` 中的 `ProductionSecretValidator` 会在服务启动时拒绝以下默认值：

| 检查项 | 拒绝条件 |
| --- | --- |
| PostgreSQL | `spring.datasource.password = hellokitty` |
| RabbitMQ | `spring.rabbitmq.password = hellokitty` |
| BFF JWT | `hellokitty.security.jwt.secret` 含默认占位符 |
| Admin JWT | `hellokitty.admin.security.jwt.secret` 含默认占位符 |

开关：`hellokitty.security.enforce-secrets`（环境变量 `HELLKITTY_ENFORCE_SECRETS`，默认 `true`）。

## 轮换批次

### 批次 A：中间件密码轮换（2026-06-24）

- 批次号：`20260624140846`
- 范围：PostgreSQL / Redis / RabbitMQ / Nacos / XXL-Job MySQL
- 备份目录（入口机与两台业务机）：`/root/hkp-prod-security-hardening-20260624140846`
- 验证记录：见 `docs/ops/production-middleware-access.local.md` 文末「验证结论」

中间件容器侧已完成强密码，**不再接受**默认口令 `hellokitty`（RabbitMQ 已验证拒绝）。

### 批次 B：业务机 env 补齐与校验恢复（2026-07-09）

- 批次号：`20260709150500`
- 问题：2026-07-09 安全加固一期发布后，部分服务 `*.env` 缺少 `RABBITMQ_PASSWORD`，启动脚本回退到 `application.yml` 默认值 `hellokitty`；为抢通发布临时设置了 `HELLKITTY_ENFORCE_SECRETS=false`。
- 处理：
  1. `thirdparty.env` 从同机 `member.env` 同步 `RABBITMQ_*` 四项
  2. 全部服务 `*.env` 设置 `HELLKITTY_ENFORCE_SECRETS=true`
  3. 移除 `run-thirdparty.sh` 中 `--hellokitty.security.enforce-secrets=false` 临时参数
  4. 滚动重启 Java 服务并验证 `/actuator/health`
- 备份目录：`/root/hkp-prod-security-hardening-20260709150500`（两台业务机各一份）

## 业务机 env 必备项

各服务 `run-*.sh` 会 `source` 对应 `*.env`。以下变量若缺失，Spring 可能回退到 `application.yml` 中的 `hellokitty` 默认值并触发校验失败：

| 变量 | 典型使用服务 |
| --- | --- |
| `POSTGRES_PASSWORD` | 使用 JDBC 的服务 |
| `RABBITMQ_PASSWORD` | 使用 MQ 的服务（含 `thirdparty`） |
| `REDIS_PASSWORD` | 使用 Redis 的服务 |
| `BFF_JWT_SECRET` | `bff` |
| `ADMIN_CONSOLE_JWT_SECRET` | `admin-config`；BFF 未单独配置核销密钥时兼容回退使用 |
| `VERIFIER_JWT_SECRET` | `bff` 核销登录 Token 签发和验签，建议与管理后台密钥分离 |
| `HELLKITTY_ENFORCE_SECRETS` | 全部（生产应为 `true`） |

## 运维操作要点

1. **禁止**在生产长期保留 `HELLKITTY_ENFORCE_SECRETS=false` 或启动参数 `--hellokitty.security.enforce-secrets=false`。
2. 轮换中间件密码时，顺序：备份 → 改容器/中间件 → 同步两台业务机全部相关 `*.env` → 滚动重启 → 外部探针。
3. 本地排障先执行 `hkp-prod-middleware-tunnel start`，凭证只从 `production-middleware-access.local.md` 读取。
4. 发布失败若报 `Refusing to start with default secrets`，优先检查对应服务 `*.env` 是否缺项，而不是关闭校验。

## 关联代码

- 校验器：`hellokitty-park-common/.../ProductionSecretValidator.java`
- Nacos 默认：`docs/nacos/feign-resilience-defaults.yaml` 中 `hellokitty.security.enforce-secrets`
