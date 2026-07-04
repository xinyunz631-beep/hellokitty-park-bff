# 管理端会员档案详情字段与枚举展示补齐

## 背景

生产后台会员档案验证时发现，微信小程序注册会员在列表和详情中 `sourceChannel/sourceChannelDisplay` 为空；详情抽屉的渠道用户时间、券和券包业务单号、交易卡号、优惠金额、支付方式、状态、成长值和积分流水枚举展示不完整，导致页面出现 raw 枚举或空列。

样本：

- `15366055126`：`sourceChannel=null`、`sourceChannelDisplay=-`，但 `platform=WECHAT`。
- `MBRYA5XT3NEGJZ2PTRHY`：`iconUrl` 返回 `member-benefit-l1...png`，把权益图误当等级图。
- `13451896732`：交易记录 `cardNo/discountAmountCent/statusDisplay` 缺失，`type/source/payMethod` 为 raw 枚举；成长值和积分流水缺中文业务类型；`benefitRecords` 为空。

## 变更

### 后端

- `GET /api/admin-config/members/profiles` 和 `GET /api/admin-config/members/profiles/{memberNo}`：
  - `sourceChannel` 为空但 `platform=WECHAT` 且有渠道身份时，兜底返回 `miniProgram`，`sourceChannelDisplay=微信小程序`。
  - 等级 `iconUrl` 若命中误配的 `member-benefit-*` 图片，改为按 `levelCode + badgeColor` 生成稳定等级 SVG data URL，避免继续展示权益图。
- 会员详情子表字段补齐：
  - `channelUsers[]`：`joinedAt` 兜底 `createdAt`，`lastActiveAt` 兜底 `lastVisitAt/lastPaidAt/lastOrderAt/updatedAt/createdAt`，`appName=微信小程序`。
  - `couponHoldings[]`：新增 `issueSourceDisplay/businessTypeDisplay/businessNoDisplay`，业务单号从 `businessNo/bizNo/orderNo/used_order_no/lock_order_no/source_task_no` 兜底。
  - `couponPackages[]`：新增 `sourceDisplay/businessNo/businessNoDisplay/statusDisplay/packageStatusDisplay`，业务单号从券实例聚合。
  - `transactionRecords[]`：新增 `typeDisplay/sourceDisplay/discountAmountCent/payMethodDisplay/status/statusDisplay`，补 `cardNo`。
  - `growthRecords[]`：新增 `bizTypeDisplay/changeTypeDisplay/pointsStatusDisplay`。
  - `pointsRecords[]`：补 `cardNo/sourceDisplay/transactionType/transactionTypeDisplay/changeTypeDisplay`。
- 枚举展示统一补齐：
  - `MINI_PROGRAM/miniProgram` -> `微信小程序`
  - `WECHAT` 支付方式 -> `微信支付`
  - `ticketOrder/mallOrder/hotelOrder/manual_adjust` -> 对应中文业务类型
  - `increase/decrease` -> `增加/扣减`
  - `success/failed/processing` -> `成功/失败/处理中`

### 前端

- `hkp-admin` 会员工作台：
  - 小程序来源文案统一为 `微信小程序`。
  - 会员详情券包表格新增 `业务单号` 列。
  - TypeScript 类型补齐后端新增字段。

## 权益记录说明

`benefitRecords` 当前设计口径是 `crm_member_benefit.claim_records` 中匹配会员号的真实权益领取/发放/使用记录；不是“当前等级可享权益配置”。本次生产复核 `13451896732` 的详情响应 `benefitRecords=[]`，表示该会员暂无真实权益领取记录。当前等级权益配置仍由会员权益/等级配置页面展示。

## 验证

- 生产登录态复现：
  - `GET /api/admin-config/members/profiles?current=1&pageSize=10`：`15366055126` 当前生产返回 `sourceChannel=null/sourceChannelDisplay=-`，问题确认。
  - `GET /api/admin-config/members/profiles/MBRYA5XT3NEGJZ2PTRHY`：当前生产 `iconUrl=member-benefit-l1...png`，问题确认。
  - `GET /api/admin-config/members/profiles/MBRYZ3K6ES532DCTEVLY`：当前生产交易、成长值、积分、渠道用户字段缺口确认；`benefitRecords=[]`。
- 本地验证：
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile` 通过。
  - `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service -Dtest=MemberAdminRepositoryTest,MemberAdminMapperXmlTest -Dsurefire.failIfNoSpecifiedTests=false test` 被既有 testCompile 缺类阻断：`ShendaBillClient`、`InternalMiniProgramTicketController` 等旧测试依赖不存在。
  - `corepack yarn --ignore-engines typecheck` 通过；使用 `--ignore-engines` 是因为当前本机 Node 为 26，项目前端声明 `>=22 <23`。

## 发布

需要发布：

- 后端：`admin-config`
- 前端：`hkp-admin@feature/admin-business-platform`
