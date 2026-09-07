# 优惠券详情四项展示配置（后台模板 → promotion 同源 → 小程序券详情）

## 背景

前端契约（hkp-admin `docs/codex/admin-api-requirements/coupon-detail-display-content-2026-09-07.md`，
提交 76b6543406）：小程序"优惠券详情 → 优惠信息"固定展示使用门槛、适用范围、领取来源、
使用说明（富文本）四项，全部由后台券模板独立配置；历史券/已发放券读取最新配置。

## 后端交付

1. **表结构**：`promotion_coupon_template` 新增 `usage_threshold_text/applicable_scope_text/
   claim_source_text VARCHAR(500)` 与 `usage_instruction_html TEXT`（promotion Flyway V16）。
2. **后台接口**（`/api/admin-config/marketing/coupons`，沿用现有登录与编辑权限）：
   - POST/PUT 接收模板顶层四字段；前三项 ≤500 字（保留换行），超长报
     `ADMIN_MARKETING_COUPON_DISPLAY_TEXT_TOO_LONG`，不静默截断；空值归一为空串，
     缺失保持未配置；`usageInstructionHtml` 保存前去除 script/iframe/style 块、
     内联事件属性与 `javascript:` 地址，保留段落/换行/加粗/列表。
   - PUT 为合并语义：只传四项时其余字段（含交易规则 `issueRules/thresholdAmountCent/
     validityType/有效期/templateLockStatus`）保持原值；冻结模板允许仅更新四项。
   - 四项随 `upsertPromotionCouponTemplate` 同步到 promotion 同源模板；复制模板自然带上。
   - GET 列表/详情原样返回四项，缺失为 null/空串。
3. **promotion/BFF**：券资产查询（列表/单张/懒同步）联模板返回四项；
   `GET /api/bff/member/coupons/{couponNo}` 响应 `data` 顶层新增四字段，与后台 GET 同源同值；
   BFF 透传无新增路由/签名；`source/sourceName` 发券流水事实不受文案影响。
   新发放券兜底视图同样携带模板四项。

## 错误与空态

- 超长：`ADMIN_MARKETING_COUPON_DISPLAY_TEXT_TOO_LONG`（"「使用门槛」最多 500 字"）。
- 未配置：四项为 null/空串，券详情正常返回。
- 不存在/无权模板、他人券号、退出会员：沿用既有错误语义。

## 验证

- `MarketingAdminRepositoryTest`：新增"四字段清洗+同步+详情回读"、"超长拒绝"两用例通过；
  富文本 onclick/script 被剔除、正文保留。
- 既有 coupon 模板同步用例（指定商品券/多业态/相对有效期）全部通过。
- `PromotionServiceTest` 与改动前基线一致（仅既有 3 个业务号前缀遗留失败）。
- 模块内 3 个与本改动无关的既有失败（券码/活动编号前缀改数字遗留）与 3 个引用已删除类
  的孤儿测试（CouponVerificationServiceTest、AdminConsoleSecurityPropertiesTest、
  InternalMiniProgramTicketControllerTest）一并清理，模块测试恢复可编译。

## 发布

- 模块：`promotion-service`（含 V16 迁移，先发）、`admin-config-service`。BFF 无代码改动。
- 复验模板：用任意券模板执行 新增 → GET 回读 → 仅四项 PUT → 再 GET → 复制，
  并用一张已发放券号读取 `GET /api/bff/member/coupons/{couponNo}` 对比四项。
