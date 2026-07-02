# 管理端券码短兑换码与兑换会员展示

## 来源契约

- 前端源：`hkp-admin@feature/admin-business-platform:docs/codex`
- 前端提交：`f812ae7e5f92ac430ab27b9b4cdefd364b2aef76`
- 契约文件：`docs/codex/admin-api-requirements/coupon-code-console-display-and-member-phone-2026-07-02.md`

## 涉及接口

| 端 | 接口 | 变化 |
| --- | --- | --- |
| 后端管理平台 | GET `/api/admin-config/marketing/coupon-codes` | 列表/详情返回 `couponNo/exchangeCode/exchangeCodeDisplay/legacyExchangeCode/exchangeCodeGeneratedAt/exchangeStatus/exchangeMemberNo/exchangeMemberName/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo/issuedCouponNos` |
| 后端管理平台 | POST `/api/admin-config/marketing/coupon-codes/generate` | 新生成自有码使用 8 位短 `exchangeCode` 供前端复制和小程序兑换；`couponNo` 仅作为内部台账号 |
| 后端管理平台 | POST `/api/admin-config/marketing/coupon-codes/import` | 三方导入保留外部码，不强制改写为内部 `couponNo`；响应回显 `externalCouponNo/exchangeCode/exchangeCodeDisplay` |
| 小程序 | POST `/api/bff/promotion/coupons/exchange` | 路径和入参不变；兑换码提交会去空格、去连字符并转大写后匹配 |

## 字段语义

- `couponNo`：后台内部台账号，不再要求作为用户可复制兑换码。
- `exchangeCode`：用户输入/运营复制的兑换码。后台新生成自有码固定 8 位，由 6 个大写字母和 2 个数字随机排序组成，排除 `O/I/0/1`。
- `exchangeCodeDisplay`：展示用兑换码，当前默认等于 `exchangeCode`。
- `legacyExchangeCode`：历史长码或内部 `couponNo`，用于排查和兼容历史数据。
- `exchangeMemberPhone`：已兑换会员手机号，管理端响应按现有脱敏规则输出。
- `issuedCouponNo/issuedCouponNos`：兑换成功后实际发出的会员券号。

## 前端影响

- 管理端券码列表、批次详情和复制按钮应优先使用 `exchangeCodeDisplay || exchangeCode`。
- 不要再把新生成记录的 `couponNo` 当作用户可见兑换码；`couponNo` 仅用于内部查询和排障。
- 关键字搜索可覆盖内部号、短兑换码、历史长码、外部券码、发出券号、兑换会员号和手机号。
- 小程序兑换页继续提交 `{ "exchangeCode": "..." }`，大小写、空格和连字符差异由后端归一化。

## 鉴权边界

- 管理端 `/api/admin-config/marketing/coupon-codes/**` 仍走管理端登录和营销权限控制。
- 小程序 `/api/bff/promotion/coupons/exchange` 仍需登录和签名，当前用户身份只来自 token。

## 发布与验证

- 待发布模块：`admin-config`、`promotion`。
- 本地验证：
  - `hellokitty-park-admin-config-service -am -DskipTests compile`
  - `hellokitty-park-promotion-service -am -DskipTests compile`
- 定向测试已补断言，但当前仓库既有 `testCompile` 缺类会阻断执行；待测试编译缺口修复后复跑：
  - `MarketingAdminRepositoryTest#generateCodesCreatesShortExchangeCodeSeparateFromInternalCouponNo`
  - `PromotionServiceTest#exchangeCouponShouldNormalizeSubmittedExchangeCode`
