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
- UAT 待发布后验证：`/api/admin-config/ticket/products` 可保存 `productType=fastPass`；hkp-admin 下拉显示“快速通”。
