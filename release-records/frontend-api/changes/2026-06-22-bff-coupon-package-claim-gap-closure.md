# 小程序券包实例和领券活动闭环补齐

## 背景

- `/api/bff/member/coupon-packages` 之前返回“可领取券模板包”，不能表达会员已拥有的真实券包实例。
- 管理端券包赠送、免费领券活动、小程序我的券和可用券需要用同一批真实 `couponNo` 串起来。
- 酒店可用券之前只把 `checkOutDate` 作为透传/日志字段，未按整个入住区间判断节假日规则。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/bff/member/coupon-packages` | `packages[]` 改为当前登录用户已拥有的真实券包实例，按 `packageNo` 聚合，返回 `packageId/packageStatus/packageItems[].couponNo`；旧可领取模板包保留在 `claimablePackages[]` |
| `POST /api/bff/promotion/coupons/claim` | 请求可传 `{ "activityId": "..." }`；BFF 会读取后台已发布领券活动，展开普通券礼品并返回 `couponNos[]/coupons[]/successCount/failCount` |
| `GET /api/bff/promotion/coupons/available`、`POST /api/bff/promotion/quote` | 酒店场景按 `[checkInDate, checkOutDate)` 整段入住区间判断节假日黑名单和节假日券可用性 |
| `POST /api/admin-config/marketing/coupon-packages/{id}/grant` | 响应新增 `couponNos[]`，和 `packageNos[]` 同时用于追踪后台赠送券包产生的真实券实例 |
| `PATCH /api/admin-config/marketing/issue-tasks/{id}/operation` | 同步执行普通发券任务时，顶层响应新增本次生成 `couponNos[]` |
| `GET /api/admin-config/mini-program/marketing/claim-activities/{activityId}` | 新增小程序/BFF 内部只读路径，返回运行态活动字段、礼品和 `claimable` |

## 前端动作

- 小程序“我的券包/券包实例”读取 `packages[]`；领券中心模板卡片如果还需要旧数据，改读 `claimablePackages[]`。
- 小程序活动页领取时可直接提交 `activityId`，不需要自己解析 `giftItems` 后逐个传 `templateNo`。
- 酒店确认单继续传 `checkInDate/checkOutDate`；后端会按整段入住区间判断。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-promotion-service -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-promotion-service -am -Dtest=PromotionServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`
