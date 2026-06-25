# 提交版本记录

| 时间 | 分支 | commit | 版本 | 变更摘要 | 备注 |
| --- | --- | --- | --- | --- | --- |
| 2026-05-22 | main | `1a7d0ff` | v0.1.0 | 初始项目导入 | 后续按版本继续追加 |
| 2026-05-27 | main | `9af944b` | v0.2.0 | 购票模块接口、缓存先查规范、SQL 和发布归档 | 本次购票模块交付 |
| 2026-05-28 | main | `1caac86` | v0.2.1 | 补齐 BFF CMS 接口、后台购买列表配置接口、测试库 SQL 执行和测试环境部署记录 | 修正购票模块接口缺口 |
| 2026-05-28 | main | `6253d32` | v0.2.2 | Jenkins CI 部署记录、测试环境 Jenkins 归档和中间件文档补充 | 补齐 Jenkins 部署说明 |
| 2026-05-28 | uat | `251d68a` | v0.1.1 | CRM 会员中心模块、BFF 控制器注册修复 | 对齐 UAT 分支发布 |
| 2026-05-28 | uat | `ba9b301` | v0.1.2 | CRM 路由挂到已生效的 BFF 控制器 | 修复 `/api/bff/crm/*` 映射未生效 |
| 2026-05-29 | uat | `027908e` | v0.1.3 | 补齐小程序 P0/P1 CRM 接口、SQL 和 UAT Jenkins 发布 | P1 包含商城、领券、兑换、酒店、服务工具配置接口 |
| 2026-05-30 | uat | `135785b` | v0.1.4 | 补齐 order-service 下单链路、BFF 下单编排、订单表 SQL 和接口文档 | 下单默认创建预支付，订单查询遵守 Redis -> PostgreSQL -> 回填 Redis |
| 2026-05-30 | uat | `20e662c` | v0.1.5 | 配置 order-service 独立 Flyway 历史表和 baseline | 避免测试库已有表时 order-service 启动失败 |
| 2026-06-03 | uat | `4370ca1` | v0.1.6 | 修复微信小程序登录响应解析 500 | 兼容微信 text/plain JSON 响应，微信错误码转业务错误 |
| 2026-06-03 | uat | `5c8be5e` | v0.1.7 | 关闭 BFF HttpClient wire debug | 避免微信 app secret 继续写入 DEBUG 日志 |
| 2026-06-03 | uat | `c85408f` | v0.1.8 | 强制关闭 BFF HttpClient 敏感调试日志 | 同时通过 Spring Boot logging.level 和 logback 压制 wire/header 输出 |
| 2026-06-03 | uat | `3f09c5b` | v0.1.9 | 处理小程序登录请求 Content-Type 错误 | 客户端请求体或媒体类型错误返回 400/415，不再落入通用 500 |
| 2026-06-03 | uat | `0caf9d9` | v0.1.10 | 兜底登录态签发异常 | JWT secret 空配置、Redis 登录态存储异常返回明确业务错误 |
