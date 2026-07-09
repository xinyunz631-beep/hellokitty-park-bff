# 管理端券实例运营空延期时间类型修复

## 背景

生产管理端执行会员券实例作废时，接口 `PATCH /api/admin-config/marketing/coupon-instances/{couponNo}/operation` 命中 `operationType=void`，后端会把 `newExpiredAt` 作为空参数带入同一条状态更新 SQL。PostgreSQL 对非延期操作中的空时间参数无法推断类型，返回 `could not determine data type of parameter`，最终前端看到 `operation failed`。

## 本次修复

- `crm_member_coupon_instance.valid_end_at` 的延期分支改为显式 `CAST(#{newExpiredAt} AS TIMESTAMP WITH TIME ZONE)`。
- `promotion_member_coupon.expired_at` 的延期分支同步显式类型转换。
- 新增 `MarketingAdminMapperXmlTest`，断言 Mapper XML 不再使用未定型的 `#{newExpiredAt} IS NOT NULL` 判断，并保留两处显式时间类型转换。

## 前端影响

| 方法 | 路径 | 影响 |
| --- | --- | --- |
| PATCH | `/api/admin-config/marketing/coupon-instances/{couponNo}/operation` | 作废、冻结、解冻、标记过期、释放锁定和人工退款返还等非延期动作无需传 `newExpiredAt`，后端不再因为空延期时间返回 500。 |

前端无需改请求字段。延期动作仍需传 `newExpiredAt`，缺失时继续返回业务错误 `ADMIN_MARKETING_COUPON_INSTANCE_NEW_EXPIRED_AT_REQUIRED`。

## 验证

- 生产只读日志确认失败请求进入 `PATCH /api/admin-config/marketing/coupon-instances/{couponNo}/operation`，后端在 `updateCouponInstanceOperation` 抛出 PostgreSQL `42P18` 参数类型错误。
- 生产只读数据确认问题券实例和同源 `promotion_member_coupon` 仍为 `AVAILABLE`，失败未产生半更新。
- 本地 `admin-config -am compile` 通过。
- 生产 PostgreSQL 使用 `PREPARE` 只读验证修复后的两处 SQL 片段可解析空 `newExpiredAt` 类型。

## 发布建议

- 需要发布 `admin-config`。
- 发布后用后台登录态重试券实例作废，期望返回 `success=true`，并回查券实例状态为 `VOIDED`、同源 `promotion_member_coupon` 状态为 `VOIDED`。
