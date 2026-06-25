# 管理端券模板领取后有效天数同步到运行态

## 背景

- 后台券模板 payload 已支持 `validityType=afterClaim` 和 `validDaysAfterClaim`。
- 旧逻辑只把固定 `validStartAt/validEndAt` 同步到 promotion，同源模板和发券运行态都不认识“领取后 N 天有效”。
- 结果就是小程序领券后，会员券有效期会静默回落到模板固定时间窗，而不是按领取时刻计算。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupons` | 保存模板时只同步固定 `validStartAt/validEndAt` | 若配置 `validityType=afterClaim` 和 `validDaysAfterClaim`，promotion 同源模板会保存相对有效期规则 | `hkp-admin` 继续按现有 payload 提交 |
| PUT | `/api/admin-config/marketing/coupons/{id}` | 同上 | 同上 | `hkp-admin` 继续按现有 payload 提交 |
| POST | `/api/bff/promotion/coupons/claim` | 领券出券 `expiredAt` 直接回落到模板固定 `validEndAt` | 若模板为 `afterClaim`，会员券 `expiredAt` 按领取时刻加 `validDaysAfterClaim` 计算 | `hkp-mp` 无新增路径 |
| GET | `/api/bff/member/coupons` | “我的券”可能看到模板固定时间窗，而不是实际领取后有效期 | `validStartAt/validEndAt` 按券实例真实领取时间和过期时间回显 | `hkp-mp` 无新增路径 |
| GET | `/api/bff/member/coupon-packages` | 领券中心模板读面与相对有效期运行态脱节 | 领券中心继续走原路径；领取后的会员券有效期改为按领取时刻计算 | `hkp-mp` 无新增路径 |

## 后端实现

- `MarketingAdminRepository.syncPromotionCouponTemplate(...)`
  - 新增同步字段：
    - `validityType -> promotion_coupon_template.validity_type`
    - `validDaysAfterClaim -> promotion_coupon_template.valid_days_after_claim`
- `V8__add_coupon_template_relative_validity.sql`
  - 为 `promotion_coupon_template` 增加：
    - `validity_type`
    - `valid_days_after_claim`
- `MybatisPromotionDataRepository.issueCoupon(...)`
  - 若模板 `validityType=AFTER_CLAIM` 且 `validDaysAfterClaim>0`
  - 则按 `issuedAt.plusDays(validDaysAfterClaim)` 计算会员券 `expiredAt`
- `PromotionMemberCouponMapper.xml`
  - 会员券查询、历史 CRM 券懒同步、领券模板读取、退款退券读取都补齐了 `AFTER_CLAIM` 的有效期读法

## 前端影响

- `hkp-admin` 不需要改字段；继续提交现有 `validityType/validDaysAfterClaim` 即可。
- `hkp-mp` 不需要新增接口路径，也不需要新增请求字段。
- 前端实际变化是：
  - 领取“领取后 N 天有效”的券后，“我的券”显示的有效期会按真实领取时间计算
  - 不再静默显示成后台模板的固定结束时间

## 验证

- 定向测试：
  - `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
  - `mvn -q -pl hellokitty-park-promotion-service -am -Dtest=MybatisPromotionDataRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：
  - `mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-promotion-service -am -DskipTests compile`
- `git diff --check`
- 运行时代码提交：`5a2410a fix(multi): 对齐券模板领取后有效天数`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config,promotion`
- UAT：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 部署脚本内 `127.0.0.1:8082/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 匿名 `GET /api/admin-config/marketing/coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/member/coupons?sceneType=MALL&page=1&size=1` -> `401 AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/member/coupon-packages?sceneType=MALL` -> `401 AUTH_TOKEN_MISSING`
