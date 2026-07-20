# 2026-07-20 门票商品展示排序

## 背景

hkp-admin `a223be6`（`docs/codex/admin-api-requirements/ticket-center.md`）要求补齐门票商品 `sortOrder` 与批量排序接口，使管理端拖拽/手动序号可持久化，并让小程序票务列表直接复用同一编排顺序。

## 影响接口

| 方法 | 路径 | 鉴权 | 说明 |
| --- | --- | --- | --- |
| GET/POST/PUT | `/api/admin-config/ticket/products**` | 管理端网关/控制台权限 | `TicketProductView` 新增 `sortOrder`（从 1 开始）；默认列表顺序改为 `sortOrder ASC, updatedAt DESC, id ASC` |
| POST | `/api/admin-config/ticket/products/sort` | 管理端网关/控制台权限 | 新增；请求 `{ orderedIds }`，响应 `{ updatedCount, orderedIds }` |
| GET | `/api/bff/tickets/products` | 登录 | 路径与响应结构兼容；可见商品按同一 `sortOrder` 稳定排序，小程序无需改字段或发版 |

## 字段与错误码

- `sortOrder: integer`，从 1 开始；列表、详情、创建/编辑响应均返回
- `orderedIds` 必须传全部未删除商品数据库 ID，禁止分页局部覆盖
- `ADMIN_TICKET_PRODUCT_SORT_IDS_REQUIRED`：`orderedIds` 为空
- `ADMIN_TICKET_PRODUCT_SORT_IDS_DUPLICATED`：存在重复 ID
- `ADMIN_TICKET_PRODUCT_SORT_SCOPE_MISMATCH`：ID 缺失、未知或不完整
- 排序属于展示编排元数据，允许调整已发布商品，不触发 `TICKET_PRODUCT_PUBLISHED_LOCKED`

## 前端影响

- hkp-admin：拖拽柄与手动序号可调用真实排序接口；刷新后顺序保持
- hkp-mp：无需改造；列表顺序随后台编排变化

## 数据

- Flyway `V108__add_admin_ticket_product_sort_order.sql`：新增 `admin_ticket_product.sort_order`，按原 `updated_at DESC, id DESC` 回填连续序号

## 验证

- admin-config 定向：`TicketAdminRepositoryTest` 排序校验、`TicketAdminMapperXmlTest` 排序 SQL
- 本地编译 `admin-config,order`
- 发布后建议复验：拖拽首尾互换、手动输入序号、已发布商品排序、刷新保持、小程序列表顺序一致
