# 管理端票务智游宝编码必填范围收口

日期：2026-06-25

影响端：后端管理平台、hkp-admin

## 背景

hkp-admin 票务商品配置中，`skuRules[].zhiyoubaoGoodsCode` 是普通智游宝门票出票需要的真实商品编码。年卡走本地年卡资产履约，快速通走本地快速通票码履约，不调用智游宝发码，因此后台提交审核和发布检查不应要求这两类商品填写智游宝商品编码。

## 接口影响

- 涉及接口：
  - `PUT /api/admin-config/ticket/products/{id}`
  - `POST /api/admin-config/ticket/products/{id}/submit-review`
  - `PATCH /api/admin-config/ticket/products/{id}/status`
  - `GET /api/admin-config/ticket/audits/{auditId}`
- `skuRules[].zhiyoubaoGoodsCode` 仅在商品按普通 `TICKET_VOUCHER` 智游宝门票履约时必填。
- `productType=annualPass` 或 `categorySection=annualPass/annualCard` 的年卡商品不要求填写 `zhiyoubaoGoodsCode`。
- `productType=fastPass` 或 `categorySection=fastPass` 的快速通商品不要求填写 `zhiyoubaoGoodsCode`。
- 审核详情 `checks[]` 中 `code=zhiyoubao` 对年卡和快速通返回通过，`message=当前履约类型无需智游宝商品编码`。
- 普通门票仍保留原校验；提交审核或发布时缺编码继续返回 `ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`。

## 前端处理建议

- 年卡和快速通表单不要把“智游宝商品编码”作为必填项。
- 普通门票仍需要在票种规则里维护 `zhiyoubaoGoodsCode`，否则小程序支付后普通票无法调用智游宝出票。

## 验证

- 本地 `TicketAdminRepositoryTest` 覆盖普通门票缺编码拒绝、年卡缺编码放行、快速通缺编码放行、年卡审核检查项通过。
