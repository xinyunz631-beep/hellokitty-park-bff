# 票务中心快速通商品类型

日期：2026-06-13

## 影响范围

- 后端管理平台：`/api/admin-config/ticket/products`
- 小程序票务 BFF：`/api/bff/tickets/products`
- hkp-admin：票务商品新增/编辑表单、列表筛选和详情展示

## 变更内容

- `TicketProduct.productType` 新增枚举值 `fastPass`，展示文案为“快速通”。
- `TicketProduct.categorySection` 新增分区值 `fastPass`，展示文案为“快速通”。
- `admin_ticket_product.product_type` CHECK 约束扩展为允许 `fastPass`。
- hkp-admin 票务商品表单的“商品类型”和“小程序分区”下拉新增“快速通”。
- 旧购票菜单文本中出现“快速通”或“速通”时，前端兼容转换为 `fastPass`。

## 前端影响

- 管理后台新增景区快速通商品时：
  - `productType` 传 `fastPass`。
  - `categorySection` 传 `fastPass`。
  - 其他字段继续使用现有 `TicketProductPayload`，包括商品图、价格、售卖日期、游玩日期、库存和核验规则。
- 小程序读取票务列表时可用 `productType=fastPass` 筛选快速通商品。

## 鉴权和错误码

- 管理端接口仍需要控制台 `Authorization: Bearer <accessToken>` 和 `API_ADMIN_TICKET_*` 权限。
- 小程序 BFF 票务接口仍需要小程序登录 token。
- 传入未知 `productType` 仍返回 `ADMIN_TICKET_PRODUCT_TYPE_INVALID`。

## 验证

- 本地已通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`。
- 本地已通过：`corepack yarn --ignore-engines typecheck`。
- UAT 已发布后端 admin-config：`0b33d74 feat(admin-config): 新增票务快速通类型`，外部 `/api/admin-config/status` 返回 `UP`。
- UAT 已执行 `V38__extend_admin_ticket_fast_pass.sql`，`ck_admin_ticket_product_type` 已包含 `fastPass`。
- UAT 已发布 hkp-admin：`477947b feat(admin): 新增票务快速通选项`，GitHub Actions run `27463973393` 成功，`/admin/` 返回 200。
- UAT 已新增 7 条快速通草稿商品，均已配置商品图和展示价格，`productType=fastPass`，`categorySection=fastPass`，`publishStatus=draft`：`景区快速通` 88 元、`摩天轮快速通` 58 元、`旋转木马快速通` 38 元、`海盗船快速通` 58 元、`过山车快速通` 78 元、`水上项目快速通` 68 元、`观光小火车快速通` 48 元。
- UAT 配置侧票务列表 `productType=fastPass` 返回 200 且 `total=7`，首条回读 `minPrice=4800`、`maxPrice=6800`、`publishStatus=draft`；BFF 小程序票务列表匿名访问仍返回 `401 AUTH_TOKEN_MISSING`。
