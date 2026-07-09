# Third-Party Vendor Specs

This directory stores original vendor integration documents copied from WeChat files, so backend agents can reference stable project-local paths instead of temporary chat attachment paths.

## Files

| Local file | Original name | Vendor | Purpose |
| --- | --- | --- | --- |
| `shenda-basic-data-api-v1.0.doc` | 深大基础数据接口文档V1.0.doc | Shenda | Basic data API reference |
| `shenda-retail-bill-upload-api-v1.0.doc` | 深大零售单据上报接口对接V1.0.doc | Shenda | Retail bill upload API reference |
| `shenda-system-api-v1.6.docx` | 深大系统接口V1.6.docx | Shenda | Shenda system API reference |
| `zhiyoubao-api-guide.pdf` | 智游宝接口指南.pdf | Zhiyoubao | Zhiyoubao ticket/order gateway reference |

## Current Business Boundary

- Ticket orders, ticket QR/code generation, ticket usage callbacks, ticket cancellation, and ticket refund/return flows use Zhiyoubao only.
- Ticket flows must not call Shenda APIs.
- Shenda remains the reference/vendor boundary for mall, hotel, and CRM coupon finalization flows.
- Zhiyoubao callbacks are the source of truth for local ticket usage status; store raw callback evidence and update local order fulfillment idempotently.

## Related Project Docs

- `docs/diagrams/shenda-zhiyoubao-order-flow/`
- `docs/nacos/hellokitty-park-thirdparty-service.yaml`
- `release-records/frontend-api/mini-program-api.md`
- `release-records/frontend-api/admin-platform-api.md`
