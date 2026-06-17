# 管理后台会员 360 详情子表补齐

## 影响端

- 后端管理平台
- hkp-admin

## 涉及接口

- `GET /api/admin-config/members/profiles/{memberNo}`

## 变更类型

- 响应字段补充
- 真实数据源接入
- 无 mock 兜底

## 前端影响

会员档案详情 `ProfileView` 继续使用原路径，响应补充和修正以下 360 子表：

- `channelUsers`：来自 `crm_member_profile.platform/app_id/external_user_id`，仅返回脱敏 `openId/externalUserId`。
- `cardAssets`：补 `openStoreId/openStoreName/rechargeAmountTotalCent/rechargeTimesTotal/consumptionAmountTotalCent/consumptionTimesTotal/validUntil/stateUpdatedAt/pointsBalance/growthValue`。
- `transactionRecords`：来自 `park_order`，按 `memberNo` 和会员主表 `externalUserId` 匹配订单 `user_id/external_user_id`。
- `benefitRecords`：来自 `crm_member_benefit.claim_records` 中匹配当前 `memberNo` 的真实领取记录。
- `storedValueRecords`：来自 `admin_member_profile_operation_log` 的调账和余额清零操作。
- `cardStateRecords`：来自 `admin_member_profile_operation_log` 的冻结、解冻、挂失、作废、换开卡门店等卡状态操作。

无真实统计来源的卡累计充值和累计消费字段返回 `null`，前端不要按 `0` 展示；`rightsCards` 仍无独立权益卡资产事实表，继续返回真实空数组。

## 鉴权

- 管理端控制台登录态：`Authorization: Bearer <accessToken>`
- 仍由 admin-config 控制台鉴权和 API 权限层保护。

## 验证

- 本地执行 `~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过。
- UAT 发布后建议验证：
  - 匿名访问 `/api/admin-config/members/profiles/{memberNo}` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
  - 登录态访问有订单/操作日志的会员，详情包含 `channelUsers/transactionRecords/storedValueRecords/cardStateRecords`。
