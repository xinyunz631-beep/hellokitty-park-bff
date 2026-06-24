# 小程序智游宝票务一单多码

## 基本信息

- 日期：2026-06-22
- 分支：uat
- 提交：`c58b9a8`
- 发布环境：UAT
- 影响端：小程序、hkp-mp
- 变更类型：行为变更 / 响应数据行为修正 / 无新增路径

## 变更摘要

智游宝票务订单购买数量大于 1 时，后端按每张票生成独立智游宝子订单、履约记录和票实例，订单详情 `ticketVouchers[]` 返回多条独立票码/二维码。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/orders/{orderNo}` | 数量 2 的智游宝票务订单可能只回显 1 条聚合票码 | `ticketVouchers[]` 按单张票返回多条，数量 2 返回 2 条 | 订单详情按数组渲染所有票码，不要只取第 1 条 |
| GET | `/api/bff/orders/{orderNo}/detail` | 同上 | 同上 | 同上 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无，仍为登录态 GET，不需要签名

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无
- 数据行为：智游宝票务 `ticketVouchers[]` 从“订单维度可能聚合一条”调整为“单张票一条”。每条记录的 `subOrderCode/ticketCode/voucherCode/qrCodePayload` 对应单张票，`totalNum=1`。

## 前端改造

- 是否需要改造：需要确认渲染逻辑
- 改造点：订单详情、入园凭证页必须遍历 `ticketVouchers[]` 展示全部票码；不能只展示 `ticketVouchers[0]`
- 兼容策略：数量 1 仍返回 1 条，既有字段名不变

## 验证记录

- 环境：本地单测 + UAT 发布后基线验证
- 请求：
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -DskipTests compile`
  - `~/.local/bin/mvn -q -pl hellokitty-park-order-service -am -Dtest=UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
  - 匿名 `GET https://hellokitty-uat.yoursite.xin/api/bff/orders/TKT_SMOKE/detail`
- 结果：
  - `UnifiedOrderServiceTest` 断言数量 2 拆为 `TKT202606220001-LINE-1-1`、`TKT202606220001-LINE-1-2` 两个智游宝 `ticketOrder`，并落两条票实例
  - 代码已提交 `c58b9a8` 并通过服务器侧 Jenkins job shell fallback 发布 `order`
  - 外部 `/bff/actuator/health` 返回 `200 UP`，`traceId=d1c21ec9d4c6459a810e5d016f2cdd66`
  - 匿名 `/api/bff/orders/TKT_SMOKE/detail` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=840a7952b2484028b02db47ef01c45b5`
  - 内部 `http://47.99.149.184:8081/actuator/health` 返回 `200 UP`，`traceId=f7408c41722c4d0eac003775509c1b5f`
- 备注：真实“数量大于 1”的 UAT 票务订单回读仍需业务样本补测，用于最终确认 `ticketVouchers[]` 返回多条独立票码
