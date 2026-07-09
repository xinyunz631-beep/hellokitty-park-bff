# 券模板有效期统一为领取后 180 天

## 背景

- 管理端券模板库中存在测试券模板和旧商城平台券，需要从运营列表中移除。
- 当前券模板有效期口径不统一，固定日期、未配置和领取后 30 天并存。

## 变更

- 生产已软删除 `5260520050000042`（商城平台券20元）和 `5260627050000300`（UAT测试-20260627-优惠券模板-001）。
- 管理端剩余活跃券模板统一为 `validityType=afterClaim`、`validDaysAfterClaim=180`。
- promotion 运行态剩余活跃券模板统一为 `validity_type=AFTER_CLAIM`、`valid_days_after_claim=180`。
- 已发会员券实例未批量改有效期，避免静默改变历史资产。

## 影响接口

- `/api/admin-config/marketing/coupons/**`
- 小程序券资产、领券、兑换、订单试算中读取的 promotion 券模板运行态

## 验证

- 生产备份：`/tmp/hkp_coupon_template_validity_20260704_2305`
- 生产执行结果：管理端删除 2 条、promotion 删除 2 条；管理端 9 条活跃模板、promotion 21 条活跃模板已改为领取后 180 天。
- 生产复核：`admin_marketing_coupon_template` 活跃模板均为 `afterClaim/180`；`promotion_coupon_template` 活跃模板均为 `AFTER_CLAIM/180`。
- 发布后接口复核：`GET https://ty.hellokittypark.cn/api/admin-config/status` 返回 `200`，模块 `hellokitty-park-admin-config-service` 状态 `UP`；匿名券模板列表按预期返回 `401 ADMIN_AUTH_TOKEN_MISSING`。

## 发布

- 数据迁移：`V88__cleanup_coupon_templates_and_after_claim_180.sql`
- 已发布模块：`admin-config`
- Jenkins：`hellokitty-park-deploy #194`，分支 `prod`，仅启用 `DEPLOY_ADMIN_CONFIG`，结果 `SUCCESS`。
- 生产库当前未发现 `flyway%` 历史表；本次生产效果以已执行的直连 SQL 为准，迁移文件用于后续环境和代码留痕。
