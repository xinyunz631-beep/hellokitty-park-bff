# 历史 CRM 券懒同步到小程序券资产

## 背景

- 当前小程序 `GET /api/bff/member/coupons`、`GET /api/bff/promotion/coupons/available`、`POST /api/bff/promotion/coupons/refund-return` 最终都只读 `promotion_member_coupon`。
- 但一部分历史券实例只存在于 `crm_member_coupon_instance`，没有进入 `promotion_member_coupon`，导致管理端能看到券，小程序却完全不可见。
- 这类券此前只能等离线补偿或手工桥接，不符合当前前后端闭环要求。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/member/coupons` | 只读 `promotion_member_coupon`；历史 CRM 券缺 bridge 时直接不可见 | 读取前按当前 token 用户懒同步缺失的 CRM 券实例，再返回券资产 | 前端无需改参数；历史券会自然出现在我的券 |
| GET | `/api/bff/promotion/coupons/available` | 只基于 `promotion_member_coupon` 做可用券过滤；历史 CRM 券天然参与不到试算 | 过滤前先懒同步缺失的历史 CRM 券，再按既有目标商品/日期规则过滤 | 前端无需改参数；历史可用券会重新参与结算选券 |
| POST | `/api/bff/promotion/coupons/refund-return` | 退款退券前只查 promotion 已用券；历史 CRM 已用券若缺 bridge 可能查不到 | 退券前同样先懒同步当前 token 用户缺失券实例，再按订单退券 | 前端无需改参数；历史券的退款退券链路不再依赖离线补偿 |

## 后端实现

- `PromotionService`
  - 在 `memberCoupons(...)`、`availableCoupons(...)`、`refundReturnCoupons(...)` 入口前新增 `syncMissingMemberCoupons(...)`。
- `PromotionDataRepository`
  - 新增 `backfillMemberCoupons(String userId, PromotionSceneType sceneType)`。
- `MybatisPromotionDataRepository`
  - 先查 `crm_member_coupon_instance + crm_member_profile` 中当前 `externalUserId` 名下、但尚未写入 `promotion_member_coupon` 的券实例。
  - 逐条 `upsertMemberCouponFromCrm(...)` 写回 `promotion_member_coupon`。
- `PromotionMemberCouponMapper.xml`
  - 新增 `selectMissingCrmCouponsForUser`
  - 新增 `upsertMemberCouponFromCrm`
  - 同步桥接 `coupon_status/issued_at/locked_at/used_at/expired_at/lock_order_no/used_order_no/source/source_name/package_no/refund_return_status`

## 前端影响

- 没有新增路径，也没有新增请求字段。
- 这是小程序券资产可见性修复：
  - 历史 CRM 券会在读取券资产、可用券、退款退券时自然补齐到 promotion 同源表。
  - `hkp-mp` 不需要再补充 `memberNo/openId/externalUserId` 一类前端身份字段。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionServiceTest,MybatisPromotionDataRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-promotion-service -am compile`
- `git diff --check`
- 运行时代码提交：`a0341e2 fix(promotion): 回填历史会员券同源资产`
- 已推送：`origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `promotion`
- UAT 直连健康检查：`GET http://47.99.149.184:8082/actuator/health -> 200 {"status":"UP"}`
- UAT 匿名保护路由探针：
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/member/coupons?sceneType=MALL&page=1&size=1 -> 401 AUTH_TOKEN_MISSING`
  - `GET https://hellokitty-uat.yoursite.xin/api/bff/promotion/coupons/available?sceneType=MALL&orderAmountCent=100 -> 401 AUTH_TOKEN_MISSING`
