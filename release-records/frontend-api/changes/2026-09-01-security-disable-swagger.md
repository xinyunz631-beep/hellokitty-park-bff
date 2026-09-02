# [安全] 生产关闭全部服务 Swagger/OpenAPI 文档

## 背景

安吉县委网信办/公安局/数据局《网络安全隐患通报》（AJWX20260389，2026-08-31）：
`https://ty.hellokittypark.cn/swagger-ui/index.html` 与 `/v3/api-docs` 存在 Swagger
接口信息泄露（高危），要求 2026-09-07 12:00 前完成整改并反馈报告。

## 处置（两层）

1. **入口层（已生效，无需发版）**：生产入口机（124.221.160.99）与 UAT 机
   （111.229.234.62）nginx 新增 `snippets/hkp-block-swagger.conf`，对全部公网
   server 块（80/443 默认、ty.hellokittypark.cn）按路径返回 404：`/v3/api-docs*`、
   `/swagger-ui/*`、`/swagger-resources`、`/doc.html`，以及 `/bff/`、`/pay/`、
   `/api/thirdparty/`、`/api/admin-config/`、`/api/system/`、`/api/content/`
   转发前缀下的同类路径。业务路径回归正常（actuator/admin/静态资源不受影响）。
   原 nginx 配置备份：入口机 `/tmp/nginx-confd-backup-20260901`，UAT 机
   `/tmp/nginx-default-backup-20260901`。
2. **服务层（本提交，随下次发布生效）**：9 个服务的 `application.yml` 统一
   `springdoc.api-docs.enabled=false` + `springdoc.swagger-ui.enabled=false`，
   与入口层形成双重防护。

## 影响接口

- `GET /v3/api-docs`、`/v3/api-docs.yaml`、`/v3/api-docs/*`
- `GET /swagger-ui/**`、`/swagger-resources`、`/doc.html`
- 生产/UAT 全部域名与公网 IP；内部开发环境如需文档走本地端口直连

## 验证

- 整改后外网复测：ty 域名、UAT 域名、两台公网 IP 的上述路径全部 `404`
- 业务回归：`/actuator/health` 200、`/admin/` 200、`/ng/` 静态与登录接口正常
