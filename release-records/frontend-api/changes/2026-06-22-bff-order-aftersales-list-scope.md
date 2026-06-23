# 小程序售后列表同步订单退款/售后口径

## 影响接口

- `GET /api/bff/orders/aftersales`
- `GET /api/bff/orders/{orderNo}/aftersales/progress`

## 变更说明

- 售后列表接口从“只查商城订单的 `REFUNDING/REFUNDED`”调整为“与订单中心退款/售后 Tab 同口径”。
- 后端会拉取当前会员三业态订单：
  - `TICKET`
  - `MALL`
  - `HOTEL`
- `records[]` 覆盖以下订单状态：
  - `REFUND_REQUESTED`
  - `REFUNDING`
  - `PART_REFUNDED`
  - `REFUNDED`
  - `AFTER_SALE`
  - `CANCELED`
  - `CANCELLED`
  - `CLOSED`
- `tabs[]` 继续保持现有结构：
  - `all`
  - `processing`
  - `refund`
- `records[].statusText` 会按真实订单状态展示，如 `已退款`、`部分退款`、`退款处理中`、`售后处理中`、`已取消`、`已关闭`。
- 进度页查询不再把列表里的票务/酒店终态订单拦成“不是商城订单”；申请售后类型、草稿和提交仍只支持商城订单。

## 前端影响

- 小程序售后列表页继续调用：
  - `GET /api/bff/orders/aftersales`
- 售后列表的“查看进度”继续调用：
  - `GET /api/bff/orders/{orderNo}/aftersales/progress`
- 前端无需再把 `/api/bff/orders/page?status=aftersale` 的结果本地合并到售后列表。
- 原有 `tabs[]/records[]` 响应结构不变，只修正返回数据集。

## 鉴权

- 登录接口。
- `GET` 不需要请求签名。
- 未登录仍返回 `401 AUTH_TOKEN_MISSING`。

## 验证

- 本地单测覆盖三业态售后列表同口径返回：
  - 已退款票务订单进入 `records[]`
  - 已取消酒店订单进入 `records[]`
  - 已关闭商城订单进入 `records[]`
  - 退款中商城订单进入 `records[]`
  - 待使用商城订单不进入 `records[]`
  - 已取消酒店订单可以读取售后进度，不再被商城场景校验拦截
- 本地命令：
  - `~/.local/bin/mvn -q -DskipTests=false -Dcode.quality.skip=true -Dsurefire.failIfNoSpecifiedTests=false -pl hellokitty-park-bff-service -am -Dtest=BffOrderAftersaleServiceTest,BffOrderControllerTest test`
- UAT 已通过服务器侧 Jenkins job shell fallback 发布 `bff`，提交 `a0e8fe8`。
- UAT 外部健康检查：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
  - 返回 `200 UP`，traceId=`06fac35e19744ef68df78de4bddab29d`
- UAT 外部订单售后鉴权边界：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/aftersales`
  - 未登录返回 `401 AUTH_TOKEN_MISSING`，traceId=`6d8efe4af6c3496d8a70ed23e508676a`
- UAT 真实登录态只读复验：
  - `GET /api/bff/orders/aftersales`
  - 返回 `200 success=true`，`tabs[all].count=32`，`records.length=32`，traceId=`a666eefd03f84d70bf4d22bbe5c67594`
  - 首屏包含票务已退款、酒店已退款、酒店已取消、商城已取消记录，`statusText` 分别按真实状态返回 `已退款/已取消`
  - `GET /api/bff/orders/HTL202606220236418262F8D0/aftersales/progress`
  - 返回 `200 success=true`，`statusText=已取消`，进度包含 `订单已终止`，traceId=`f6d67a93f5c74dd1a2c856901261e5b9`
