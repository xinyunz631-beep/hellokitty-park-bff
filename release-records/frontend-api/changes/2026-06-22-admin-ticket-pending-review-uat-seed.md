# 管理端票务待审核样例数据补齐

日期：2026-06-22

## 影响范围

- 管理端票务商品列表：
  - `GET /api/admin-config/ticket/products`
- 小程序票务商品列表：
  - `GET /api/bff/tickets/products`
- 小程序票务商品详情：
  - `GET /api/bff/tickets/products/{productCode}`

## 变更内容

- 新增 Flyway 迁移 `V49__seed_admin_ticket_pending_review_products.sql`。
- UAT 会补入 3 个 `publishStatus=pendingReview` 的票务商品样例：
  - `TICKET_PENDING_NIGHT_SHOW_202606`
  - `TICKET_PENDING_FIREWORKS_FAMILY_202606`
  - `TICKET_PENDING_FASTPASS_CASTLE_202606`
- 这批样例都带真实封面、标签、SKU 规则和智游宝商品编码，便于联调“待审核可见、但不可购买”的票务展示链路。

## 前端影响

- `hkp-admin` 票务商品审核列表和详情在 UAT 不再只能看空态。
- `hkp-mp` 票务列表和详情可以直接验证 `pendingReview` 商品展示，但日历仍应返回空分页、购买入口仍应禁用。

## 接口与鉴权

- 不新增接口。
- 继续沿用现有管理端和小程序登录态鉴权。

## 发布说明

- 当前只补迁移脚本。
- 待随本次 `admin-config` 发布到 UAT 后，再补回实际查询证据。
