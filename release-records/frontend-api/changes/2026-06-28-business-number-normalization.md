# 业务编号规则统一和历史券号会员号清洗

- 日期：2026-06-28
- 影响端：小程序、后端管理平台、核销端、后端服务
- 类型：编号格式调整/历史数据清洗/无新增接口路径
- 涉及模块：common、bff、order、promotion、member、admin-config

## 变更内容

1. 新生成订单号统一由公共 `BusinessNoGenerator` 生成。
   - 票务：`TKT + yyyyMMddHHmmssSSS + 节点2位 + 序列3位 + 校验1位`
   - 商城：`MAL + yyyyMMddHHmmssSSS + 节点2位 + 序列3位 + 校验1位`
   - 酒店：`HTL + yyyyMMddHHmmssSSS + 节点2位 + 序列3位 + 校验1位`
   - 兜底：`ORD + yyyyMMddHHmmssSSS + 节点2位 + 序列3位 + 校验1位`
2. 新生成券实例号统一为 `CP + 9位时间有序Base32 + 12位随机Base32 + 校验1位`。
3. 新生成会员编号统一为 `MBR + 16位随机Base32 + 校验1位`，不再使用历史 `MBR_` 下划线格式。
4. 新增 Flyway 迁移 `V68__normalize_coupon_and_member_numbers.sql`：
   - 清洗历史券号及其引用：CRM 券实例、发券收件人/流水、promotion 券实例、兑换码发券结果、预算流水、促销快照、订单已选券 JSON、新人礼券号 JSON、退款返券记录、核销记录。
   - 清洗历史会员编号及其引用：CRM 会员档案、统计、地址、券实例、发券收件人、管理端会员操作/成长/核销记录、票实例、新人礼、年卡、订单 userId、promotion userId、收藏、老会员绑定和手机号去重审计。
   - 不清洗历史 `orderNo`。

## 前端影响

- 无新增接口路径和字段。
- 前端不要写死旧格式长度、下划线或 `CP + 数字时间戳` 规则。
- 订单、券、会员相关搜索框和详情页应按字符串展示和提交，不做旧格式校验。
- 小程序提交 `selectedCouponNos` 时继续使用接口返回的 `couponNo` 原值。

## 验证建议

- 发布 `admin-config` 后确认迁移执行成功，历史 `couponNo` 和 `memberNo` 引用一致。
- 发布 `bff/order/promotion/member` 后新建票务、商城/酒店订单，确认新 `orderNo` 前缀和校验位格式。
- 新发券、K 币兑换发券、后台批量发券后确认 `couponNo` 为新 `CP` 格式。
- 新用户支付入账或会员中心建档后确认 `memberNo` 为新 `MBR` 格式且不含下划线。
