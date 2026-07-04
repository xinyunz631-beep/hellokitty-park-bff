# 管理端/会员/券号业务编号数字化

## 背景

- 历史会员导出文件中的 `编号` 是老会员真实编号，新系统前期导入后被统一替换成 `MBR...` 字母编号，运营和客服侧不便识别。
- 会员新注册、后台补录、券号等对客/业务可见编号需要改为 12-16 位数字编号。
- 订单号仍按业务场景保留 `TKT/MAL/HTL/ORD` 前缀规则，不在本次调整范围内。

## 变更

- `BusinessNoGenerator.nextMemberNo(...)` 改为生成 16 位数字会员号：`渠道位 + yyMMdd + 节点位 + 7 位日内序列 + 校验位`。
- `BusinessNoGenerator.nextCouponNo()` 和非订单类 `nextTimeRandomNo(...)` 改为生成 16 位数字校验号。
- 管理后台会员补录/导入未传会员号时，使用数字会员号；导入行自带 `会员编号/会员号` 时继续沿用。
- 历史导入会员通过 `external_user_id = LEGACY:<历史编号>` 恢复为老系统原编号；非历史 `MBR...` 会员清洗为数字号。
- 券号、兑换码、券实例号及相关 JSON/文本引用清洗为数字号。

## 影响接口

- `/api/admin-config/members/profiles`
- `/api/admin-config/members/profiles/{memberNo}`
- `/api/bff/crm/profile`
- `/api/bff/crm/center`
- `/api/admin-config/marketing/member-coupon-assets/**`
- 其他按会员号或券号查询/展示的后台接口

## 兼容说明

- 历史会员号会沿用 Excel 中原始 `编号`，包括 `10000`、`LP...` 等历史值。
- 订单号生成规则不变，新订单仍按场景前缀区分：门票 `TKT`、商城 `MAL`、酒店 `HTL`。
- 前端不需要新增字段，但展示和搜索时应继续把会员编号、手机号、卡号都作为字符串处理，不要转数值。

## 发布

- 待发布模块：`admin-config`、`member`、`promotion`、`pay`
- 数据迁移：`V84__restore_legacy_member_numbers_and_numeric_coupon_codes.sql`
