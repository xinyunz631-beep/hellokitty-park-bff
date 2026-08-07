# 管理端已核销券实例状态同步

## 背景

- 管理端券实例列表读取 `crm_member_coupon_instance`。
- 订单支付确认核销优惠券时只更新了 `promotion_member_coupon`，导致生产已有 69 张真实已核销券在 CRM 表中仍显示为 `AVAILABLE`，按“已核销”筛选返回空列表。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/marketing/coupon-instances?couponStatus=USED` | 发布 promotion 并执行 V15 迁移后，返回真实已核销券实例，不再错误返回空列表 |
| `GET /api/admin-config/marketing/coupon-instances/statistics` | 已核销数量与 promotion 运行态一致 |
| `POST /api/admin-config/marketing/coupon-instances/export` | CSV 列名改为中文；券状态、业务类型、发放来源和退款返还状态使用中文展示值；无论旧前端传入哪些列，均补齐券名、用户手机号、用户昵称、领取时间和核销时间 |

## 后端处理

- promotion 在券锁定、核销、释放及退款返还后，同步 CRM 券实例的状态、订单号和操作时间。
- Flyway `V15__sync_used_member_coupons_to_crm.sql` 修复发布前已核销但 CRM 状态滞后的历史券。
- admin-config 券实例导出保留前端传入的列顺序，并在末尾补齐券名、用户手机号、用户昵称、领取时间和核销时间；已知字段的文件表头统一转换为中文，枚举值使用现有 `*Display` 中文字段；CSV 增加 UTF-8 BOM，避免 WPS/Excel 打开中文表头时乱码。
- 接口路径、请求参数和响应字段均无变化，hkp-admin 无需改造。

## 验证

- 生产只读复现：`promotion_member_coupon` 有 69 张 `USED`，对应 69 张 CRM 券此前全部为 `AVAILABLE`。
- 定向测试 `MybatisPromotionDataRepositoryTest,PromotionMemberCouponMapperXmlTest` 通过。
- `hellokitty-park-promotion-service -am -DskipTests compile` 通过，Mapper XML 和 Java SQL 泄漏检查通过。
- 生产只读 `EXPLAIN` 验证 V15 SQL 可执行并命中券实例唯一索引，预计修复 69 行。
- promotion 全量测试有 3 个既有编号前缀断言失败：当前实现生成纯数字业务号，旧用例仍断言 `CP/PROMO/QUOTE` 前缀；与本次状态同步改动无关。
