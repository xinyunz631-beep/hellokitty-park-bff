# 管理端商城和订单中心契约闭合

## 变更摘要

- 商城商品列表补齐 `productType/businessScope/shelfStatus/healthFlag/channel/updatedStartAt/updatedEndAt` 查询条件。
- `ProductView/ProductUpsertRequest` 补齐 `businessScope/linkedBizId/linkedBizTitle/linkedBizRuleText/memberLevelCodes/pointsPrice/shelfStatus/healthFlags/fulfillmentMethods`，草稿态允许 `mainImageUrl` 为空，发布检查继续强校验主图。
- 新增商城商品 `PATCH /api/admin-config/mall/products/{id}/operation`，支持 `submitReview/publish/offline/archive/deleteDraft`；新增分类 `PATCH /api/admin-config/mall/categories/{id}/operation`，支持 `enable/disable/archive/deleteDraft`。
- 商品发布检查项新增 `severity/actionHint`，推荐池补齐 `placement` 查询和 `sourceRefType/sourceRefId/sourceRefIds/sourceRefLabel`，赠品规则补齐 `couponTemplateIds/issuedCount/lockedCount/remainingCount/unavailableReason`。
- 配送选项 `GET /api/admin-config/mall/delivery/options` 返回 `providerCode/providerName/billingRuleText/regionRuleText/enabled`。
- 订单备注 `POST /api/admin-config/orders/{id}/remark` 持久化 `admin_order_remark` 历史记录，支持 `visibility/tags/operator`。
- 订单中心新增 `cancel/manual-refund/coupons/payment-events` 四个详情操作或追溯接口。
- 新增数据库迁移 `V56__complete_admin_mall_order_contracts.sql`，补齐商城字段、推荐/赠品字段和订单备注历史表。

## 前端影响

- hkp-admin 商城中心可以直接提交和回显本轮新增字段，不需要继续在前端缓存或隐藏。
- 商品发布前端可先调用 `publish-check` 展示阻断项；也可直接调用 `operation=publish`，后端会在不满足条件时返回发布检查失败。
- 前端提交 `physical/pointsExchange/ticketLinked/hotelLinked/memberBenefit` 商品类型时，后端兼容映射到当前存储枚举；返回仍按后端标准枚举输出。
- 订单详情页可以展示后台备注历史、备注标签、实选券追溯和支付/退款事件；已支付订单取消仍应引导到售后退款，不要调用后台取消硬关单。
- 人工退款接口只创建待审核售后记录，不代表支付网关已退款成功；前端应按售后审核状态展示。

## 验证

- 本地执行 `git diff --check`、`git diff --cached --check` 通过。
- 本地执行 `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile` 通过。
- touched Java SQL 泄漏扫描通过；新增 SQL 均在 MyBatis XML 或 Flyway 迁移脚本内。
- 已提交并推送 `2f5bfa3` 到 `uat`。
- Jenkins API 因本地缺少 `JENKINS_USER/JENKINS_PASSWORD` 或 credentials file 未触发。
- 已尝试服务器侧 Jenkins job shell fallback 发布 `admin-config`，但 SSH 会话返回 `Connection closed by 47.99.149.184 port 22`，未生成 Jenkins Web build 记录，发布结果不能确认。
- 发布尝试后，直连 `http://47.99.149.184:8086/api/admin-config/status` 返回 `200 success=true`、`data.status=UP`，traceId=`d4c78b11cac64fceb37fe5b6d26ffed1`。
- 直连受保护新路径可返回鉴权保护：`GET :8086/api/admin-config/mall/products?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`ecc6c15f34c04ed6bb0b649bcf6e69c2`；`GET :8086/api/admin-config/orders/SMOKE/payment-events` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，traceId=`727840cc2f004193a4556d1ceffb43ed`。
- 当前仍未完成 UAT 全量发布验收：SSH 无 banner 或超时，`pg_isready -h 47.99.149.184 -p 5432` 无响应，`/actuator/health`、HTTPS 域名和 DB 依赖公开读接口超时。需待 UAT SSH/DB 恢复后确认 Jenkins/fallback 是否已完成，并补做运行时字段回读。
- 2026-06-25 发布补执行 UAT 数据库迁移 `V56__complete_admin_mall_order_contracts.sql`，单事务成功，商城商品就绪 `103` 行、推荐位就绪 `1` 行、赠品规则就绪 `1` 行。UAT `GET /api/admin-config/mini-program/mall/products?page=1&size=1` 返回 `200 success=true`、`total=102`，`traceId=517c6c27269846bc87b12a5f97688395`；`GET /api/admin-config/mini-program/mall/recommendations?page=1&size=1` 返回 `200 success=true`、`total=1`，`traceId=e2a5d87b737844daae833d8044d97461`；`GET /api/admin-config/mini-program/mall/gifts?page=1&size=1` 返回 `200 success=true`、`total=1`，`traceId=9f5945ebd2e74cbb88f8980588e5e743`；匿名 `GET /api/bff/mall/home` 返回预期 `401 AUTH_TOKEN_MISSING`，`traceId=e8becb5eb62244e090ea5ba74bbb1a87`。
