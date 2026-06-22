# 小程序退款退券按模板返还口径进入运行时

## 背景

- `hkp-admin` 最新营销券模板已经把 `refundReturnPolicy` 作为必填字段暴露给运营，取值包括 `returnOnFullRefund`、`noReturnAfterRedeem`、`manualReview`、`partialReturn`。
- 之前 `admin-config -> promotion` 同源模板同步链路没有落这项字段，`promotion-service` 的退款退券也一直按 `userId + orderNo (+ couponNos)` 统一直接返还，导致后台已配置的退款返还口径在小程序运行时完全失效。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `POST /api/admin-config/marketing/coupons` | 保存优惠券模板时，`refundReturnPolicy` 会同步写入 promotion 同源模板，不再只停留在后台 payload。 |
| `PUT /api/admin-config/marketing/coupons/{id}` | 编辑优惠券模板时，`refundReturnPolicy` 会同步覆盖 promotion 同源模板当前运行时口径。 |
| `POST /api/bff/promotion/coupons/refund-return` | 退款退券响应新增 `pendingReviewCount/pendingReviewCouponNos/notReturnedCount/notReturnedCouponNos`；后台模板配置的退款返还口径会真实改变退券结果，不再所有券统一直接 `returned`。 |
| `GET /api/bff/member/coupons` | 同一张券的 `refundReturnStatus` 可能出现 `pendingReview` 或 `notReturned`，不再只存在 `none/returned/voided`。 |

## 规则

- `refundReturnPolicy=returnOnFullRefund`
  - 整单退款或未显式标记 `refundType=PARTIAL` 时返还。
  - `refundType=PARTIAL` 时不自动返还，进入 `notReturned`。
- `refundReturnPolicy=partialReturn`
  - 允许按当前请求命中的 `couponNos` 直接返还。
- `refundReturnPolicy=manualReview`
  - 不自动返还，返回 `pendingReviewCouponNos[]`，并把券资产 `refundReturnStatus` 标记为 `pendingReview`。
- `refundReturnPolicy=noReturnAfterRedeem`
  - 不自动返还，返回 `notReturnedCouponNos[]`，并把券资产 `refundReturnStatus` 标记为 `notReturned`。
- 幂等仍按 `userId + idempotencyKey` 生效；重复请求会复用首次的 `returned/pendingReview/notReturned` 三段结果。

## 前端动作

- `hkp-mp` 若要在退款/售后链路显示真实返还结果，需要读取 `PromotionCouponRefundReturnResponse` 新增的三组字段。
- 我的券页若要展示退款返还进度，需要兼容 `refundReturnStatus=pendingReview/notReturned`。
- `hkp-admin` 无需改保存参数，继续按现有 `refundReturnPolicy` 传值即可。

## 本地验证

- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service,hellokitty-park-admin-config-service -am -Dtest=PromotionServiceTest,MybatisPromotionDataRepositoryTest,MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过。
- `PromotionServiceTest` 已覆盖：
  - 混合 `returnOnFullRefund/manualReview/noReturnAfterRedeem/partialReturn` 四类券的退款退券结果分流。
  - `refundType=PARTIAL` 时 `returnOnFullRefund` 券不自动返还。
  - 同一 `idempotencyKey` 二次命中复用首次的分流结果。

## 发布/验证

- 已提交 `fb6e6ed fix(multi): 退款退券按模板口径进入运行时` 并推送到 `origin/uat`。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,promotion`；该 fallback 复用 Jenkins 维护的部署脚本，但不生成普通 Jenkins Web 构建号。
- UAT 外网验证：
  - `GET https://hellokitty-uat.yoursite.xin/bff/actuator/health` 返回 `200 UP`，`traceId=dd76feb5e39c438eb07725e627585123`
  - `GET https://hellokitty-uat.yoursite.xin/api/admin-config/status` 返回 `200 success=true`，`traceId=bac518063a744990869cf8d43547743e`
  - `POST https://hellokitty-uat.yoursite.xin/api/bff/promotion/coupons/refund-return` 匿名返回 `401 AUTH_TOKEN_MISSING`，`traceId=692f35d64da04f24aa324f4906dcfec4`
- UAT 服务内验证：
  - `http://127.0.0.1:8082/actuator/health`、`http://127.0.0.1:8086/actuator/health` 均返回 `{"status":"UP"}`
  - `POST http://127.0.0.1:8082/api/promotion/coupons/refund-return` 使用空订单 smoke 请求返回 `200`，并已回出 `returnedCount/pendingReviewCount/notReturnedCount` 三组字段
- UAT 数据库验证：
  - 已手工执行 `V9__add_coupon_refund_return_policy.sql`
  - `promotion_coupon_template.refund_return_policy` 列已存在
  - `promotion_refund_return_operation.pending_review_count/pending_review_coupon_nos/not_returned_count/not_returned_coupon_nos` 四列已存在
  - 当前 `promotion_coupon_template` 已有 `6` 条记录带 `refund_return_policy`
