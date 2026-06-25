# 上传记录

| 时间 | 分支 | 目录 | 上传内容 | 备注 |
| --- | --- | --- | --- | --- |
| 2026-05-22 | main | `release-records/uploads/` | 初始发布记录目录 | 以后每次更新追加一行 |
| 2026-05-27 | main | `release-records/uploads/2026-05-27-purchase-module/` | 购票模块 SQL、接口说明和发布归档 | 统一追加购票模块记录 |
| 2026-05-27 | main | `release-records/uploads/2026-05-27-purchase-module/purchase-module-api.md` | 补充 BFF CMS 和后台购票配置接口说明 | 修正接口文档缺口 |
| 2026-05-28 | main | `release-records/uploads/2026-05-28-jenkins-ci/` | Jenkins CI 部署记录和归档说明 | 继续追加测试环境 Jenkins 记录 |
| 2026-05-28 | uat | `release-records/uploads/2026-05-28-jenkins-ci/` | Jenkins CI 部署记录和归档说明 | 继续追加测试环境 Jenkins 记录 |
| 2026-05-28 | uat | `release-records/uploads/2026-05-28-crm-module/` | CRM 会员中心 SQL、接口说明和发布归档 | 新增会员等级、权益、资料和地址接口 |
| 2026-05-29 | uat | `release-records/uploads/2026-05-29-mini-program-p0-p1/` | 小程序 P0/P1 接口记录、CRM P0/P1 扩展 SQL | 剔除分销模块，补会员码、老会员绑定、地址写接口、商城/领券/兑换/酒店配置接口 |
| 2026-05-30 | uat | `release-records/uploads/2026-05-30-order-checkout/` | 订单下单链路 SQL、接口说明和发布归档 | 补 BFF 下单编排、order-service 落单、订单列表和详情 |
| 2026-06-03 | uat | `release-records/uploads/2026-06-03-wechat-login-fix/` | 微信小程序登录 500 修复归档 | 兼容微信 text/plain JSON 响应，关闭 HttpClient wire debug，本次无 SQL |
| 2026-06-05 | uat | `release-records/uploads/2026-06-05-interface-comments-logs/` | 小程序接口变动说明 | 本次接口契约不变，补齐 OpenAPI 注释、入口日志和调用链路图 |
| 2026-06-06 | uat | `ops/alerting/` | 飞书发布、服务、服务器和 ERROR 日志告警 | UAT 已启用每分钟监控并完成消息卡片验收 |
| 2026-06-20 | uat | `release-records/2026-06-20-admin-member-hotel-filter-uat.md` | admin-config/promotion UAT 发布和小程序版本上传记录 | 后端发布至 `c937798`，小程序上传 `c9257ea` 版本 `0.3.1` |
