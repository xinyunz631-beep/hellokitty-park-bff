# 管理端会员 K 币与活动币展示拆分

## 背景

会员工作台原来把 `cardBalanceCent` 标为“K币余额”。该字段实际是储蓄、活动币和卡币的账户总额，因此仅持有 228 元活动币的会员会被错误显示为 228 元 K 币。

## 接口变更

- `GET /api/admin-config/members/profiles`
- `GET /api/admin-config/members/profiles/{memberNo}`
- 响应顶层 `ProfileView` 新增：
  - `cardCoinBalanceCent`：K 币/卡币余额，单位分。
  - `activityBalanceCent`：活动币余额，单位分。
- 详情 `cardAssets[]` 同步新增上述两个字段。
- `cardBalanceCent/balanceCent` 保留用于兼容，语义明确为“账户总额”，不得再当作 K 币。
- 管理端鉴权、请求路径和请求参数不变。

## hkp-admin 处理

- K 币仅读取 `cardCoinBalanceCent`，活动币仅读取 `activityBalanceCent`。
- 不得从 `cardBalanceCent` 、`giftBalanceCent` 或其他兼容列推算 K 币。
- 页面同时展示“K币余额 / 活动币余额 / 账户总额 / 储蓄余额 / 冻结活动币”；旧“K币卡资产”总额文案改为“币账户资产”。
- 发布顺序：先发 `admin-config`，再发 `hkp-admin`；旧后端未提供拆分字段时显示 `-`，不做金额推算。

## 预期验收

- 仅有活动币 228 元、K 币 0 元的会员：显示 `K币 ¥0.00`、`活动币 ¥228.00`、`账户总额 ¥228.00`。
- 仅 `卡币账户` 金额进入 K 币，`活动币账户` 不得累加到 K 币展示。
- `admin-config` 主代码编译通过；`MemberAdminKcoinBalanceContractTest` 和 `MemberAdminMapperXmlTest` 2 个定向测试通过。
- `hkp-admin` `npm run build` 通过；独立 `tsc --noEmit` 仍被仓库已有的 Umi 导出类型和 `MarketingWorkspace.pendingReview` 错误阻断，本次新增代码已通过生产构建编译。
