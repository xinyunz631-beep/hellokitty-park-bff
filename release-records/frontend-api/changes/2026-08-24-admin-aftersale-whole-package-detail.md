# 2026-08-24 小程序整单退售后详情回填套餐子项

## 背景

小程序订单详情「整单退款」只传 `reason`，不传 `refundItems` / `lineNos` / `packageRefundItems`。售后 payload 因此没有申请商品和数量，管理端详情「申请商品 / 申请数量 / 处理进度」显示 `-` / 暂无数据。运营无法从售后详情看出退的是整单哪些套餐子项。

UAT 复现：`RF20260824182520220S7222J` / `TKT20260824182502653S7222Z`，申请金额 ¥0.01，payload 无子项清单。这不是部分退漏字段，而是整单申请未落展示文案。

不要把整单申请写成 `packageRefundItems` 持久化：订单服务把非空 `packageRefundItems` 当成部分退，会关掉整单 `REFUND_APPLYING`。

## 变更

`GET /api/admin-config/orders/aftersales` 列表/详情同源：

- 套餐整单退（payload 无子项清单）按 `park_package_fulfillment` 回填 `itemTitle`（如 `整单退：餐饮家庭套餐（城堡餐厅） x1 / 指定日二日门票（2大1小） x1`）、`requestedQuantity`、`refundScope=WHOLE`，并透出展示用 `packageRefundItems[]`
- 不把整单子项写进 `refundItems`，审核仍按整单打款
- 套餐部分退保持 `refundScope=PARTIAL`，`itemTitle` 仍是子项名
- `progress` 为空时补一条「提交退款申请」

小程序再次申请整单退时，订单服务会把 `refundScope=WHOLE`、`itemTitle`、`requestedQuantity`、初始 `progress` 写入售后 payload，仍不写 `packageRefundItems`。

## 前端影响

- hkp-admin 售后详情读 `itemTitle`、`requestedQuantity`、`progress` 即可看到整单退了哪些套餐子项
- 可选读 `refundScope`：`WHOLE` 整单，`PARTIAL` 部分退
- 小程序不传 `refundItems`/`lineNos` 仍表示整单退。本轮不改 hkp-admin、hkp-mp

## 发布

UAT 已发 `order,admin-config`（脚本 `80615ae2`）。本轮不发 PROD。
