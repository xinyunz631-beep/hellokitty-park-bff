# 管理端当日票保存白名单修复

## 基本信息

- 日期：2026-07-14
- 分支：uat
- 发布环境：待发布
- 影响端：后端管理平台 / hkp-admin
- 变更类型：行为修复 / 无字段变更

## 问题说明

`V94__extend_admin_ticket_same_day_type.sql`、订单运行时和前端枚举已经支持
`productType=sameDay`，但 `TicketAdminRepository` 的管理端商品类型白名单遗漏了
`sameDay`。因此控制台选择“当日票”后保存商品时，会返回
`ADMIN_TICKET_PRODUCT_TYPE_INVALID / productType 不合法`。

## 涉及接口

| 方法 | Path | 修复前 | 修复后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/ticket/products` | `productType=sameDay` 筛选被拒绝 | 可按当日票类型筛选 | 无需改造 |
| POST | `/api/admin-config/ticket/products` | `productType=sameDay` 保存被拒绝 | 可保存当日票商品 | 无需改造 |
| PUT | `/api/admin-config/ticket/products/{id}` | `productType=sameDay` 保存被拒绝 | 可编辑并保存当日票商品 | 无需改造 |

## 修复内容

- 将 `sameDay` 加入 `TicketAdminRepository.PRODUCT_TYPES`，与数据库 CHECK 约束、订单运行时和 hkp-admin 枚举保持一致。
- 新增仓储回归测试，验证 `sameDay` 可通过统一类型校验并传入商品查询。
- 未放宽未知类型；其他非法 `productType` 仍返回 `ADMIN_TICKET_PRODUCT_TYPE_INVALID`。

## 发布与验收

- 需发布模块：`hellokitty-park-admin-config-service`。
- 不需要发布 hkp-admin，不涉及数据库新迁移。
- 发布后在票务中心选择“当日票”，执行“保存并提交审核”，确认保存请求不再报 `productType 不合法`，后续审核规则按现有逻辑执行。

## 验证结果

- `mvn -q -pl hellokitty-park-admin-config-service -am -Dcode.quality.skip=true -DskipTests compile`：通过。
- 隔离编译并执行 `TicketAdminRepositoryTest#upsertProductShouldAcceptSameDayAndPersistCanonicalType`：通过，确认保存链路把 `sameDay` 原样传给 Mapper 并返回同类型商品。
- 全模块测试编译仍被 `origin/uat` 既有旧测试阻断，包括已删除的深大核券类、旧 Controller 和会员 Mapper 旧签名；缩小到整个 `TicketAdminRepositoryTest` 后还有既有 `resendInstancePersistsCounterAndOperationLog` 失败，均与本次改动无关。
