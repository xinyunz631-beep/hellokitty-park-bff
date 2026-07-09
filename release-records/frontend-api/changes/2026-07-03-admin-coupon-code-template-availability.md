# 管理端券码绑定模板可用性校验

- 日期：2026-07-03
- 影响端：后端管理平台、hkp-admin
- 类型：行为修复、无新增路径
- 关联背景：后台券码生成时可选择未发布券模板，导致小程序兑换时被 promotion 过滤为“兑换码不存在、已使用或已过期”

## 涉及接口

| 端 | 方法 | 路径 | 变化 |
| --- | --- | --- | --- |
| 后端管理平台 | POST | `/api/admin-config/marketing/coupon-codes/generate` | 生成自有小程序兑换码前校验 `couponTemplateId` 必须指向已发布券模板 |
| 后端管理平台 | POST | `/api/admin-config/marketing/coupon-codes/import` | 导入三方券码前校验 `couponTemplateId` 必须指向已发布券模板 |

## 后端行为

- `couponTemplateId/templateId/templateNo` 缺失时返回业务错误 `ADMIN_MARKETING_COUPON_CODE_TEMPLATE_REQUIRED`。
- 模板不存在或未发布时返回业务错误 `ADMIN_MARKETING_COUPON_CODE_TEMPLATE_UNAVAILABLE`。
- 只有 `publishStatus=published` 或等价启用状态的券模板才会继续生成或导入券码并同步到 `promotion_coupon_exchange_code`。
- 券码记录里的 `couponTemplateName/couponType` 改为以后端模板记录为准，避免前端传入旧缓存或脏数据。

## 前端建议

- hkp-admin 的券码生成/导入弹窗建议只展示 `publishStatus=published` 的券模板，避免运营选择后提交失败。
- 后端已经做最终兜底，即使旧前端或手工请求传入未发布模板，也不会再生成无法兑换的券码。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`
- 使用临时 harness 执行 `MarketingAdminRepositoryTest` 券码生成/导入相关 6 个用例通过。
- 直接 Maven test 当前会被 admin-config 现有无关旧测试编译问题阻断，阻断项包括 `InternalMiniProgramTicketControllerTest`、`CouponVerificationServiceTest` 等引用已不存在类。
