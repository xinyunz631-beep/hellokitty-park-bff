# 小程序券和 K 币兑换同源资产闭环

日期：2026-06-17

## 背景

hkp-admin 接口仓库最新文档要求小程序会员券、优惠券可用列表、锁券、核销、释放、退款退券和 K 币兑换必须使用同一批真实券资产。原实现里 K 币兑换和后台发券写入 `crm_member_coupon_instance`，但小程序 BFF 我的券和优惠试算读取 `promotion_member_coupon`，导致兑换/后台发出的券不能稳定出现在小程序闭环里。

## 涉及接口

- `GET /api/bff/member/coupons`
- `GET /api/bff/member/coupon-packages`
- `POST /api/bff/member/kcoin/exchanges`
- `GET /api/bff/promotion/coupons/available`
- `POST /api/bff/promotion/lock`
- `POST /api/bff/promotion/confirm`
- `POST /api/bff/promotion/release`
- `POST /api/bff/promotion/coupons/refund-return`
- `POST /api/admin-config/marketing/coupon-packages/{id}/grant`
- `PATCH /api/admin-config/marketing/coupon-packages/{id}/operation`
- `PATCH /api/admin-config/marketing/coupon-instances/{couponNo}/operation`
- `POST /api/admin-config/members/profiles/{memberNo}/coupons`

## 行为变更

- 管理后台保存优惠券模板时，同步写入或更新 `promotion_coupon_template`，模板编号保持 `couponTemplateId/couponCode`。
- 管理后台会员发券、券包赠送成功后，同一个 `couponNo` 同步写入 `promotion_member_coupon`，`user_id` 使用会员档案 `external_user_id`。
- 管理后台单券运营和券包运营会同步更新 `promotion_member_coupon` 的状态和有效期。
- 小程序 K 币兑换成功后，同一个 `couponNo` 同步写入 `promotion_member_coupon`，前端随后通过 `/api/bff/member/coupons` 可读。
- promotion 券状态枚举补齐 `VOIDED/RETURNED/DISABLED/FROZEN`，避免 CRM 运营状态进入 BFF 查询时反序列化失败。
- `GET /api/bff/member/coupons` 保留旧 `coupons` 字段，同时新增 `list/total/page/size/hasMore` 分页兼容字段。
- 会员券资产新增真实来源字段 `source/sourceName/packageNo/refundReturnStatus`；可用券响应新增 `available/unavailableReason/discountAmount/priority/mutexGroup` 字段，便于确认单直接展示和二次确认。
- promotion-service 新增迁移 `V6__extend_member_coupon_source_fields.sql`，扩展 `promotion_member_coupon` 来源和退款返还状态字段。

## 前端影响

- 小程序不用新增字段或换路径。
- K 币兑换成功后，继续使用返回的 `couponNos`；我的券页刷新 `GET /api/bff/member/coupons` 即可看到同源券资产。
- 我的券接口可传 `page/size`，旧版只读 `coupons` 的代码仍可继续工作，新版可读 `list/total/page/size/hasMore`。
- 我的券项可读取 `source/sourceName/packageNo/refundReturnStatus`，用于区分免费领取、K 币兑换、后台任务发券和券包赠送。
- 优惠试算、锁券、确认、释放、退款退券继续走原 BFF promotion 路径，不再依赖 mock 或前端自造券状态。
- 当前会员身份仍只由 BFF token 派生，前端不得提交 `memberNo/openId/phone/externalUserId/userId`。

## 验证

- 本地 `mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-member-service,hellokitty-park-promotion-service,hellokitty-park-bff-service -am compile` 通过。
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,member,promotion,bff`。
- UAT `/bff/actuator/health` 返回 `200 UP`，traceId=`adf5e6dd40e44d5eb0f5a28a2de3fddb`。
- UAT `GET /api/bff/member/coupons?page=1&size=1` 匿名访问返回 `401 AUTH_TOKEN_MISSING`，traceId=`2804285719144db8a6d7d45c684fb041`。
