# 管理端券模板和三方券模板编号数字化

## 背景

- 管理端优惠券模板、promotion 同源模板、三方券模板仍存在 `coupon_...`、`TPL_...`、`EXCHANGE...`、`tpc_...` 等字母业务编码。
- 运营侧要求券模板编码、券类型/三方券模板业务编码等对外可见编号统一改为数字。

## 变更

- `BusinessNoGenerator` 新增券模板数字编号生成，模板号使用 16 位数字校验号。
- 管理端新建普通优惠券模板时，`couponTemplateId/couponCode/recordId` 统一使用数字模板号。
- 管理端新建三方券模板时，`thirdPartyCouponId` 为空则自动生成数字号；传入非 12-16 位数字时返回业务错误。
- 后台自有券码生成的 `couponNo` 和自有 `exchangeCode` 使用数字券号；三方外部券码继续沿用供应商输入。
- 生产数据已清洗：普通券模板、promotion 模板、会员券实例、兑换码、CRM 发券记录、三方券模板/批次/券码及相关 JSON 引用都已替换为同一组数字映射。

## 影响接口

- `/api/admin-config/marketing/coupons/**`
- `/api/admin-config/marketing/coupon-codes/**`
- `/api/admin-config/marketing/third-party-coupons/**`
- `/api/admin-config/marketing/third-party-coupon-batches/**`
- 小程序券资产、领券、兑换、订单试算中读取的券模板号字段

## 兼容说明

- `couponType` 仍是业务类型枚举，如 `amount/gift/cash/exchange`，不改成数字。
- 前端展示和搜索这些编号时继续按字符串处理，不要转数值。
- 旧示例 `coupon_a18abc80c789442b99725e4be8d67cb1` 已清洗为数字模板号。

## 发布

- 待发布模块：`admin-config`、`promotion`
- 数据迁移：`V85__normalize_coupon_template_numbers.sql`
- 生产备份：`/tmp/hkp-coupon-template-cleanup-20260704-190158`
