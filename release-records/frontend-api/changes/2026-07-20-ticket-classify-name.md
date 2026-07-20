# 票务商品 classifyName 分类名称事实源

## 基本信息

- 日期：2026-07-20
- 影响端：小程序、hkp-mp、后端管理平台、hkp-admin
- 变更类型：响应字段新增 / 请求字段新增 / 数据库迁移 / 语义纠偏
- 来源契约：`hkp-admin@c3e721f` `docs/codex`（明确门票分类名称接口契约）

## 变更摘要

前端要求 Tab 文案必须来自持久化分类名称，禁止 BFF/order 按 `categorySection/productType` 枚举映射「门票/套餐/年卡/快速通」。

本轮交付：

1. `admin_ticket_product.classify_name`（V110）持久化分类名称；暑期四套票回填为「暑期套餐」，其余按分区一次性种子。
2. 管理端商品读写新增必填 `classifyName`；发布前缺名称返回 `ADMIN_TICKET_CLASSIFY_NAME_MISSING`。
3. `GET /api/bff/tickets/products` 与详情每个商品返回非空 `classifyName`；兼容期 `displaySection.title` 直接复制 `classifyName`，不再用枚举中文。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET/POST/PUT | `/api/admin-config/ticket/products**` | 请求/响应新增 `classifyName`（必填） |
| GET | `/api/bff/tickets/products`、`/api/bff/tickets/products/{productCode}` | 响应新增非空 `classifyName`；`displaySection.title === classifyName` |

## 前端动作

- 小程序 Tab 文案只读 `classifyName`；可继续用 `displaySection.key/sortOrder/badge` 做分组与排序。
- 管理端商品表单需提交并可编辑 `classifyName`。

## 发布与验证

- 需发布：`admin-config`（V110）、`order`、`bff`
- 定向：`TicketProductDisplaySectionTest`、admin/order 编译
