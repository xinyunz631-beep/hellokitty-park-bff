# 智游宝多票核销状态同步修复

## 问题

- 生产订单 `TKT2026071316083541885222N` 包含两张夜公园票。
- 智游宝 `QUERY_ORDER_RES` 原始 XML 同时返回两条 `scenicOrder`，但通用响应解析器把重复标签压入单个 `Map`，后一张覆盖前一张。
- 订单服务因此只同步最后一张子票，并按该子票的 `usedNum=1/totalNum=1` 把整单更新为 `USED/FULFILLED`。

## 变更

- 智游宝响应保留兼容的扁平字段，同时新增 `ticketOrders`、`scenicOrders` 重复节点明细。
- 出票成功响应带子订单明细时逐张核对，缺失子订单不再被本地伪造为可用票。
- 主动查询核销状态时逐条同步全部 `scenicOrder`，每条只更新对应履约单和票实例。
- 主订单状态按全部智游宝履约单聚合：全部未用为 `WAIT_USE`，部分使用为 `PART_USED`，全部使用为 `USED`。
- 智游宝回调匹配优先使用票码和子订单号，最后才使用主订单号兜底。

## 兼容性

- 原有 `ZhiyoubaoGatewayResponse.fields` 保留，旧调用方仍可按扁平字段读取。
- 新增重复节点字段为内部服务契约扩展，不改变小程序接口入参。
- 未新增数据库字段或迁移，未修改生产订单数据。

## 验证

- `ZhiyoubaoGatewayClientVerificationTest`：4 个用例通过。
- `OrderLifecycleMapperXmlTest`：4 个用例通过。
- `UnifiedOrderServiceTest`：54 个用例通过，覆盖两张票中仅一张核销时整单保持 `PART_USED`，以及出票成功响应缺少子订单时不创建虚假票实例。
- `mvn -q -pl hellokitty-park-thirdparty-service,hellokitty-park-order-service -am test`：完整测试通过。
- `git diff --check`：通过。

## 发布模块

- `hellokitty-park-thirdparty-service`
- `hellokitty-park-order-service`
