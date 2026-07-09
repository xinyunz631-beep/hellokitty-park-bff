# 管理端多业态券模板放宽为 ALL 场景同源

## 背景

- 后台券模板真实 payload 支持同时配置多个 `applicableBusinessTypes` / `applicableSceneTypes`。
- 旧逻辑在 `syncPromotionCouponTemplate(...)` 里只取 `firstListText(...)` 首项，再写入 promotion `scene_type`。
- 结果就是多业态券虽然后台看起来配置成了“商城 + 票务”或“多场景通用”，但小程序 `member/coupons`、`coupon-packages`、`available` 在非首项场景下可能直接看不到。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupons` | 多个 `applicableBusinessTypes/applicableSceneTypes` 只会把首项写进 promotion `scene_type` | 若模板命中多个场景，promotion 同源模板改写成 `sceneType=ALL` | `hkp-admin` 继续按现有 payload 提交 |
| PUT | `/api/admin-config/marketing/coupons/{id}` | 同上 | 同上 | `hkp-admin` 继续按现有 payload 提交 |
| GET | `/api/bff/promotion/coupons/available` | 多业态券可能只在首项场景可见 | 多业态券按 `sceneType=ALL` 参与现有可用券过滤 | `hkp-mp` 无新增路径 |
| GET | `/api/bff/member/coupons`、`/api/bff/member/coupon-packages` | 多业态券在非首项场景下可能消失 | 会员券和领券中心对多业态券按 `ALL` 可见 | `hkp-mp` 无新增路径 |

## 后端实现

- `MarketingAdminRepository.syncPromotionCouponTemplate(...)`
  - 不再直接拿 `firstListText(...)` 首项写 `scene_type`
  - 新增 `promotionSceneTypeForWrite(...)`
    - 汇总 `sceneType`
    - `businessType`
    - `applicableBusinessTypes`
    - `applicableSceneTypes`
  - 若汇总后是多个真实场景，则统一写 `ALL`
  - 若只有单一场景，则继续写单场景
- `MarketingAdminRepositoryTest`
  - 保留单场景 `mall -> MALL` 的断言
  - 新增 `mall + ticket -> ALL` 的断言

## 前端影响

- `hkp-admin` 不需要改字段；继续提交当前多业态券模板 payload 即可。
- `hkp-mp` 没有新增接口路径，也不需要新增请求字段。
- 前端实际变化是：同一张后台多业态券模板重新保存后，小程序在非首项场景下不再因为同源缩窄而读不到。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`
- `git diff --check`
- 运行时代码提交：`248198f fix(admin-config): 放宽多业态券同源场景`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- UAT：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 匿名 `GET /api/admin-config/marketing/coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
