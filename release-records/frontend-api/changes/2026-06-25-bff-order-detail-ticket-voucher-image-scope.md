# 2026-06-25 小程序订单详情二维码图片校验范围收口

## 基本信息

- 日期：2026-06-25
- 分支：`uat`、`prod`
- 提交：见本次 git 提交
- 发布环境：待发布 `order`
- 影响端：小程序、hkp-mp
- 变更类型：行为修复 / 错误码范围收口 / 无新增路径

## 变更摘要

订单详情只对普通智游宝门票强制校验门票二维码图片；年卡和快速通不再因 `codeImage/qrImage/qrCodeUrl` 为空返回 `ORDER_TICKET_CODE_IMAGE_UNAVAILABLE`。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}` | 年卡 `ANNUAL_CARD_ASSET` 或快速通 `LOCAL_FAST_PASS_VOUCHER` 在 `WAIT_USE/PART_USED/USED/FULFILLED` 状态下可能被当作普通门票要求二维码图片，缺图返回 `ORDER_TICKET_CODE_IMAGE_UNAVAILABLE` | 年卡跳过 `ticketVouchers[]` 二维码校验并继续通过 `annualCards[]` 返回；快速通保留本地票码字段但不强制要求 `codeImage` | 年卡详情读取 `annualCards[]`；快速通不要把 `ticketVouchers[].codeImage` 为空当接口失败 |
| GET | `/api/bff/orders/{orderNo}/detail` | 同上 | 同上 | 同上 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无；该 GET 接口仍为登录态接口，不需要 BFF 签名 Header

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：`ORDER_TICKET_CODE_IMAGE_UNAVAILABLE` 仅用于普通门票应展示二维码但三方仍未返回可用图片的场景；年卡和快速通不再触发该错误
- 数据行为：
  - 普通智游宝门票仍会在详情页缺图时查询智游宝二维码，查询后仍无图才返回 `ORDER_TICKET_CODE_IMAGE_UNAVAILABLE`。
  - 年卡履约 `ANNUAL_CARD_ASSET` 不进入 `ticketVouchers[]` 二维码图片校验，订单详情继续返回 `annualCards[]` 年卡资产摘要。
  - 快速通履约 `LOCAL_FAST_PASS_VOUCHER` 可返回 `ticketVouchers[].ticketCode/voucherCode/qrCodePayload`，但不要求 `codeImage` 必有。

## 前端改造

- 是否需要改造：需要按订单类型分支兜底
- 改造点：
  - 年卡详情展示以 `annualCards[]` 为准，不依赖 `ticketVouchers[]`。
  - 快速通详情优先使用 `ticketVouchers[].qrCodePayload/ticketCode/voucherCode`，不能因 `codeImage` 为空显示“门票二维码暂不可用”。
  - 普通智游宝门票仍可沿用 `codeImage/qrImage/qrCodeUrl` 展示逻辑。
- 兼容策略：旧前端若只展示智游宝图片字段，快速通可能没有图片但仍有本地票码字段；年卡没有门票二维码展示要求。

## 验证记录

- 环境：本地
- 请求：`UnifiedOrderServiceTest#detailShouldNotRequireTicketVoucherImageForAnnualCardFulfillment`、`UnifiedOrderServiceTest#detailShouldNotRequireCodeImageForLocalFastPassFulfillment`
- 结果：本地通过，2 个用例 0 失败
- 备注：发布 `order` 后用真实订单 `TKT2026062518432209646BCC` 或新年卡/快速通订单补 UAT 回读。
