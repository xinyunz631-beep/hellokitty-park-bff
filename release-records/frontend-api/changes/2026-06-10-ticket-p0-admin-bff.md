# 票务中心 P0 管理端和 BFF 接口补齐

日期：2026-06-10

## 变更

- `POST /api/admin-config/ticket/products` 支持不传 `productCode`，后端生成唯一商品编码。
- `PUT /api/admin-config/ticket/products/{id}` 支持请求体不传 `productCode`，后端沿用 path 对应商品编码。
- `skuRules[].variantCode` 支持不传，后端生成本商品内唯一票种编码；显式重复返回业务错误。
- `productType` 新增支持 `monthPass`、`activityPass`、`multiUseCard`，并新增 Flyway 迁移更新数据库 CHECK 约束。
- 新增 `POST /api/admin-config/ticket/inventory/batch`，只更新已存在库存日历记录，返回 `updatedCount/skippedCount/failedItems[]`。
- 新增小程序 BFF 票务只读和报价接口：`GET /api/bff/tickets/products`、`GET /api/bff/tickets/products/{productCode}`、`GET /api/bff/tickets/products/{productCode}/calendar`、`POST /api/bff/tickets/quote`。

## 前端影响

- 管理端新增票务商品时不需要再生成 `productCode`；票种行不需要前端生成 `variantCode`。
- 批量库存接口不会对不存在的库存行假成功；前端需读取 `skippedCount` 和 `failedItems[]` 展示部分失败。
- 小程序票务接口从 BFF 读取已发布且 `channels` 包含 `miniProgram` 的真实商品和库存数据；报价不 mock 优惠、不创建订单、不锁库存。

## 鉴权

- 管理端接口必须携带控制台 `Authorization: Bearer <accessToken>`，批量库存需要 `API_ADMIN_TICKET_INVENTORY_BATCH_UPDATE`。
- 小程序 `GET /api/bff/tickets/**` 为登录接口，携带 `Authorization`，GET 不需要签名。
- `POST /api/bff/tickets/quote` 为登录+签名接口，必须携带 `Authorization`、`X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。
- 当前用户身份仍由 BFF token 解析，票务报价请求不接受 `memberId/openId/phone` 作为当前用户身份字段。

## 数据库

- 新增 `V26__extend_admin_ticket_p0_contract.sql`：
  - 扩展 `admin_ticket_product.product_type` CHECK 约束。
  - 新增批量库存 API 权限 `API_ADMIN_TICKET_INVENTORY_BATCH_UPDATE` 并授权 `SUPER_ADMIN`。

## 验证

- 本地通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-bff-service -am compile`。
- 本地 SQL 泄漏扫描通过：票务 repository/mapper/controller/BFF controller 未出现 Java 业务 SQL。
- 本地联编通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，提交 `9568edc`，模块 `admin-config,bff`。该路径使用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web build 记录。
- 服务器侧构建：`hellokitty-park-admin-config-service` 和 `hellokitty-park-bff-service` Maven `BUILD SUCCESS`。
- UAT 健康检查：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 OK`、`status=UP`，traceId=`30a4c46d6ad54124b628690906a5d73a`。
- UAT BFF 鉴权边界：匿名 `GET /api/bff/tickets/products` 返回 `401 AUTH_TOKEN_MISSING`，traceId=`0167940512c646a98416b0729eff4a9e`。
- UAT 管理端内部票务商品链路：`GET /api/admin-config/mini-program/tickets/products` 返回 `200 OK`、`total=3`，traceId=`7c53c337ec1d4a54b84a23b460d0dc15`。
