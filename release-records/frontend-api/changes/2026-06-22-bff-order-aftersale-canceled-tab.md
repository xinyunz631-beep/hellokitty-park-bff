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
- 本地命令：
  - `~/.local/bin/mvn -q -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-bff-service -am -Dtest=BffOrderControllerTest test`
  - `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-bff-service -am compile`
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `bff`。
- UAT 外部健康检查：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
  - 返回 `200 UP`，traceId=`f1517f1efae9451da5247083c69a3255`
- UAT 真实登录态只读复验：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/status-counts?sceneType=ALL`
  - 返回 `200`，`total=32`，`tabCounts.aftersale=32`，`tabs[key=aftersale].count=32`，traceId=`bd85d1b319b341bab5751336f0990f03`
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&status=aftersale&page=1&pageSize=10`
  - 返回 `200`，`total=32`，首屏订单状态包含 `REFUNDED/CANCELED`，traceId=`048bdaeb0f2f47e9851c3c08e845052a`
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/page?sceneType=ALL&status=pendingReceive&page=1&pageSize=50`
  - 返回 `200`，`total=0`，取消/关闭/退款终态未混入，traceId=`bfee9460c012465198ceba00d9121894`
