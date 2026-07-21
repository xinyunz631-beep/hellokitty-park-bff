# 出票失败自动退款收尾：避免卡在退款中

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp、后端管理平台
- 变更类型：出票失败自动退款收尾加强

## 变更摘要

智游宝出票失败后已会发起支付退款并发送出票失败短信；若微信先返回 `PROCESSING`，原先只短轮询就停，订单会长期停在 `退款中`。

本轮：

1. 出票失败退款同步轮询拉长，并先查再睡
2. 仍为 `PROCESSING` 时提交后异步继续查询，成功后落到 `REFUNDED` 并发布退款成功事件

## 发布

- 模块：`order`
- 定向：`handlePaymentPaidShouldCompleteRefundWhenIssueFailurePayRefundBecomesSuccessAfterProcessing`
