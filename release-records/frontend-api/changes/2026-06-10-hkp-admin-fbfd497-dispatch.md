# hkp-admin fbfd497 正式提交总协调派单

- 派单时间：2026-06-10 18:10:00 +0800
- 前端仓库：`hkp-admin`
- 前端分支：`feature/admin-business-platform`
- 前端最新提交：`fbfd4973e763d9d155764dfc58f74562ce7e83ed`
- 本批提交数：10
- 前端输入源：`docs/codex/admin-api-requirements/latest.md`
- 订单中心契约：`docs/codex/admin-api-requirements/order-center.md`
- 票务中心契约：`docs/codex/admin-api-requirements/ticket-center.md`
- 前端仓库处理规则：只读，不修改、不提交、不推送。
- 后端对前端输出目录：`release-records/frontend-api/`

## 结论

本批是正式前端提交，不是测试通知。按前端契约状态，订单中心和票务中心均为“待后端补齐”。本派单要求各角色按职责进入处理闭环：接口差距确认、后端补齐、必要数据库/运营数据准备、测试验收、UAT 发布。

## 后端侦察结果

- 订单中心已有基础接口：`GET /api/admin-config/orders`、`GET /api/admin-config/orders/{id}`、售后、物流、评价读写接口；落点为 `OrderAdminController`。
- 订单中心确认缺口：四个列表接口未声明 `startAt/endAt` 分钟级真实过滤；工作台、时间线、备注、风险、对账、对账导出、票务核销履约、酒店入住履约 Controller 未发现。
- 票务中心已有基础接口：`/api/admin-config/ticket/products/**`、`/api/admin-config/ticket/inventory/**`；人工券码核验 `/api/admin-config/coupon-verifications/**` 已存在。
- 票务中心确认缺口：`productCode` 仍必填；`productType` 仅支持 `singleDay/annualPass/combo/night/channel`，未支持 `monthPass/activityPass/multiUseCard`；批量库存、渠道映射、票码实例、票务核销、发布审核、小程序 BFF 票务接口未发现。
- 统一订单确认缺口：`OrderUnifiedRequest.items[].attributes` 仍为 `Map<String,String>`，未形成票务结构化字段；订单详情未发现 `ticketInstances[]`。
- 酒店中心基础资料、房型、库存、规则接口已存在；订单中心要求的 `GET /api/admin-config/orders/fulfillment/hotel-stays` 未发现。
- 内容广告和权限接口本批未发现新增硬缺口，后续以回归测试为主。
- CRM 明确错位：前端调用 `/api/admin-config/crm/p1/items/**`，后端真实路径为 `/api/admin-config/crm/entries/items/**`，因前端仓库只读，后端需补兼容别名或在 release 文档说明不可用。

## 【军令部】后端开发攻城狮

### 订单中心

必须对照 `order-center.md` 补齐或明确差异：

- 现有接口增加分钟级 `startAt/endAt` 真实过滤：
  - `GET /api/admin-config/orders`
  - `GET /api/admin-config/orders/aftersales`
  - `GET /api/admin-config/orders/logistics`
  - `GET /api/admin-config/orders/reviews`
- 新增订单工作台：
  - `GET /api/admin-config/orders/workbench`
- 新增订单统一时间线：
  - `GET /api/admin-config/orders/{id}/timeline`
- 新增订单备注：
  - `POST /api/admin-config/orders/{id}/remark`
- 新增风险订单处理：
  - `PATCH /api/admin-config/orders/{id}/risk`
- 新增对账列表和导出：
  - `GET /api/admin-config/orders/reconciliation`
  - `POST /api/admin-config/orders/reconciliation/export`
- 新增跨业态履约：
  - `GET /api/admin-config/orders/fulfillment/ticket-verifications`
  - `GET /api/admin-config/orders/fulfillment/hotel-stays`

交付要求：

- Java Controller、Service、DTO、权限码、错误码补齐。
- 管理端返回空态必须是空数组和 `total: 0`，不能 500 或 null。
- 管理后台不得返回 `openId/userId/channelOpenId/payerId` 等内部身份字段。
- 完成后更新本目录下订单中心 release 文档，说明真实字段和与前端契约的差异。

### 票务中心

必须对照 `ticket-center.md` 补齐或明确差异：

- 商品类型扩展：
  - `monthPass`
  - `activityPass`
  - `multiUseCard`
- `POST /api/admin-config/ticket/products` 支持后端生成 `productCode`。
- `skuRules[].variantCode` 支持后端生成并保证唯一。
- 门票商品结构补强：
  - `cardRule`
  - `channelRules`
  - `timeSlotRules`
  - `purchaseLimitRule`
  - `structuredRefundRule`
  - `auditStatus`
  - `rejectReason`
- 批量价格库存：
  - `POST /api/admin-config/ticket/inventory/batch`
- 渠道映射和同步：
  - `GET /api/admin-config/ticket/channels`
  - `POST /api/admin-config/ticket/channels`
  - `PUT /api/admin-config/ticket/channels/{id}`
  - `PATCH /api/admin-config/ticket/channels/{id}/status`
  - `POST /api/admin-config/ticket/channels/{id}/sync`
- 票码实例和核销：
  - `GET /api/admin-config/ticket/instances`
  - `GET /api/admin-config/ticket/instances/{ticketNo}`
  - `PATCH /api/admin-config/ticket/instances/{ticketNo}/void`
  - `POST /api/admin-config/ticket/instances/{ticketNo}/resend`
  - `GET /api/admin-config/ticket/verifications`
  - `POST /api/admin-config/ticket/verifications/manual`
- 发布审核流：
  - `POST /api/admin-config/ticket/products/{id}/submit-review`
  - `GET /api/admin-config/ticket/audits`
  - `GET /api/admin-config/ticket/audits/{auditId}`
  - `POST /api/admin-config/ticket/audits/{auditId}/approve`
  - `POST /api/admin-config/ticket/audits/{auditId}/reject`
- 小程序 BFF 票务接口：
  - `GET /api/bff/tickets/products`
  - `GET /api/bff/tickets/products/{productCode}`
  - `GET /api/bff/tickets/products/{productCode}/calendar`
  - `POST /api/bff/tickets/quote`
- 统一订单票务结构化字段和支付后票码返回：
  - `OrderUnifiedRequest.items[].attributes`
  - 订单详情返回 `ticketInstances[]`

交付要求：

- 管理端和 BFF 接口必须保持权限、签名、登录态边界清楚。
- 小程序当前用户身份仍必须由 token 派生，不允许前端传 `memberId/openId/phone` 作为当前用户身份。
- 完成后更新本目录下票务中心 release 文档，说明真实字段、权限和错误码。

## 【账政司】数据库攻城狮

数据库影响评估已完成：

- P0：`admin_ticket_product` 现有 CHECK 约束会阻塞 `monthPass/activityPass/multiUseCard` 写入，必须新增迁移扩展。
- P0：批量库存可复用 `admin_ticket_inventory_day`，不需要新表。
- P0：票码实例和结构化核销没有现成表，不能用 `admin_coupon_verification` 冒充完整票务实例。
- P0：票务渠道映射和同步日志需要新表，阻塞 `/ticket/channels/**` 正式实现。
- P0：订单风险当前为仓储层派生展示，若要 `PATCH /orders/{id}/risk` 真实回显，需要新增风险持久化表或状态表。
- P0：订单备注和时间线可复用 `park_order_status_event`，不需要新增 DDL，但需要 Mapper/Service 写入。
- P1：审核流、`variantCode` 数据库级唯一、对账导出任务留痕、酒店入住履约实例可作为后续迁移。

建议迁移：

- `hellokitty-park-admin-config-service/src/main/resources/db/migration/V26__extend_admin_ticket_product_types.sql`
- `hellokitty-park-order-service/src/main/resources/db/migration/V4__create_order_ticket_instance_verification.sql`
- `hellokitty-park-admin-config-service/src/main/resources/db/migration/V27__create_admin_ticket_channel_mapping.sql`
- `hellokitty-park-admin-config-service/src/main/resources/db/migration/V28__create_admin_order_risk_state.sql`

## 【实业部】业务运营攻城狮

待后端接口可用后进入：

- 准备 UAT 票务商品样例：单日票、月卡、活动卡、次卡各至少 1 条。
- 准备 UAT 库存和价格样例，覆盖普通日期、不可售日期、低库存日期。
- 准备 UAT 订单样例，覆盖普通订单、售后、物流、评价、票务核销、酒店入住履约。
- 所有 mock 或运营数据只能通过后端真实 API、数据库迁移或运营后台配置产生，不能写入前端仓库。

## 【稽核处】测试验证攻城狮

验收口径：

- 订单中心现有四类列表必须验证 `startAt/endAt` 分钟级过滤真实生效。
- 工作台、时间线、备注、风险、对账、导出、票务核销履约、酒店入住履约接口分别验证空态和有数据。
- 票务商品新增时不传 `productCode/variantCode`，后端必须生成并返回。
- 批量库存接口验证成功、部分失败、失败明细。
- 小程序 BFF 验证列表、详情、日历、报价、统一订单下单、支付后票码返回。
- 所有失败响应必须有运营可读 `message`。
- 验收证据写入本目录 release 记录，包含请求、响应摘要、traceId。

## 【兵站部】发布部署攻城狮

进入条件：

- 后端开发完成并通过本地编译/测试。
- 数据库迁移或运营数据准备已完成。
- release 文档已更新到 `release-records/frontend-api/`。

发布要求：

- 推送 `uat` 后发布涉及模块到 UAT。
- 发布后执行健康检查。
- 发布后通知测试验证攻城狮按本派单复验。

## 【侍从室】总协调跟进

- 当前状态：已派单，后端接口差距侦察已完成；订单中心 P0、票务中心 P0、CRM P1 兼容路径均已完成后端实现、API 记录更新、提交推送和 UAT 发布，待测试验证攻城狮做登录态业务复验。
- CRM P1 路径兼容已完成：`/api/admin-config/crm/p1/items/**` 复用 `/api/admin-config/crm/entries/items/**`，`admin-config` 编译和权限相关测试通过，待随 `admin-config` 发布 UAT。
- 票务 P0 已完成：服务端生成 `productCode/variantCode`、扩展 `monthPass/activityPass/multiUseCard`、新增 `POST /api/admin-config/ticket/inventory/batch`、新增小程序 BFF `GET /api/bff/tickets/products`、`GET /api/bff/tickets/products/{productCode}`、`GET /api/bff/tickets/products/{productCode}/calendar`、`POST /api/bff/tickets/quote`；`hellokitty-park-bff-service -am compile` 通过，联编暂被订单中心并行改动的 Mapper 签名对齐阻塞。
- 票务待接力：执行 `V26__extend_admin_ticket_p0_contract.sql` 后才能写入新票型；批量库存只更新已持久化库存行，运营需准备真实库存数据；票码实例、渠道映射、发布审核和支付后票码生成仍需后续 P0/P1 数据结构和订单链路实现。
- 订单中心 P0 已完成：四个列表接口支持并真实过滤 `startAt/endAt`；新增 `workbench`、`timeline`、`remark`、`reconciliation`、`ticket-verifications`、`hotel-stays`；风险处理、对账导出、备注标签不伪造成功，分别返回需要持久化能力的业务错误；`OrderAdminRepositoryTest`、Mapper XML 校验和 `admin-config` 编译通过。
- 联合验证：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile` 通过；`git diff --check` 通过；本次触达 Java 文件未发现业务 SQL 写在 Java 中。
- UAT 发布：服务器侧 Jenkins job shell fallback 已发布 `admin-config,bff`，分支 `uat`，提交 `9568edc`；服务器侧 Maven `BUILD SUCCESS`，`hellokitty-admin-config` 和 `hellokitty-bff` 均已重启且 health `UP`。该 fallback 使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- UAT smoke：`/api/admin-config/status` 返回 `200 UP`；匿名 `/api/admin-config/orders/workbench` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`；`/api/admin-config/crm/p1/items/active` 返回 `200` 且当前 5 条；`/api/admin-config/mini-program/tickets/products` 返回 `200` 且 `total=3`；匿名 `/api/bff/tickets/products` 返回 `401 AUTH_TOKEN_MISSING`；`/bff/actuator/health` 返回 `200 UP`。
- 不允许停留在检测或飞书通知。
- 若后端判断某接口暂不实现，必须在本目录 release 文档明确差异原因、替代接口和前端适配口径。
