# 管理端折扣券字段同步到小程序券视图

## 背景

- `hkp-admin` 已支持折扣券模板配置 `discountRate/discountPercent` 和 `discountUpperAmount/maxDiscountCent`。
- 后端此前保存模板时，只把 `coupon_type/threshold_amount_cent/discount_amount_cent` 写进 promotion 同源模板，没有同步 `discount_percent/max_discount_cent`。
- 结果是小程序 `GET /api/bff/member/coupons`、`GET /api/bff/member/coupon-packages` 虽然能读到折扣券模板，但返回里缺折扣率和封顶额，前端只能把它退化成普通金额券或泛化“券”展示。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupons` | 折扣券模板保存后，promotion 同源模板缺 `discount_percent/max_discount_cent` | 折扣券保存时同步写入 `discount_percent/max_discount_cent` | `hkp-admin` 继续按当前真实 payload 提交 |
| PUT | `/api/admin-config/marketing/coupons/{id}` | 同上 | 同上 | `hkp-admin` 继续按当前真实 payload 提交 |
| GET | `/api/bff/member/coupons` | 折扣券资产只返回金额字段，缺折扣率和封顶额 | 折扣券资产补齐 `discountPercent/maxDiscountCent` | `hkp-mp` 读取这两个字段展示折扣券 |
| GET | `/api/bff/member/coupon-packages` | 领券中心券模板视图缺折扣率和封顶额 | 领券中心券模板补齐 `discountPercent/maxDiscountCent` | `hkp-mp` 读取这两个字段展示折扣券 |

## 后端实现

- `MarketingAdminRepository.syncPromotionCouponTemplate(...)`
  - 新增 `promotionDiscountPercent(...)`，兼容读取 `discountPercent` 和 `discountRate`
  - 新增 `promotionMaxDiscountCent(...)`，兼容读取 `maxDiscountCent`、`discountUpperAmountCent`、`discountUpperAmount`
- `MarketingAdminMapper.upsertPromotionCouponTemplate(...)`
  - 新增 `discountPercent/maxDiscountCent` 参数
- `MarketingAdminMapper.xml`
  - `promotion_coupon_template` insert/update 补 `discount_percent/max_discount_cent`
- `PromotionMemberCouponMapper.xml`
  - `selectMissingCrmCouponsForUser`
  - `selectMemberCoupons`
  - `selectMemberCoupon`
  - `selectClaimableTemplates`
  - `selectClaimableTemplateForUpdate`
  - `selectExchangeTemplateForUpdate`
  - `selectUsedCouponsForRefund`
  均补齐 `discount_percent/max_discount_cent`
- `PromotionCouponAssetRecord`、`PromotionCouponTemplateRecord`
  - 新增 `discountPercent/maxDiscountCent`
- `PromotionCouponAssetView`、`PromotionCouponTemplateView`
  - 新增 `discountPercent/maxDiscountCent`
- `PromotionService`
  - `issueCoupon(...)`、`toAssetView(...)`、`toTemplateView(...)` 把折扣字段透传到小程序返回
- `MarketingAdminRepositoryTest`
  - 新增验证折扣券模板保存会把 `discountRate=8.5` 同步成 `discountPercent=85.00`
  - 同时验证 `discountUpperAmount=18000` 会同步成 `maxDiscountCent=18000`

## 前端影响

- `hkp-admin` 不需要新增字段，继续按当前折扣券真实 payload 保存即可。
- `hkp-mp` 没有新增路径；“我的券”和领券中心如果要精确展示折扣券，需要消费新增的 `discountPercent/maxDiscountCent`。
- 这次没有新增鉴权要求，也没有新增错误码。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-promotion-service -am -DskipTests compile`
- `git diff --check`
- 运行时代码提交：`54fcd24 fix(multi): 对齐折扣券模板同源字段`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,promotion`
- UAT：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 部署脚本内 `127.0.0.1:8082/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 匿名 `GET /api/admin-config/marketing/coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/member/coupons?sceneType=MALL&page=1&size=1` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/member/coupon-packages?sceneType=MALL` -> `401 AUTH_TOKEN_MISSING`
