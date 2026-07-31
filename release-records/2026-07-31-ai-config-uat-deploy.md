# AI 智能配置 新 UAT 发布记录（2026-07-31）

## 环境

- 新 UAT 服务器：`ubuntu@111.229.234.62`（ supervisor 管理，OpenJDK 21.0.11 ）
- 域名：`https://hellokitty-uat.yoursite.xin`
- 控制台入口：`https://hellokitty-uat.yoursite.xin/admin/`，新页面路径 `/system/ai-config`

## 发布内容

| 模块 | 仓库 | 分支 | 提交 | 说明 |
| --- | --- | --- | --- | --- |
| hellokitty-park-admin-config-service | HelloKitty乐园后端项目 | uat | `07b43c89` | 新增 `/api/admin-config/ai/**` 调价草稿接口、Kimi(Moonshot) 客户端、Flyway `V113__create_admin_ai_config_draft.sql` |
| hkp-admin | hkp-admin | uat | `54b9afc` | 新增页面 `/system/ai-config`，构建 base `/admin/` |

## 部署落点

- 后端 jar：`/opt/hellokitty-park/apps/admin-config/hellokitty-park-admin-config-service.jar`（旧 jar 已备份 `*.jar.bak.20260731175225`，env 备份 `admin-config.env.bak.20260731175225`）
- 运行配置：`admin-config.env` 追加 `HELLOKITTY_ADMIN_AI_KIMI_ENABLED=true` 与 `HELLOKITTY_ADMIN_AI_KIMI_API_KEY`（KIMI_API_KEY 已配置，值仅存服务器 env 文件，未入仓库）；模型默认 `kimi-k2-0905-preview`、base-url 默认 `https://api.moonshot.cn` 未覆盖
- 前端静态：`/opt/hellokitty-park/static/hkp-admin/releases/15`，`current` 软链已切换（上一版本 `releases/14` 可回滚）
- 进程管理：`supervisorctl restart hellokitty-admin-config`；日志 `/opt/log/admin-config/supervisor.log`

## 构建说明

- 服务器为 Java 21，仓库 pom 目标 23，按旧 UAT 惯例使用 `mvn -pl hellokitty-park-admin-config-service -am clean package -DskipTests -Djava.version=21`；首次未加 `clean` 导致 common 模块残留 23 字节码（`UnsupportedClassVersionError 67.0`），clean 重建后恢复，已验证 jar 内类文件版本 65（Java 21）
- 前端 Node 22.22.3 + yarn 1.22.22（corepack），`yarn install --frozen-lockfile` + `yarn build`

## 验证证据

- 服务启动：`Started AdminConfigApplication in 19.826 seconds`，Tomcat 8086，Nacos 注册完成
- 接口存在性：未登录 `POST /api/admin-config/ai/config-drafts` 与 `GET` 均返回 **401**（`ADMIN_AUTH_TOKEN_MISSING`），非 404；actuator 同样被鉴权拦截返回 401
- Flyway：`flyway_schema_history_admin_config` 存在 `version=113 / create admin ai config draft / success=t`；表 `admin_ai_config_draft` 已创建（空表，符合预期）
- 权限种子：`admin_access_permission` 新增 `AI_CONFIG`(MENU `/system/ai-config`)、`AI_CONFIG_APPLY`(BUTTON)、`API_ADMIN_AI_CONFIG_READ`(GET)、`API_ADMIN_AI_CONFIG`(POST) 共 4 行 ENABLED；`admin_access_role_permission` 已授予 `SUPER_ADMIN` 4 行
- 前端：`/admin/` 200，新 chunk `/admin/p__system__ai-config.21ebde73.async.js` 200（23,140B，内含 `config-drafts` 调用），`umi.64efa29d.js` 200，index.html 为新构建产物

## 遗留事项

- AI 解析/应用的完整链路（创建草稿→Kimi 解析→人工确认应用）需管理员登录控制台验证，本次发布未做真实 Kimi 调用
- 如需回滚：后端恢复备份 jar 并 `supervisorctl restart hellokitty-admin-config`；前端 `current` 软链指回 `releases/14`
