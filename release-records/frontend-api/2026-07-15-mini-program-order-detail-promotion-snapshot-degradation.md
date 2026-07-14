# 2026-07-15 小程序订单详情促销快照降级

## 背景

- UAT 订单 `TKT202607101737421099J222A` 的促销快照归属校验返回 `PROMOTION_SNAPSHOT_USER_NOT_MATCH`。
- BFF 将该非核心优惠券明细查询异常经熔断器包装为 `NoFallbackAvailableException` 后未处理，导致 `/api/bff/orders/{orderNo}` 返回 500，订单详情页无法打开。

## 行为调整

- 前端接口、请求字段和响应结构不变。
- 订单详情查询优惠券事实时，若促销服务 Feign 调用或熔断器无降级异常，BFF 记录告警并返回空优惠券事实；订单主体仍按订单服务结果正常返回。

## 影响模块

- `hellokitty-park-bff-service`

## 验证

- `BffOrderControllerTest#detailShouldDegradeWhenCouponFactsCircuitBreakerHasNoFallback`
- UAT Jenkins BFF 定向发布后，检查 BFF 健康状态与该异常分支日志。
