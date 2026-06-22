# 小程序订单退款/售后 Tab 补齐取消订单口径

## 影响接口

- `GET /api/bff/orders/page`
- `GET /api/bff/orders/status-counts`

## 变更说明

- `status=aftersale` 不再只匹配 `REFUNDING/REFUNDED`。
- 退款/售后 Tab 现在统一覆盖：
  - `REFUND_REQUESTED`
  - `REFUNDING`
  - `PART_REFUNDED`
  - `REFUNDED`
  - `AFTER_SALE`
  - `CANCELED`
  - `CANCELLED`
  - `CLOSED`
- `/orders/page?status=aftersale` 的分页列表和 `/orders/status-counts` 返回的 `tabCounts.aftersale`、`tabs[].count(key=aftersale)` 复用同一套判断，避免 Tab 角标和列表总数不一致。
- `pendingReceive` 仍只覆盖 `PAID/FULFILLING/WAIT_USE/PART_USED/PARTIALLY_USED/PARTIALLYUSED`，取消/关闭订单不会再混入待使用。

## 前端影响

- 小程序“退款/售后”Tab 可继续调用：
  - `GET /api/bff/orders/page?sceneType=ALL&status=aftersale&page=1&pageSize=10`
- 角标可继续读：
  - `tabCounts.aftersale`
  - 或 `tabs[]` 中 `key=aftersale` 的 `count`
- 前端无需本地把“已取消”再单独合并到退款/售后列表。

## 鉴权

- 两个接口均为登录接口。
- `GET` 不需要请求签名。
- 未登录仍返回 `401 AUTH_TOKEN_MISSING`。

## 验证

- 本地单测覆盖：
  - 已取消订单计入 `tabCounts.aftersale`。
  - `status=aftersale` 返回 `REFUNDED/CANCELED/CLOSED`。
  - `status=pendingReceive` 不返回取消订单。
- UAT 发布后需用真实登录态复验：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&status=aftersale&page=1&pageSize=10`
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/status-counts?sceneType=ALL`
