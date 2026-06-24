# 小程序售后进度补读票务凭证原始失败原因

- 日期：2026-06-24
- 影响端：小程序、hkp-mp
- 变更类型：行为修复/无新增路径/无字段新增

## 涉及接口

- `GET /api/bff/orders/{orderNo}/aftersales/progress`

## 背景

上一轮售后进度修复已让接口优先读取订单上下文里的 `aftersaleFailureReason`。  
但 UAT 新样本表明，部分智游宝自动退款终态单在售后进度查询当下，订单上下文仍可能没有这段失败文案；与此同时，订单详情 `ticketVouchers[].rawFields.description` 已经拿到了真实三方失败原因。  
结果是售后进度页仍会回落成“用户在小程序提交退款申请”。

## 后端调整

`bff` 在读取 `GET /api/bff/orders/{orderNo}/aftersales/progress` 时，失败原因优先级进一步补强为：

1. 订单上下文 `aftersaleFailureReason`
2. 订单上下文 `thirdPartyFailureReason`
3. 票务凭证 `ticketVouchers[].rawFields.description/message/error/detail/reason/msg`
4. 前端透传 `reasonText`
5. 订单原有售后/退款原因
6. 默认文案

同时对智游宝常见重复前缀做轻量归一：

- `下单失败：下单失败：...` -> `下单失败：...`
- `出票失败：出票失败：...` -> `出票失败：...`

## 前端影响

- 前端路径、请求参数、响应字段都不变。
- 售后进度页遇到票务自动退款终态单时，即使订单上下文还没补齐，也会优先显示 `ticketVouchers.rawFields` 里的真实失败原因。

## UAT 验证建议

重点回归：

1. 智游宝出票失败自动退款单
   - 后台时间线有 `ZHIYOUBAO_ISSUE_FAILED`
   - 订单详情 `ticketVouchers[].rawFields.description` 有真实失败原因
   - 小程序售后进度页 `reasonText` 和首步进度文案应直接显示该失败原因
2. 深大、其他三方链路
   - 原有上下文失败原因显示逻辑保持不退化

## 本次定位样本

- UAT 订单：`TKT2026062419294733697586`
- 订单详情证据：
  - `context.aftersaleFailureReason = 下单失败：非法的身份证号:430281200103037882`
  - `ticketVouchers[0].rawFields.description = 下单失败：下单失败：非法的身份证号:430281200103037882`

## UAT 发布验证

- 代码提交：`412b2a3 fix(bff): 补读售后进度票务失败原因`
- 发布方式：服务器侧 Jenkins job shell fallback，模块 `bff`
- 健康检查：
  - `GET /bff/actuator/health` -> `200 UP`
  - `traceId=1f13a22a61aa49759ced1f341466940e`
- 真实接口回放：
  - 请求：`GET /api/bff/orders/TKT2026062419294733697586/aftersales/progress?typeText=退款&reasonText=用户在小程序提交退款申请`
  - 方式：UAT 机内临时只读登录态重放
  - 结果：`200 success=true`
  - `reasonText=下单失败：非法的身份证号:430281200103037882`
  - 首步进度文案：`失败原因：下单失败：非法的身份证号:430281200103037882`
