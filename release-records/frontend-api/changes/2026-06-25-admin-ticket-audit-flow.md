# 管理端票务真实审核流接口

## 背景

hkp-admin 票务发布审核页已能用 `PATCH /api/admin-config/ticket/products/{id}/status` 临时推进提交审核、确认发布、退回修改和下线，但前端接口要求文档仍明确要求后端补独立审核流路径，用于审计、驳回原因、审批权限和后续渠道同步。

## 接口变化

| 能力 | 接口 | 说明 |
| --- | --- | --- |
| 提交审核 | `POST /api/admin-config/ticket/products/{id}/submit-review` | 将商品推进到 `pendingReview`，追加 `auditRecords` |
| 审核队列 | `GET /api/admin-config/ticket/audits` | 支持 `keyword/auditStatus/page/size`，返回 `PageResult<TicketProductAuditView>` |
| 审核详情 | `GET /api/admin-config/ticket/audits/{auditId}` | `auditId` 兼容队列返回值和 `productCode` |
| 审核通过 | `POST /api/admin-config/ticket/audits/{auditId}/approve` | 仅 `pendingReview` 商品可通过，通过后进入 `published` |
| 审核驳回 | `POST /api/admin-config/ticket/audits/{auditId}/reject` | 仅 `pendingReview` 商品可驳回，驳回后回到 `draft` |

`TicketProductAuditView.checks[]` 现在返回基础信息、票种规则、售卖渠道、实名核验、智游宝商品编码和价格库存检查项。原有 `PATCH /products/{id}/status` 继续兼容，并同步写入 `auditRecords`。

## 前端影响

- 现有 hkp-admin 不需要立即改调用，旧状态接口仍可用。
- 后续发布审核页可切到 `/ticket/audits/**`，不再用商品列表自行拼审核队列。
- 缺智游宝商品编码时，提交审核和审核通过仍会返回 `ADMIN_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`。

## 验证

- 待本次提交编译、推送并发布 UAT 后补充 health、匿名 401 和 OpenAPI 路由证据。
