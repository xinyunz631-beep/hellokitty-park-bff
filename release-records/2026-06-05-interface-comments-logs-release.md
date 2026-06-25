# 2026-06-05 接口注释、入口日志和调用链路图发布记录

## 发布范围

- 补齐 BFF、会员、菜单、订单、支付、促销、三方、管理配置、XXL-JOB 等 Controller 的接口注释。
- 补齐接口入口日志，便于 UAT 联调排障。
- 输出当前系统接口调用链路 Mermaid 源码和 PNG 图片。
- 整理给前端小程序的接口变动说明。

## 前端影响

小程序接口契约不变：

- 接口 URL 不变。
- 请求字段不变。
- 响应字段不变。
- 鉴权方式不变。
- 支付拉起、支付查询、下单、会员、优惠等调用流程不变。

前端小程序无需调整调用代码。

## 记录文件

- `release-records/uploads/2026-06-05-interface-comments-logs/mini-program-api-change-summary.md`
- `docs/diagrams/current-system-interface-call-chain.md`
- `docs/diagrams/current-system-interface-call-chain/`

## 验证

- `git diff --check`
- `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-member-service,hellokitty-park-menu-service,hellokitty-park-order-service,hellokitty-park-pay-service,hellokitty-park-promotion-service,hellokitty-park-thirdparty-service,hellokitty-park-xxl-job-service -am compile`
- Mermaid 时序图已导出为 PNG 图片。
