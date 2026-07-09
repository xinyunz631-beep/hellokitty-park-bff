# 活动中心促销折扣接口补齐

`hkp-admin@5b2e8a7c8e` 新增活动中心“促销折扣”契约，要求管理端支持满减、整单折扣、会员等级折扣，并且发布后写入既有促销运行态供小程序报价命中。`hkp-admin@8295c089f3` 已实现促销折扣首版前端页面并开始按同一契约真实调用，不新增后端路径或字段。

## 本次后端补齐

| 端 | 内容 |
| --- | --- |
| 后端管理平台 / hkp-admin | 新增 `/api/admin-config/activity-center/promotion-discount-activities/**` 管理接口，覆盖列表、详情、创建、编辑、操作、发布检查、试算预览、效果统计和操作日志 |
| admin-config | 新增 `admin_marketing_promotion_discount_activity` 草稿配置表和活动中心促销折扣 API 权限 |
| admin-config | `publish/resume/pause/end` 同步写 `promotion_activity`，不写 `ALL` 场景；TICKET/HOTEL/MALL 按场景拆分，会员等级折扣再按等级拆分 |
| promotion | 报价规则引擎补通用满减、整单折扣、酒店场景和会员等级折扣活动识别，保留原有写死活动号兼容 |
| API 记录 | 已对照 `hkp-admin@8295c089f3` 前端实现提交，当前无需新增后端接口，仅补标该提交已由本记录覆盖 |

## 前端契约

- `promotionType` 支持 `ORDER_THRESHOLD_REDUCTION`、`ORDER_DISCOUNT`、`MEMBER_LEVEL_DISCOUNT`。
- `scenes` 只支持 `TICKET/HOTEL/MALL`，后端拒绝 `ALL`。
- 满减规则要求 `thresholdAmountCent > discountAmountCent > 0`。
- 整单折扣和会员等级折扣要求 `discountPercent > 0 && discountPercent < 100`。
- `targetMode=targeted` 时必须传 `targetIds[]`。
- 小程序不新增接口，继续走既有促销报价链路。

## 发布提示

- 待发布模块：`admin-config,promotion`。
- 需要执行 admin-config 数据库迁移 `V75__create_admin_promotion_discount_activity.sql`。
