# 管理端券模板同步 promotion 目标对象和互斥组

## 背景

- `hkp-admin` 当前券模板真实 payload 会提交 `applicableObjectIds` 和 `stackingPolicyId`，但不显式提交 `targetScope`。
- 后端此前把 promotion 模板默认写成 `target_scope=ORDER`，也没有写入 `promotion_coupon_template.target_ids`。
- 同时 `syncPromotionCouponTemplate(...)` 只读取 `mutualGroupCode/mutexGroup`，导致只传 `stackingPolicyId` 的模板不会把共享互斥方案同步到 `promotion_coupon_template.mutual_group_code`。
- 结果是小程序 `GET /api/bff/promotion/coupons/available`、`POST /api/bff/promotion/quote`、`POST /api/bff/orders/confirm` 里，目标商品券可能被误当整单券放出，同组互斥券也可能被误判成可同时使用。

## 变更概览

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| POST | `/api/admin-config/marketing/coupons` | 保存模板只写后台快照；promotion 同源默认 `target_scope=ORDER`，不写 `target_ids`，只认 `mutualGroupCode/mutexGroup` | 若未显式传 `targetScope`，后端会按 `applicableObjectIds` 推导 `target_scope`，并同步真实 `target_ids`；`stackingPolicyId` 也会回退写入 `mutual_group_code` | `hkp-admin` 继续按现有 payload 提交 |
| PUT | `/api/admin-config/marketing/coupons/{id}` | 同上 | 同上 | `hkp-admin` 继续按现有 payload 提交 |
| GET | `/api/bff/promotion/coupons/available` | 目标商品券可能因模板同源缺口被放宽成整单券 | 可用券过滤开始依赖真实 `target_scope/target_ids` | `hkp-mp` 继续按既有 `itemIds/skuIds` 传参 |
| POST | `/api/bff/promotion/quote`、`/api/bff/orders/confirm` | 同组券共享互斥规则可能因 `mutual_group_code` 缺失而失效 | 试算和确认单会按真实互斥组口径判断 | 前端无新增动作 |

## 后端实现

- `MarketingAdminRepository.syncPromotionCouponTemplate(...)`
  - 新增 `promotionTargetScope(...)`：优先使用显式 `targetScope`，否则根据 `applicableObjectIds/targetIds` 和券类型推导 `ITEM/SKU/CATEGORY/BRAND/FREIGHT/ORDER`。
  - 新增 `promotionTargetIdsJson(...)`：把 `applicableObjectIds/targetIds` 去重后序列化写入 promotion `target_ids`。
  - `mutualGroupCode` 读取链补 `stackingPolicyId` 回退。
- `MarketingAdminMapper.upsertPromotionCouponTemplate(...)`
  - 新增 `targetIds` 参数。
- `MarketingAdminMapper.xml`
  - `promotion_coupon_template` insert/update 补 `target_ids` 列写入。
- `MarketingAdminRepositoryTest`
  - 新增 `createCouponTemplateSyncsPromotionTargetIdsAndStackingPolicy`，验证：
    - `applicableObjectIds` 去重后同步成 JSON `target_ids`
    - 未显式传 `targetScope` 时会推导成 `ITEM`
    - `stackingPolicyId` 会落到 `mutual_group_code`

## 前端影响

- `hkp-admin` 不需要新增字段；继续提交当前真实 payload 即可。
- `hkp-mp` 不需要改路径；已有 `itemIds/skuIds`、确认单和试算调用会开始吃到真实模板范围和互斥组。
- 这次没有新增前端可见路径，属于管理端保存行为修复，影响小程序券过滤和试算结果。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- `git diff --check`
- 运行时代码提交：`3b5c884 fix(admin-config): 对齐券模板目标对象和互斥组同步`
- 已推送 `origin/uat`
- 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- UAT：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` -> `{"groups":["liveness","readiness"],"status":"UP"}`
  - 匿名 `GET /api/admin-config/marketing/coupons?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - 匿名 `GET /api/bff/promotion/coupons/available?sceneType=MALL&orderAmountCent=100` -> `401 AUTH_TOKEN_MISSING`
