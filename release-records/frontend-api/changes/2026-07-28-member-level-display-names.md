# 会员等级展示名 L1/L2/L3 → 初级/中级/高级会员

## 变更说明

| 端 | 内容 |
| --- | --- |
| admin-config | 促销折扣详情/保存补齐 `memberLevelName`、`memberLevelDisplays`；运行态活动名后缀改为等级展示名 |
| promotion | 报价优惠名对历史 `-L1/-L2/-L3` 后缀做展示转换，无需重发活动即可对客生效 |
| hkp-admin | 促销折扣详情「适用人群 / 规则摘要」展示初级/中级/高级会员 |

## 字段

- `memberLevelCodes` 仍为编码 `L1/L2/L3`（表单回写不变）
- 新增只读展示字段 `memberLevelDisplays`：`初级会员/中级会员/高级会员`
- `memberLevelRules[].memberLevelName` 返回展示名

## 发布提示

- 待发布模块：`admin-config`、`promotion`、`hkp-admin`
- 发布后 C 端确认订单优惠名即可验证；后台详情无需重配活动
