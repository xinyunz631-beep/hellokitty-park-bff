# 后端管理平台 API 全量清单

## 基线

- 基线日期：2026-06-09
- 来源模块：`hellokitty-park-admin-config-service`
- 来源代码：`src/main/java/com/example/hellokitty/adminconfig/controller`
- 代码内 Path：`/api/admin-config/...`
- UAT 基础地址：`https://hellokitty-uat.yoursite.xin`

说明：

- 本清单面向后端管理平台前端。
- `admin-config` 服务当前负责 CMS 资源位、购票菜单、票务中心、商城中心、营销中心、酒店中心、会员中心、CRM 配置、促销增量发布、小程序广告等配置接口。
- 服务侧不使用小程序 BFF 的 JWT 和签名规则；管理端使用 `POST /api/admin-config/auth/login` 返回的控制台 `accessToken`。
- 除图形验证码、登录、刷新、健康检查和 Swagger 文档外，`/api/admin-config/**` 均要求 `Authorization: Bearer <accessToken>`。
- 已配置 `permissionType=API` 且 `apiMethod/apiPath` 匹配的接口，会继续校验当前账号角色拥有对应 API 权限；超级管理员跳过 API 权限校验。
- UAT 已通过 Nginx 将 `/api/admin-config/` 同源代理到 `admin-config` 服务，管理平台前端直接使用相对路径调用。
- 8086 直连地址仅用于服务器运维排查，不作为前端配置或公网调用地址。
- 管理端登录态写操作产生的业务操作人统一展示为 `账号编号/登录名`；前端请求体里的 `operator` 仅作为兼容字段，后端优先使用控制台登录人。

## 通用响应

```json
{
  "success": true,
  "code": "OK",
  "message": "success",
  "data": {}
}
```

## 接口清单

### 控制台认证

| 模块 | 方法 | Path | 鉴权 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- | --- |
| 认证 | GET | `/api/admin-config/auth/captcha` | 公开 | 无 | `AdminConsoleCaptchaResponse` | 登录页获取图形验证码，返回 `captchaKey` 和 PNG Base64 图片 |
| 认证 | POST | `/api/admin-config/auth/login` | 公开 | `AdminConsoleLoginRequest` | `AdminConsoleTokenResponse` | 后台账号、密码和图形验证码登录，返回 `accessToken`、`refreshToken` 和当前账号角色权限 |
| 核销认证 | POST | `/api/admin-config/verifier/auth/login` | 公开 | `VerifierLoginRequest` | `AdminConsoleTokenResponse` | 商米核销 App 使用账号密码登录，不要求图形验证码，但账号必须拥有启用的 `VERIFIER_OPERATOR` 角色 |
| 认证 | POST | `/api/admin-config/auth/refresh` | 公开 | `AdminConsoleRefreshRequest` | `AdminConsoleTokenResponse` | 使用 `refreshToken` 轮换新的 `accessToken` 和 `refreshToken` |
| 认证 | POST | `/api/admin-config/auth/logout` | 登录 | `AdminConsoleLogoutRequest?` | `null` | 当前 `accessToken` 立即失效，可选同时失效 `refreshToken` |
| 认证 | GET | `/api/admin-config/auth/me` | 登录 | 无 | `AdminAccessSessionView` | 查询当前登录账号、角色编码和权限资源；认证初始化和菜单过滤使用 |
| 认证 | POST | `/api/admin-config/auth/password/change` | 登录 | `AdminConsolePasswordChangeRequest` | `null` | 当前账号校验原密码后修改本人密码 |
| 认证 | PUT | `/api/admin-config/auth/me/profile` | 登录 | `AdminConsoleProfileUpdateRequest` | `AdminAccessAccountView` | 当前账号更新展示名称、手机号和邮箱 |

### 鉴权规则

| 场景 | 前端处理 | 服务端错误码 |
| --- | --- | --- |
| 未登录访问 `/api/admin-config/**` 保护接口 | 先调用登录接口，后续请求带 `Authorization: Bearer <accessToken>` | `401 ADMIN_AUTH_TOKEN_MISSING` |
| 登录验证码缺失、过期或错误 | 调用 `/api/admin-config/auth/captcha` 刷新验证码，重新提交 `captchaKey` 和 `captchaCode` | `400 ADMIN_AUTH_CAPTCHA_REQUIRED`、`400 ADMIN_AUTH_CAPTCHA_EXPIRED`、`400 ADMIN_AUTH_CAPTCHA_INVALID` |
| accessToken 过期或非法 | 用 `refreshToken` 调 `/api/admin-config/auth/refresh` 轮换；刷新失败则重新登录 | `401 ADMIN_AUTH_TOKEN_EXPIRED`、`401 ADMIN_AUTH_TOKEN_INVALID` |
| accessToken 已登出 | 清理本地登录态，重新登录 | `401 ADMIN_AUTH_TOKEN_LOGGED_OUT` |
| 账号禁用、锁定或已删除 | 清理本地登录态，提示联系管理员 | `401 ADMIN_AUTH_ACCOUNT_DISABLED`、`401 ADMIN_AUTH_ACCOUNT_NOT_FOUND` |
| 核销 App 账号未分配核销操作员角色 | 在账号管理中分配 `VERIFIER_OPERATOR` 角色后重新登录 | `400 ADMIN_AUTH_VERIFIER_ROLE_REQUIRED` |
| 有匹配 API 权限定义但当前账号角色未授权 | 隐藏对应菜单/按钮或提示无权限 | `403 ADMIN_AUTH_ACCESS_DENIED` |
| 本人修改密码时原密码错误或两次新密码不一致 | 停留在当前表单并提示用户修正 | `400 ADMIN_AUTH_CURRENT_PASSWORD_INVALID`、`400 ADMIN_AUTH_PASSWORD_CONFIRM_MISMATCH` |
| 非 `ALL` 数据权限账号访问其他账号或其他人的治理日志 | 隐藏跨账号查询入口，默认只查询本人数据 | `400 ADMIN_ACCESS_DATA_SCOPE_DENIED` |

前端必须保存并发送：

- 登录前先调用 `/api/admin-config/auth/captcha`，把返回的 `imageBase64` 渲染为图片，把 `captchaKey` 暂存在登录表单状态。
- 调用 `/api/admin-config/auth/login` 时提交 `username`、`password`、`captchaKey`、`captchaCode`；验证码一次性消费，登录失败后应刷新验证码。
- 商米核销 App 调用 `/api/admin-config/verifier/auth/login`，只提交 `username`、`password`，不得使用后台控制台登录接口绕过角色限制。
- Header：`Authorization: Bearer <accessToken>`
- 本地会话字段：`accessToken`、`expiresIn`、`refreshToken`、`refreshExpiresIn`、`user.account`、`user.roles`、`user.permissions`
- `user.permissions` 返回完整权限资源，前端优先用 `permissionType=MENU` 的 `routePath/component/icon/sortOrder/visible` 生成或过滤后台菜单；只拥有业务角色的账号不能展示未绑定的菜单入口。
- 控制台接口不需要 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`

### 内置菜单和权限资源

`user.permissions` 和 `/api/admin-config/access/permissions/tree` 返回同一套权限资源。前端按 `permissionType` 使用：

- `MENU`：生成一级菜单、二级页面菜单和路由。
- `BUTTON`：控制页面内新增、编辑、删除、发布、刷新等按钮。
- `API`：后端用于接口鉴权，`visible=false`，前端通常不展示。

| 一级菜单 | 二级页面 | 页面权限编码 | 主要按钮权限 | API 权限范围 |
| --- | --- | --- | --- | --- |
| 工作台 | 服务概览 | `DASHBOARD_OVERVIEW` | `DASHBOARD_OVERVIEW_REFRESH` | `API_ADMIN_STATUS_READ`、`API_ADMIN_DEFAULTS_READ` |
| 内容配置 | CMS 资源位 | `CONTENT_CMS_RESOURCE` | `CONTENT_CMS_RESOURCE_CREATE`、`CONTENT_CMS_RESOURCE_EDIT`、`CONTENT_CMS_RESOURCE_DELETE` | `API_ADMIN_CMS_RESOURCE_READ`、`API_ADMIN_CMS_RESOURCE_WRITE`、`API_ADMIN_CMS_RESOURCE_DELETE` |
| 内容配置 | 小程序广告 | `CONTENT_MINI_PROGRAM_AD` | `CONTENT_MINI_PROGRAM_AD_CREATE`、`CONTENT_MINI_PROGRAM_AD_EDIT`、`CONTENT_MINI_PROGRAM_AD_STATUS`、`CONTENT_MINI_PROGRAM_AD_SORT`、`CONTENT_MINI_PROGRAM_AD_DELETE` | `API_ADMIN_MINI_PROGRAM_AD_READ`、`API_ADMIN_MINI_PROGRAM_AD_CREATE`、`API_ADMIN_MINI_PROGRAM_AD_UPDATE`、`API_ADMIN_MINI_PROGRAM_AD_STATUS`、`API_ADMIN_MINI_PROGRAM_AD_DELETE` |
| 内容配置 | 购票列表 | `CONTENT_PURCHASE_MENU` | `CONTENT_PURCHASE_MENU_CREATE`、`CONTENT_PURCHASE_MENU_EDIT`、`CONTENT_PURCHASE_MENU_DELETE` | `API_ADMIN_PURCHASE_MENU_READ`、`API_ADMIN_PURCHASE_MENU_WRITE`、`API_ADMIN_PURCHASE_MENU_DELETE` |
| 内容配置 | 共用图片上传 | 无独立页面 | 复用对应配置页新增、编辑按钮权限 | `API_ADMIN_FILE_IMAGE_UPLOAD` |
| 票务中心 | 票务商品 | `TICKET_PRODUCT` | `TICKET_PRODUCT_CREATE`、`TICKET_PRODUCT_EDIT`、`TICKET_PRODUCT_STATUS` | `API_ADMIN_TICKET_READ`、`API_ADMIN_TICKET_PRODUCT_CREATE`、`API_ADMIN_TICKET_PRODUCT_UPDATE`、`API_ADMIN_TICKET_PRODUCT_STATUS` |
| 票务中心 | 库存日历 | `TICKET_INVENTORY` | `TICKET_INVENTORY_EDIT` | `API_ADMIN_TICKET_READ`、`API_ADMIN_TICKET_INVENTORY_UPDATE` |
| 票务中心 | 票码实例 | `TICKET_INSTANCE` | 后续补作废、补发按钮权限 | `API_ADMIN_TICKET_INSTANCE_READ`、`API_ADMIN_TICKET_INSTANCE_DETAIL`、`API_ADMIN_TICKET_INSTANCE_VOID`、`API_ADMIN_TICKET_INSTANCE_RESEND` |
| 票务中心 | 票种规则 | `TICKET_RULE` | 复用票务商品编辑权限 | `API_ADMIN_TICKET_READ` |
| 票务中心 | 发布审核 | `TICKET_AUDIT` | `TICKET_PRODUCT_STATUS` | `API_ADMIN_TICKET_READ`、`API_ADMIN_TICKET_PRODUCT_STATUS` |
| 商城中心 | 商城商品 | `MALL_PRODUCT` | `MALL_PRODUCT_CREATE`、`MALL_PRODUCT_EDIT`、`MALL_PRODUCT_STATUS` | `API_ADMIN_MALL_READ`、`API_ADMIN_MALL_CREATE`、`API_ADMIN_MALL_UPDATE`、`API_ADMIN_MALL_STATUS` |
| 商城中心 | 商城分类 | `MALL_CATEGORY` | `MALL_CATEGORY_EDIT` | `API_ADMIN_MALL_READ`、`API_ADMIN_MALL_CREATE`、`API_ADMIN_MALL_UPDATE` |
| 商城中心 | 搜索推荐 | `MALL_RECOMMENDATION` | `MALL_RECOMMENDATION_EDIT` | `API_ADMIN_MALL_READ`、`API_ADMIN_MALL_CREATE`、`API_ADMIN_MALL_UPDATE` |
| 商城中心 | 赠品规则 | `MALL_GIFT` | `MALL_GIFT_EDIT` | `API_ADMIN_MALL_READ`、`API_ADMIN_MALL_CREATE`、`API_ADMIN_MALL_UPDATE` |
| 商城中心 | 库存配送 | `MALL_INVENTORY` | `MALL_INVENTORY_EDIT` | `API_ADMIN_MALL_READ`、`API_ADMIN_MALL_UPDATE` |
| 营销中心 | 活动 | `MARKETING_CAMPAIGN` | `MARKETING_CAMPAIGN_EDIT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_UPDATE` |
| 营销中心 | 优惠券模板 | `MARKETING_COUPON` | `MARKETING_COUPON_EDIT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_UPDATE` |
| 营销中心 | 券包 | `MARKETING_COUPON_PACKAGE` | `MARKETING_PACKAGE_EDIT`、`MARKETING_PACKAGE_GRANT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_UPDATE` |
| 营销中心 | 券批次 | `MARKETING_COUPON_BATCH` | `MARKETING_BATCH_EDIT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_OPERATION` |
| 营销中心 | 券码 | `MARKETING_COUPON_CODE` | `MARKETING_CODE_OPERATION` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_OPERATION` |
| 营销中心 | 三方券库存 | `MARKETING_THIRD_PARTY_COUPON` | `MARKETING_THIRD_PARTY_COUPON_EDIT`、`MARKETING_THIRD_PARTY_COUPON_BATCH` | `API_ADMIN_MARKETING_THIRD_PARTY_COUPON_READ`、`API_ADMIN_MARKETING_THIRD_PARTY_COUPON_WRITE`、`API_ADMIN_MARKETING_THIRD_PARTY_COUPON_OPERATION`、`API_ADMIN_MARKETING_THIRD_PARTY_COUPON_EXPORT` |
| 营销中心 | 领券活动 | `MARKETING_CLAIM_ACTIVITY` | `MARKETING_CLAIM_OPERATION` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_OPERATION` |
| 营销中心 | 发券任务 | `MARKETING_ISSUE_TASK` | `MARKETING_TASK_OPERATION` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_OPERATION` |
| 营销中心 | 人群分组 | `MARKETING_SEGMENT` | `MARKETING_SEGMENT_EDIT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE` |
| 营销中心 | 预算与核销 | `MARKETING_BUDGET` | 无 | `API_ADMIN_MARKETING_READ` |
| 营销中心 | 互斥规则 | `MARKETING_MUTEX` | `MARKETING_MUTEX_EDIT` | `API_ADMIN_MARKETING_READ`、`API_ADMIN_MARKETING_CREATE`、`API_ADMIN_MARKETING_UPDATE` |
| 酒店中心 | 酒店资料 | `HOTEL_PROFILE` | `HOTEL_PROFILE_CREATE`、`HOTEL_PROFILE_EDIT`、`HOTEL_PROFILE_STATUS` | `API_ADMIN_HOTEL_READ`、`API_ADMIN_HOTEL_CREATE`、`API_ADMIN_HOTEL_UPDATE`、`API_ADMIN_HOTEL_STATUS` |
| 酒店中心 | 房型套餐 | `HOTEL_ROOM` | `HOTEL_ROOM_CREATE`、`HOTEL_ROOM_EDIT`、`HOTEL_ROOM_STATUS` | `API_ADMIN_HOTEL_READ`、`API_ADMIN_HOTEL_CREATE`、`API_ADMIN_HOTEL_UPDATE`、`API_ADMIN_HOTEL_STATUS` |
| 酒店中心 | 房态库存 | `HOTEL_INVENTORY` | `HOTEL_INVENTORY_EDIT` | `API_ADMIN_HOTEL_READ`、`API_ADMIN_HOTEL_UPDATE` |
| 酒店中心 | 入住规则 | `HOTEL_RULE` | `HOTEL_RULE_CREATE`、`HOTEL_RULE_EDIT`、`HOTEL_RULE_STATUS` | `API_ADMIN_HOTEL_READ`、`API_ADMIN_HOTEL_CREATE`、`API_ADMIN_HOTEL_UPDATE`、`API_ADMIN_HOTEL_STATUS` |
| 会员中心 | 会员档案 | `MEMBER_PROFILE` | `MEMBER_PROFILE_OPERATION` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_OPERATION`、`API_ADMIN_MEMBER_EXPORT_CREATE`、`API_ADMIN_MEMBER_EXPORT_TASK_READ`、`API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD` |
| 会员中心 | 会员批量导入 | `MEMBER_IMPORT` | 无 | `API_ADMIN_MEMBER_IMPORT_UPLOAD`、`API_ADMIN_MEMBER_IMPORT_SUBMIT`、`API_ADMIN_MEMBER_IMPORT_READ` |
| 会员中心 | 导出记录 | `MEMBER_EXPORT` | 无 | `API_ADMIN_MEMBER_EXPORT_CREATE`、`API_ADMIN_MEMBER_EXPORT_TASK_READ`、`API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD` |
| 会员中心 | 会员黑名单 | `MEMBER_BLACKLIST` | `MEMBER_PROFILE_OPERATION` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_OPERATION` |
| 会员中心 | 变更记录 | `MEMBER_CHANGE_RECORD` | 无 | `API_ADMIN_MEMBER_READ` |
| 会员中心 | 会员权益 | `MEMBER_BENEFIT` | `MEMBER_BENEFIT_EDIT`、`MEMBER_BENEFIT_GRANT` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_UPDATE` |
| 会员中心 | 等级积分 | `MEMBER_LEVEL` | `MEMBER_LEVEL_EDIT` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_UPDATE` |
| 会员中心 | 成长值方案 | `MEMBER_GROWTH` | `MEMBER_GROWTH_EDIT` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_UPDATE`、`API_ADMIN_MEMBER_OPERATION` |
| 会员中心 | 会员方案 | `MEMBER_SCHEME` | 无 | `API_ADMIN_MEMBER_SCHEME_READ`、`API_ADMIN_MEMBER_SCHEME_WRITE`、`API_ADMIN_MEMBER_SCHEME_UPDATE` |
| 会员中心 | 会员码 | `MEMBER_CODE` | 无 | `API_ADMIN_MEMBER_READ` |
| 会员中心 | 地址视图 | `MEMBER_ADDRESS` | 无 | `API_ADMIN_MEMBER_READ` |
| 会员中心 | 会员功能入口 | `MEMBER_ENTRY_ITEM` | `MEMBER_ENTRY_ITEM_EDIT` | `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_UPDATE` |
| 订单中心 | 订单列表 | `ORDER_LIST` | 无 | `API_ADMIN_ORDER_READ` |
| 订单中心 | 退款售后 | `ORDER_AFTERSALE` | `ORDER_AFTERSALE_AUDIT` | `API_ADMIN_ORDER_READ`、`API_ADMIN_ORDER_OPERATION` |
| 订单中心 | 物流处理 | `ORDER_LOGISTICS` | `ORDER_LOGISTICS_EDIT` | `API_ADMIN_ORDER_READ`、`API_ADMIN_ORDER_OPERATION` |
| 订单中心 | 评价审核 | `ORDER_REVIEW` | `ORDER_REVIEW_AUDIT` | `API_ADMIN_ORDER_READ`、`API_ADMIN_ORDER_OPERATION` |
| 订单中心 | 财务风控 | `ORDER_FINANCE_RISK` | 后续补风险处理按钮权限 | `API_ADMIN_ORDER_RISK_READ`、`API_ADMIN_ORDER_RISK_UPDATE`、`API_ADMIN_ORDER_EXPORT`、`API_ADMIN_ORDER_EXPORT_TASK_READ`、`API_ADMIN_ORDER_EXPORT_TASK_DOWNLOAD` |
| 数据分析 | 实时分析 | `ANALYTICS_REALTIME` | 无 | `API_ADMIN_ANALYTICS_READ` |
| 数据分析 | 转化漏斗 | `ANALYTICS_FUNNEL` | 无 | `API_ADMIN_ANALYTICS_READ` |
| 数据分析 | 会员洞察 | `ANALYTICS_MEMBER` | 无 | `API_ADMIN_ANALYTICS_READ` |
| CRM 配置 | 会员等级 | `CRM_LEVEL` | `CRM_LEVEL_CREATE`、`CRM_LEVEL_EDIT`、`CRM_LEVEL_DELETE` | `API_ADMIN_CRM_LEVEL_READ`、`API_ADMIN_CRM_LEVEL_WRITE`、`API_ADMIN_CRM_LEVEL_DELETE` |
| CRM 配置 | 会员权益 | `CRM_BENEFIT` | `CRM_BENEFIT_CREATE`、`CRM_BENEFIT_EDIT`、`CRM_BENEFIT_DELETE` | `API_ADMIN_CRM_BENEFIT_READ`、`API_ADMIN_CRM_BENEFIT_WRITE`、`API_ADMIN_CRM_BENEFIT_DELETE` |
| CRM 配置 | 会员功能入口 | `CRM_ENTRY_ITEM` | `CRM_ENTRY_ITEM_CREATE`、`CRM_ENTRY_ITEM_EDIT`、`CRM_ENTRY_ITEM_DELETE` | `API_ADMIN_CRM_ENTRY_ITEM_READ`、`API_ADMIN_CRM_ENTRY_ITEM_WRITE`、`API_ADMIN_CRM_ENTRY_ITEM_DELETE` |
| 促销配置 | 促销发布 | `PROMOTION_PUBLISH` | `PROMOTION_PUBLISH_EXECUTE` | `API_ADMIN_PROMOTION_PUBLISH_WRITE` |
| 账号权限管理 | 账号管理 | `ACCESS_ACCOUNT` | `ACCESS_ACCOUNT_CREATE`、`ACCESS_ACCOUNT_EDIT`、`ACCESS_ACCOUNT_DELETE`、`ACCESS_ACCOUNT_RESET_PASSWORD` | `API_ADMIN_ACCESS_ACCOUNT_READ`、`API_ADMIN_ACCESS_ACCOUNT_WRITE`、`API_ADMIN_ACCESS_ACCOUNT_DELETE` |
| 账号权限管理 | 角色管理 | `ACCESS_ROLE` | `ACCESS_ROLE_CREATE`、`ACCESS_ROLE_EDIT`、`ACCESS_ROLE_DELETE` | `API_ADMIN_ACCESS_ROLE_READ`、`API_ADMIN_ACCESS_ROLE_WRITE`、`API_ADMIN_ACCESS_ROLE_DELETE` |
| 账号权限管理 | 权限资源 | `ACCESS_PERMISSION` | `ACCESS_PERMISSION_CREATE`、`ACCESS_PERMISSION_EDIT`、`ACCESS_PERMISSION_DELETE` | `API_ADMIN_ACCESS_PERMISSION_READ`、`API_ADMIN_ACCESS_PERMISSION_WRITE`、`API_ADMIN_ACCESS_PERMISSION_DELETE` |
| 账号权限管理 | 后台治理 | `ACCESS_GOVERNANCE` | `ACCESS_GOVERNANCE_AUDIT`、`ACCESS_GOVERNANCE_LOGIN` | `API_ADMIN_ACCESS_GOVERNANCE_READ`、`API_ADMIN_ACCESS_AUDIT_READ` |
| 系统设置 | 通用系统配置 | `SYSTEM_CONFIG` | `SYSTEM_CONFIG_EDIT` | `API_ADMIN_SYSTEM_CONFIG_READ`、`API_ADMIN_SYSTEM_CONFIG_CREATE`、`API_ADMIN_SYSTEM_CONFIG_UPDATE`、`API_ADMIN_CONSTANT_READ`、`API_ADMIN_CONSTANT_CREATE`、`API_ADMIN_CONSTANT_UPDATE`、`API_ADMIN_CONSTANT_DELETE`、`API_ADMIN_EXPORT_CENTER_READ`、`API_ADMIN_EXPORT_CENTER_RETRY` |

一级菜单编码：`DASHBOARD`、`CONTENT`、`TICKET`、`MALL`、`MARKETING`、`HOTEL`、`MEMBER`、`ORDER_CENTER`、`ANALYTICS`、`CRM`、`PROMOTION`、`ACCESS`。`SUPER_ADMIN` 默认拥有全部启用权限资源。

### 基础接口

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 基础 | GET | `/api/admin-config/status` | 无 | `ModuleStatus` | 后台配置服务状态 |
| 基础 | GET | `/api/admin-config/defaults` | 无 | `AdminConfigSnapshot` | 后台默认配置快照 |

### 管理平台兼容工作台

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 业务域摘要 | GET | `/api/admin-config/domains/summary` | 无 | `List<DomainSummary>` | 管理端工作台和模块页使用的业务域入口摘要；旧路径 `/api/domains/summary` 继续兼容 |
| 发布状态 | GET | `/api/admin-config/domains/publish-statuses` | 无 | `List<PublishStatusOption>` | 管理端统一发布生命周期枚举；旧路径 `/api/domains/publish-statuses` 继续兼容 |
| 工作台概览 | GET | `/api/admin-config/dashboard/overview` | 无 | `DashboardOverview` | 管理端首页总览按当日窗口聚合订单、收入、入园、待办和模块健康度；`trafficTrend` 固定返回 24 小时 x 2 类目，`channelOrders` 固定返回门票、酒店、商城、餐饮、POS线下、后台录入等场景渠道，`businessRevenue` 固定维度零填充；`attractionRanks` 为当日票务项目核销排行，返回 `verificationCount/verifiedTickets/lastVerifiedAt`，旧路径 `/api/dashboard/overview` 继续兼容 |
| 模块记录 | GET | `/api/admin-config/modules/{moduleKey}/records` | path `moduleKey`，query `keyword?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<BusinessRecord>` | 管理端模块扩展记录列表；旧路径 `/api/modules/{moduleKey}/records` 继续兼容 |
| 模块记录 | POST | `/api/admin-config/modules/{moduleKey}/records` | path `moduleKey`，JSON `BusinessRecord` 部分字段 | `BusinessRecord` | 新增模块扩展记录，保存到系统配置 tasks 快照；旧路径 `/api/modules/{moduleKey}/records` 继续兼容 |

### 文件上传

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 文件 | POST | `/api/admin-config/files/images` | `multipart/form-data`，文件字段 `file` | `AdminFileUploadResponse` | 上传 JPEG、PNG、GIF、WebP 图片，最大 10MB，返回可直接保存到 CMS、购票或 CRM 配置的 `/ng/` 完整 URL |

上传规则：

- 必须携带 `Authorization: Bearer <accessToken>`。
- 请求 `Content-Type` 必须为 `multipart/form-data`，文件字段名固定为 `file`。
- 服务端根据文件内容魔数识别类型，不信任客户端扩展名和 `Content-Type`。
- 文件按 `yyyy/MM/dd/随机文件名` 保存，不覆盖同名文件。
- UAT 文件写入 `/opt/hellokitty-park/static/ng`，由 Nginx 的 `/ng/` 路径公开读取。
- 生产若为双机部署且继续使用本地 NG 目录，必须保证两台承接 `/ng/` 的服务器共享或同步 `/opt/hellokitty-park/static/ng`；否则图片或导出文件在单机生成后，静态下载请求落到另一台会 404。
- 前端上传成功后使用响应中的 `url` 回填 `imageUrl`、`mobileImageUrl` 等业务字段。

### 商米核销

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 核销 | POST | `/api/admin-config/coupon-verifications/verify` | `VerifyCouponRequest` | `CouponVerificationResponse` | 抢占 CRM 券码处理权后，本地标记券码已使用，并通过 `thirdparty-service` 上报深大券订单 |
| 核销记录 | GET | `/api/admin-config/coupon-verifications` | query `deviceNo`, `page=1`, `pageSize=100` | `List<CouponVerificationResponse>` | 查询指定设备号的核销记录，单页最大 100 条 |
| 票码核销 | POST | `/api/admin-config/ticket-verifications/verify` | `VerifyCouponRequest` | `CouponVerificationResponse` | 核销快速通自产票码，并同步 `admin_ticket_instance`、`park_order_fulfillment`、`park_order` 的状态 |
| 票码核销记录 | GET | `/api/admin-config/ticket-verifications` | query `deviceNo`, `page=1`, `pageSize=100` | `List<CouponVerificationResponse>` | 查询指定设备号的快速通票码核销记录，单页最大 100 条 |

核销规则：

- 核销和记录接口是设备直连公开接口，不要求 `Authorization`。
- APK 必须提交设备编号；记录接口缺少 `deviceNo` 返回 `ADMIN_COUPON_DEVICE_NO_MISSING`。
- 同一券码仅允许一条成功记录；成功后再次提交返回 `ADMIN_COUPON_ALREADY_VERIFIED`。
- 正在处理的券码返回 `ADMIN_COUPON_VERIFICATION_BUSY`；失败记录允许再次提交重试。
- APK 只提交券码和设备编号；设备号即交易员展示名，不再要求商米核销登录。
- APK 只核销小程序 CRM 券：后端从 `admin_marketing_coupon_code` 读取券金额，按实际抵扣金额生成深大券订单；不调用智游宝。
- 深大券订单上报失败时，核销记录仍按 CRM 本地核销成功返回，`message` 会包含“深大券订单待补偿”；后台补偿链路继续处理三方失败。
- 快速通自产票码走 `/api/admin-config/ticket-verifications/**`，同样是设备直连公开接口，但它只核销本地票码实例，不写 CRM 券核销表，也不调用智游宝或深大。
- 快速通票码核销成功后，服务端会同时更新 `admin_ticket_instance`、`admin_ticket_instance_operation_log`、`park_order_fulfillment`、`park_order`，确保小程序订单详情和后台票码实例状态一致。

### 深大商城库存同步

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 库存同步 | POST | `/api/xxl-job/shenda/mall-inventory/sync` | query `methodName?` | `ShendaMallInventorySyncResult` | 手动触发深大商城商品库存同步；默认调用申达真实 METHOD `getStorageCountInfo`，旧 `MALL_GOODS_STOCK_QUERY` 会兼容映射；酒店房态默认禁用 |

同步规则：

- 生产调度建议每天凌晨触发，接口也可手动调用做 UAT 验证。
- 手工参数支持 `mall=getStorageCountInfo,storage=001041,hotel=disabled`；不传时使用 `shenda.inventory-sync.*` 配置。
- 只更新库存字段，不覆盖商品标题、图片、价格、上下架、渠道和运营配置。
- 仅匹配本地已存在商品或库存行；无法匹配的深大商品计入 `skippedCount`，不自动创建商品。
- 返回商城/酒店各自的 methodName、fetchedCount、matchedCount、updatedCount、skippedCount，前端或运维可用于判断本次同步效果。

### 账号权限管理

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 账号 | GET | `/api/admin-config/access/accounts` | query `keyword?`, `status?`, `roleCode?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminAccessAccountView>` | 分页查询后台账号 |
| 账号 | GET | `/api/admin-config/access/accounts/{accountNo}` | path `accountNo` | `AdminAccessAccountView` | 查询账号详情和已分配角色 |
| 账号 | POST | `/api/admin-config/access/accounts` | `AdminAccessAccountUpsertRequest` | `AdminAccessAccountView` | 新增或更新账号，并同步角色关系 |
| 账号 | POST | `/api/admin-config/access/accounts/{accountNo}/password/reset` | `AdminAccessPasswordResetRequest` | `null` | 重置账号密码 |
| 账号 | DELETE | `/api/admin-config/access/accounts/{accountNo}` | path `accountNo` | `null` | 软删除账号，并清理账号角色关系 |
| 账号 | GET | `/api/admin-config/access/accounts/{accountNo}/permissions` | path `accountNo` | `AdminAccessAccountPermissionView` | 查询账号、角色和权限资源聚合 |
| 角色 | GET | `/api/admin-config/access/roles` | query `status?` | `List<AdminAccessRoleView>` | 查询角色列表 |
| 角色 | GET | `/api/admin-config/access/roles/{roleCode}` | path `roleCode` | `AdminAccessRoleView` | 查询角色详情和已分配权限编码 |
| 角色 | POST | `/api/admin-config/access/roles` | `AdminAccessRoleUpsertRequest` | `AdminAccessRoleView` | 新增或更新角色，并同步权限关系 |
| 角色 | DELETE | `/api/admin-config/access/roles/{roleCode}` | path `roleCode` | `null` | 软删除角色，并清理账号角色、角色权限关系 |
| 权限 | GET | `/api/admin-config/access/permissions` | query `status?`, `permissionType?` | `List<AdminAccessPermissionView>` | 查询菜单、按钮、API 权限资源列表 |
| 权限 | GET | `/api/admin-config/access/permissions/tree` | query `status?` | `List<AdminAccessPermissionNode>` | 查询权限资源树 |
| 权限 | GET | `/api/admin-config/access/permissions/{permissionCode}` | path `permissionCode` | `AdminAccessPermissionView` | 查询权限资源详情 |
| 权限 | POST | `/api/admin-config/access/permissions` | `AdminAccessPermissionUpsertRequest` | `AdminAccessPermissionView` | 新增或更新权限资源 |
| 权限 | DELETE | `/api/admin-config/access/permissions/{permissionCode}` | path `permissionCode` | `null` | 软删除权限资源，存在子节点时不允许删除 |

账号权限管理规则：

- 角色 `dataScope=ALL` 或超级管理员可查看全部账号和治理日志；`SELF`、`DEPT`、`CUSTOM` 当前按本人账号过滤，后续接入组织或自定义范围后再扩展。
- 同一账号拥有多个角色时，只要存在一个启用角色是 `ALL`，就按全量数据权限处理。
- 账号列表、账号详情、账号权限聚合、登录日志和操作审计都会应用 dataScope；非 `ALL` 账号访问其他账号详情返回 `ADMIN_ACCESS_DATA_SCOPE_DENIED`。
- 保存权限资源时会校验父子关系，形成循环引用返回 `ADMIN_ACCESS_PERMISSION_PARENT_CYCLE`。

### 后台治理

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 操作审计 | GET | `/api/admin-config/access/governance/operation-audits` | query `operatorAccountNo?`, `objectType?`, `objectId?`, `action?`, `success?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminGovernanceAuditLogView>` | 分页查询后台操作审计 |
| 操作审计 | GET | `/api/admin-config/access/governance/operation-audits/by-object` | query `objectType`, `objectId`, `success?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminGovernanceAuditLogView>` | 按操作对象查询审计历史 |
| 操作审计 | GET | `/api/admin-config/access/governance/operation-audits/by-operator` | query `operatorAccountNo`, `success?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminGovernanceAuditLogView>` | 按操作人查询审计历史 |
| 操作审计 | GET | `/api/admin-config/access/governance/operation-audits/{auditId}` | path `auditId` | `AdminGovernanceAuditLogView` | 查询操作审计详情 |
| 权限审计兼容 | GET | `/api/admin-config/access/audits` | query `keyword?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminAccessAuditLogView>` | 兼容 hkp-admin `src/services/access-admin.ts` 的 `/access/audits` 领域调用，返回前端 `AccessAuditLog` 字段形状 |
| 权限审计兼容 | GET | `/api/admin-config/access/audits/{auditId}` | path `auditId` | `AdminAccessAuditLogView` | 查询前端权限审计详情字段形状 |
| 登录日志 | GET | `/api/admin-config/access/governance/login-logs` | query `keyword?`, `success?`, `accountNo?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `AdminAccessPageResponse<AdminGovernanceLoginLogView>` | 查询后台登录成功和失败记录 |
| 登录日志 | GET | `/api/admin-config/access/governance/login-logs/{loginId}` | path `loginId` | `AdminGovernanceLoginLogView` | 查询登录日志详情 |

治理规则：

- 登录日志记录 `/api/admin-config/auth/login` 的成功和失败，包含登录账号、成功状态、错误码、IP、设备标识和时间。
- 操作审计自动记录已登录账号发起的管理端写请求，包括新增、编辑、删除、修改密码、更新个人资料、登出等；`GET`、`HEAD`、`OPTIONS` 以及登录、刷新、验证码接口不写操作审计。
- 操作审计兼容视图 `operator` 和 `operatorDisplayName` 统一返回 `账号编号/登录名`，不再返回控制台昵称。
- 治理日志查询需要 `API_ADMIN_ACCESS_GOVERNANCE_READ`；兼容权限审计路径 `/api/admin-config/access/audits/**` 需要 `API_ADMIN_ACCESS_AUDIT_READ`；前端可用 `ACCESS_GOVERNANCE_AUDIT`、`ACCESS_GOVERNANCE_LOGIN` 控制页面内查询入口。
- dataScope 会过滤列表和详情：非 `ALL` 账号只能看到本人登录日志和本人操作审计。
- 日志不存在时分别返回 `ADMIN_GOVERNANCE_LOGIN_LOG_NOT_FOUND`、`ADMIN_GOVERNANCE_AUDIT_LOG_NOT_FOUND`。

### 订单中心

`/api/admin-config/orders` 是后端管理平台订单中心接口，覆盖前端订单列表、退款售后、物流处理和评价审核页面。前端代理路径应使用 `/admin-config/orders/**`，不要继续使用裸 `/orders/**` mock 路径。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 订单列表 | GET | `/api/admin-config/orders` | query `keyword?`, `businessType?`, `productType?`, `orderStatus?`, `channel?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<OrderRecord>` | 分页查询跨业态订单；`productType` 是票务商品类型筛选，`fastPass` 精确筛选包含快速通明细的票务订单，`doubleDay` 精确筛选订单项快照为双日票的订单；不传 `startAt/endAt` 默认最近 7 天，最大跨度 1 年，超出返回 `ADMIN_ORDER_TIME_RANGE_TOO_LARGE` |
| 订单详情 | GET | `/api/admin-config/orders/{id}` | path `id=orderNo/dbId` | `OrderRecord`，新增 `ticketIdCardMasked?`；套餐单额外 `packageItems[]`/`packageDetail` | 查询订单详情；`memberPhone/contactPhone` 默认脱敏，票务身份证只返回脱敏字段，`items[].contextFields` 不回传手机号、身份证或证件号明文。跨业态套餐主商品仍只在 `items[]` 一行，7 个子项伪子单在 `packageItems[]`，不要塞进 `items[]` |
| 订单敏感信息 | POST | `/api/admin-config/orders/{id}/sensitive-info/{field}/reveal` | path `id=orderNo/dbId`，`field=memberPhone/contactPhone/ticketIdCard`；无请求体 | `{ field, value }`，响应头 `Cache-Control: no-store` | 仅对当前账号有权访问的票务订单按单字段返回明文；禁止批量读取和预取 |
| 订单工作台 | GET | `/api/admin-config/orders/workbench` | query `startAt?`, `endAt?`, `businessType?`, `channel?` | `summary`、`todoItems[]` | 聚合待支付、售后、履约、评价、风险待办和收退款汇总 |
| 订单时间线 | GET | `/api/admin-config/orders/{id}/timeline` | path `id=orderNo/dbId` | `events[]` | 聚合订单、支付、退款、售后、物流、评价、履约、套餐伪子项和后台备注事件 |
| 订单备注 | POST | `/api/admin-config/orders/{id}/remark` | `remark`, `visibility?`, `tags?`, `operator?` | `OrderOperationLog` | 写入 `park_order.remark` 最新备注，并持久化 `admin_order_remark` 历史、可见范围和标签 |
| 后台取消 | POST | `/api/admin-config/orders/{id}/cancel` | `reason`, `remark?`, `operator?` | `{ order, event }` | 仅未支付、待支付、关闭或已取消订单可直接取消；已支付/履约中订单需走售后退款 |
| 人工退款 | POST | `/api/admin-config/orders/{id}/manual-refund` | `amountCent`, `reason`, `refundMethod?`, `remark?`, `operator?`, `refundItems?[{lineNo,quantity}]` | `{ orderNo, aftersale }` | 创建 `admin_order_aftersale` 待审核退款申请；票务单可按行/数量部分退并转发 order；套餐单 `lineNo` 可传伪子项 `itemNo`，申请时门票向智游宝按张退、券作废，审核通过后退对应维护价（不超过剩余实付）。`PART_REFUNDED` 只要还有未核销未退的套餐子项就可以继续申请，剩余实付为 0 时 `amountCent` 允许为 0，只作废/关闭剩余子项 |
| 优惠券追溯 | GET | `/api/admin-config/orders/{id}/coupons` | path `id=orderNo/dbId` | `{ orderNo, couponSnapshots[] }` | 按订单 `selectedCouponNos` 追溯会员券和券模板；模板缺失时仍返回券号快照 |
| 支付流水 | GET | `/api/admin-config/orders/{id}/payment-events` | path `id=orderNo/dbId` | `{ orderNo, paymentEvents[] }` | 聚合订单支付状态、退款记录和支付/退款/取消状态事件 |
| 订单风险 | PATCH | `/api/admin-config/orders/{id}/risk` | `riskFlags`, `riskLevel`, `riskStatus`, `reason`, `operator?` | `OrderRiskRecord` | 按订单号生成确定性 `RISK-ORDER-{orderNo}`，写入或更新 `admin_order_risk` 手动风险记录 |
| 订单风险 | GET | `/api/admin-config/orders/risks` | query `keyword?`, `businessType?`, `riskLevel?`, `riskStatus?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<OrderRiskRecord>` | 查询前按明确时间窗把退款/售后风险候选同步入 `admin_order_risk`，再按风险关联订单时间或创建时间过滤 |
| 订单风险 | PATCH | `/api/admin-config/orders/risks/{riskId}` | `riskStatus`, `handleRemark`, `operator?` | `OrderRiskRecord` | 更新 `admin_order_risk` 的处理状态、处理人和处理说明 |
| 退款售后 | GET | `/api/admin-config/orders/aftersales` | query `keyword?`, `businessType?`, `aftersaleType?`, `aftersaleStatus?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<AftersaleRecord>` | 分页查询售后记录，读取 `admin_order_aftersale` 并补充 `park_order_refund` 真实退款派生行，时间按售后/退款申请时间过滤 |
| 退款售后 | PATCH | `/api/admin-config/orders/aftersales/{id}/audit` | `AftersaleAuditPayload` | `AftersaleRecord` | 审核退款、退货、换货和客诉申请；票务退款中智游宝退票失败不阻断支付退款，响应通过补偿警告字段提示人工处理 |
| 物流处理 | GET | `/api/admin-config/orders/logistics` | query `keyword?`, `businessType?`, `statusText?`, `logisticsStatus?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<OrderLogisticsRecord>` | 分页查询物流处理记录，读取 `admin_order_logistics` 并补充商城 `park_order_fulfillment(MALL_DELIVERY)` 待发货派生行，时间按物流/履约更新时间过滤；`REFUNDED/REFUNDING/REFUND_REQUESTED/AFTER_SALE/PART_REFUNDED` 及对应 `refund_status` 的退款单不返回 |
| 物流处理 | PATCH | `/api/admin-config/orders/logistics/{id}` | `OrderLogisticsPayload` | `OrderLogisticsRecord` | 更新承运商、运单号、物流状态和异常备注；处理派生商城履约行时会先物化为 `admin_order_logistics` |
| 评价审核 | GET | `/api/admin-config/orders/reviews` | query `keyword?`, `businessType?`, `reviewStatus?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<OrderReviewRecord>` | 分页查询评价审核记录，时间按评价创建时间过滤 |
| 评价审核 | PATCH | `/api/admin-config/orders/reviews/{id}/status` | `OrderReviewStatusPayload` | `OrderReviewRecord` | 展示或屏蔽评价 |
| 对账列表 | GET | `/api/admin-config/orders/reconciliation` | query `keyword?`, `businessType?`, `channel?`, `paymentStatus?`, `refundStatus?`, `reconciliationStatus?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<OrderReconciliationRow>` | 基于 `park_order` 和 `park_order_refund` 返回收退款对账行 |
| 订单导出 | POST | `/api/admin-config/orders/reconciliation/export` | `{ exportType?, filters, columns?, exportFormat }`，`exportType=orders/reconciliation`，`filters.startAt/endAt` 必填 | `OrderExportTask` | 创建 `admin_order_export_task` 并快速返回 `status=queued`；`orders` 导出订单明细，五个金额列按元输出数值且会员/联系人手机号输出完整号码；`reconciliation` 财务对账导出口径不变；创建人以后端控制台登录态为准；后台生成文件后任务流转为 `processing/finished/failed` |
| 订单导出任务 | GET | `/api/admin-config/orders/reconciliation/export-tasks` | query `keyword?`, `status?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<OrderExportTask>` | 读取 `admin_order_export_task`，同时返回 `exportType=orders/reconciliation` 的订单中心导出任务、`totalCount/progress/progressPercent` 和 `fileSizeBytes/fileSize`，`progressPercent` 与 `progress` 数值一致以兼容 hkp-admin 现有进度列，时间按任务创建时间过滤 |
| 订单导出任务 | GET | `/api/admin-config/orders/reconciliation/export-tasks/{taskId}/download` | path `taskId` | `{ downloadUrl, fileSizeBytes, fileSize }` / 业务错误 | 仅任务已有 `downloadUrl` 时返回；完成态 `downloadUrl` 指向 NG 静态文件，文件未生成返回 `ADMIN_ORDER_EXPORT_TASK_FILE_NOT_READY` |
| 订单导出任务 | GET | `/api/admin-config/orders/reconciliation/export-tasks/{taskId}/file` | path `taskId` | `text/csv` 或 `xlsx` 文件流 | 下载订单中心导出任务生成文件，文件丢失返回 `ADMIN_ORDER_EXPORT_TASK_FILE_MISSING` |
| 票务履约 | GET | `/api/admin-config/orders/fulfillment/ticket-verifications` | query `keyword?`, `status?`, `startAt?`, `endAt?`, `page=1`, `size=20` | `PageResult<TicketVerificationRow>` | 基于 `park_order_fulfillment` 返回票务券码和履约状态；无数据返回空页 |
| 酒店入住 | GET | `/api/admin-config/orders/fulfillment/hotel-stays` | query `keyword?`, `stayStatus?`, `checkInDate?`, `checkOutDate?`, `page=1`, `size=20` | `PageResult<HotelStayRow>` | 基于酒店订单明细属性返回住离店履约记录，`checkInDate/checkOutDate` 按住离日期区间交叉过滤；无数据返回空页 |

补充：`/api/admin-config/mini-program/orders/reviews` 是给 BFF 用的内部公开别名，不是 `hkp-admin` 直接调用入口。这组路径已加入 admin-config `publicPaths`，不要求控制台登录态，但仍只服务小程序订单评价草稿/提交链路。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 内部订单评价 | GET | `/api/admin-config/mini-program/orders/reviews` | query `memberNo?`, `orderNo?`, `itemId?`, `businessType?`, `reviewStatus?`, `page=1`, `size=20` | `PageResult<Map<String,Object>>` | BFF 内部读取小程序商城评价记录，可按会员、订单、商品和状态过滤 |
| 内部订单评价 | POST | `/api/admin-config/mini-program/orders/reviews` | JSON Map，请求至少包含 `orderNo/itemId/content/rating` 等评价字段 | `Map<String,Object>` | BFF 内部提交商城订单评价，后台默认进入待审核状态 |

字段和行为：

- 订单主列表和详情读取真实 `park_order`、`park_order_item`；响应映射为前端 `OrderRecord` 字段形状。
- 订单列表 `productType` 支持 `singleDay/sameDay/doubleDay/annualPass/monthPass/activityPass/multiUseCard/fastPass/mascot/combo/package/night/channel`；不传、空值或 `all` 保持原查询。非法值返回 `ADMIN_ORDER_PRODUCT_TYPE_INVALID`。`productType=package` 精确筛选跨业态套餐主单，不与 `combo` 套票混用。
- `productType=fastPass` 只按订单明细快照中的 `productType/categorySection/fulfillmentType/categoryId` 和本地快速通履约事实精确识别，不按商品名称或编码前缀模糊猜测；多明细订单任一明细命中即返回一次。列表总数、顶部汇总和 `exportType=orders` 导出复用同一筛选口径。
- `productType=doubleDay` 只按 `park_order_item.attributes.productType` 下单快照精确识别，不按商品标题、商品编码或当前商品主数据重新归类历史订单。
- 普通订单详情只提供脱敏展示值：`memberPhone/contactPhone` 默认脱敏，票务订单可选返回 `ticketIdCardMasked`；`items[].contextFields` 必须过滤或脱敏 `travelerPhone/travelerIdCard/holderPhone/holderIdCard/certificateNo` 等涉敏属性，不得把手机号、身份证或其它证件号明文透传给前端。
- `POST /api/admin-config/orders/{id}/sensitive-info/{field}/reveal` 只接受 `memberPhone/contactPhone/ticketIdCard` 三个字段枚举且无请求体；已登录且能进入订单详情的账号不再额外查询敏感查看权限，后端继续按账号订单业态数据域隔离，`ticketIdCard` 仅限票务订单。越权订单或不支持字段不得返回明文。
- 敏感信息读取的成功和拒绝结果都必须写安全审计，但审计记录、应用日志、访问日志和 trace 上下文均不得包含 `value` 明文；响应必须带 `Cache-Control: no-store`。
- hkp-admin 默认只展示脱敏值；已登录且能进入订单详情的账号在对应脱敏字段非空时展示“小眼睛”。用户点击后按单字段调用 reveal 接口，各字段独立维护 loading 和当前详情内存缓存；禁止预取、批量读取、控制台日志、本地存储和 URL 携带明文，关闭详情或切换订单时必须清空已读取明文。
- 订单中心列表统一支持分钟级 `startAt/endAt`，格式 `yyyy-MM-dd HH:mm`；`endAt` 按分钟包含处理，仓储层转为 `< endAt + 1 minute`。时间口径：订单列表按 `park_order.created_at`，售后按 `admin_order_aftersale.created_at/park_order_refund.requested_at`，物流按 `admin_order_logistics.updated_at/park_order_fulfillment.updated_at`，评价按 `admin_order_review.created_at`。
- `GET /api/admin-config/orders` 针对千万级订单量做在线查询保护：不传 `startAt/endAt` 默认最近 7 天，只传一端时自动补齐 7 天窗口，任意请求最大跨度 1 个日历年；精确查询更早历史订单应走 `/api/admin-config/orders/{id}`。
- 工作台从订单、售后、物流、评价、退款表实时聚合；`todoItems[].routePath` 返回建议后台路由，当前不写入工作台快照表。
- 统一时间线聚合 `park_order`、`park_order_status_event`、`park_order_refund`、`admin_order_aftersale`、`admin_order_logistics`、`admin_order_review`、`park_order_fulfillment`、`admin_order_remark`。
- 订单备注会同步更新 `park_order.remark` 最新展示值，并在 `admin_order_remark` 追加历史记录；`visibility` 支持 `internal/customer_service`，`tags` 为字符串数组。
- 后台取消接口只处理未支付类订单，成功后写入 `park_order_status_event`；已支付、履约中或已完成订单返回 `ADMIN_ORDER_CANCEL_STATUS_INVALID`。
- 人工退款接口只创建售后待审核单，`amountCent` 不能超过可退金额；套餐部分退后继续退剩余子项时，剩余实付为 0 允许 `amountCent=0`。真正退款由售后审核通过/完成触发订单退款链路推进。
- 酒店订单查询与默认订单导出按计划离店日期计算完成显示：正常已支付、预约成功且所有房间有效离店日期均已到期时，`frontendOrderStatus=fulfilled`（已履约）、`fulfillmentStatus=completed`（已完成）；入住记录显示 `checkedOut`（已离店）。筛选、数量汇总和待履约统计使用同一 SQL 条件；未支付、取消、退款、售后及预订异常不被到期覆盖。这里是查询投影，数据库原始订单状态不写改、不新增任务；原始 `orderStatus` 字段仍保留原状态，展示与导出业务状态使用 `frontendOrderStatus`。
- 票务人工退款可传 `refundItems=[{lineNo,quantity}]`：金额可按所选行实付分摊建议，售后 payload 回写 `refundItems/requestedItems/requestedQuantity`；门票行按所选数量向智游宝退票，快速通行仅落本地申请。不传 `refundItems` 时保持整单申请兼容。
- 订单详情 `items[]` 增补 `lineNo/refundedQuantity/refundableQuantity/canRefund`，供管理端勾选可退行与数量。
- 普通智游宝门票整单已退票、尚未资金退款时，后台详情仍开放原商品行的 `refundableQuantity/canRefund/canAfterSale`，允许管理员通过人工退款申请补退资金；票履约及 `refundedQuantity` 保留真实退票事实。仅有实付、每行退票数量齐全且无成功/在途资金退款的普通票适用，套餐、年卡、本地快速通和未知退款状态不开放；申请及审核执行复核同一资格，超过原购买数量拒绝。前端沿用现有可退行筛选，无需修改。
- 跨业态套餐 `productType=package` 详情额外返回 `packageItems[]`/`packageDetail.items[]`：每项是伪子单（`pseudoSubOrder=true`，`subOrderNo={主单号}#{itemNo}`），带 `status/statusText/couponNo/qrCodePayload/codeImage/qrImage/trackText`。主商品仍只在 `items[]` 一行，不要把伪子项混进售后退款行。`operationLogs[]` 与时间线 `eventType=packageItem` 补套餐发券/出票/核销跟踪。
- `GET /orders/aftersales` 套餐部分退会回填 `itemTitle`、`requestedQuantity`、`refundScope=PARTIAL`，并透出 `packageRefundItems[]`（`itemNo/lineNo/itemName/itemType/itemTypeText/quantity`）。小程序整单退（无子项清单）按套餐履约回填 `itemTitle`（前缀 `整单退：`）、`requestedQuantity`、`refundScope=WHOLE` 和展示用 `packageRefundItems[]`，不写 `refundItems`，避免审核误当成部分退。`progress` 为空时补「提交退款申请」。详情弹窗当前读 `itemTitle` 即可看到退了哪些子项。
- `PATCH /orders/aftersales/{id}/audit` 当 `aftersaleType=refund` 且 `aftersaleStatus=approved/completed` 时，会调用订单服务统一退款接口并透传售后 payload 中的 `refundItems`/`requestedItems`/`packageRefundItems`（`lineNo` 也认 `itemNo`）。只勾部分套餐子项时即使核准金额等于剩余实付也保持 `PART_REFUNDED`，只退所选子项。订单服务继续处理支付原路退款、按行票务退票/履约关闭、库存释放和 promotion 退款退券；审核响应会回填 `refundStatus/orderRefundStatus/backendRefundNo/refundNo/payRefundNo/orderRefundAmountCent/orderRefundResult` 等后端事实字段。
- 票务退款不再依赖智游宝退票成功：智游宝失败时订单服务写入待补偿记录并继续支付退款；审核响应新增 `thirdpartyRefundStatus=pendingCompensation`、`thirdpartyCompensationRequired=true`、`thirdpartyRefundWarning`、`warnings[]`，`progress[]` 追加人工处理提示。智游宝履约保持 `REFUNDING`，不得伪标第三方退票成功。
- 前端仍可提交 `refundMethod/refundStatus` 作为审核表单字段，但服务端退款事实以订单服务返回为准；支付退款或其它主链失败时审核接口返回 `ADMIN_ORDER_REFUND_FAILED`，不会只把售后单伪标为退款成功。
- 风险列表读取 `admin_order_risk` 前会按 `startAt/endAt` 同步退款/售后风险候选；自动风险使用 `RISK-ORDER-{orderNo}` 幂等 upsert，已 `resolved/ignored` 的风险不会被自动重开。风险处理更新 `admin_order_risk`；`riskStatus` 支持 `pending/processing/resolved/ignored`，`handleRemark` 必填且不超过 512 字。
- 订单中心导出创建写入 `admin_order_export_task`，`exportType` 支持 `orders/reconciliation`；`filters_snapshot` 保存原始 nested `filters`，订单明细导出会继续应用 `productType`，`columns_snapshot` 保存 `columns`，并按请求 `columns` 顺序生成 CSV/XLSX。`orders` 的 `payableAmountCent/paidAmountCent/discountAmountCent/refundAmountCent/freightAmountCent` key 保持兼容，但导出表头统一标为“元”、单元格写元数值；`memberPhone/contactPhone` 在授权导出文件中输出完整号码。`reconciliation` 导出口径不变。
- 票务履约读取 `park_order_fulfillment` 的真实票务履约记录；商城物流待发货从 `park_order_fulfillment` 的 `MALL_DELIVERY` 派生，处理时物化到 `admin_order_logistics`；酒店入住读取 `park_order_item.attributes` 中的 `checkInDate/checkOutDate` 等酒店订单属性，并按住离日期区间交叉过滤。没有对应记录时返回 `PageResult(total=0,list=[])`。
- 订单状态按真实生命周期映射为 `pendingPayment/paid/fulfilling/fulfilled/cancelled/refunding/partRefunded/refunded/closed`。`PART_REFUNDED` 且没有进行中售后时返回 `partRefunded`（部分退款），不要再显示成退款中；申请中/打款中仍是 `refunding`。`paymentStatus` 在部分退完成后回到 `paid`，整单退才是 `refunded`。
- `paymentSnapshot.paymentNo` 读取 `park_order.pay_no`；`paymentSnapshot.transactionNo` 读取 `pay_payment_record.channel_trade_no`（优先按 `pay_no` 匹配，其次按 `order_no`，取非空渠道交易号）；`amount.refundAmount`、`paymentSnapshot.refundNo/refundStatus` 读取 `park_order.refund_status` 和 `park_order_refund` 汇总，`refundStatus` 输出 `none/pending/processing/partRefunded/succeeded/failed`。
- 后端不向前端返回原始 `userId/openId`；普通列表和详情中的 `memberNo` 使用后端脱敏派生展示值，手机号按 `138****1234` 形态脱敏。仅具备订单导出权限的 `exportType=orders` 文件按运营要求输出完整会员手机号和联系电话，导出文件须按敏感数据管理。
- 售后、物流和评价使用 `admin_order_aftersale`、`admin_order_logistics`、`admin_order_review` 保存完整前端字段快照；售后返回会兜底 `orderId`，物流更新会同步 `tracking_number` 查询列。
- 售后审核会校验 `remark`、`approvedAmount <= requestedAmount`、`approvedQuantity <= requestedQuantity`；物流处理会校验物流公司、物流状态和备注，运单号可空以便先改发货；选择物流异常时必须提交异常原因；评价屏蔽必须提交 `blockedReason`，恢复展示时后端清空历史屏蔽原因。
- 查询需要 `API_ADMIN_ORDER_READ`；售后审核、物流处理、评价状态更新、备注写入和旧风险处理需要 `API_ADMIN_ORDER_OPERATION`。订单敏感明文查看不再额外查询 `ORDER_SENSITIVE_VIEW/API_ADMIN_ORDER_SENSITIVE_READ`，登录账号沿用订单详情的数据域范围，接口仍保留逐字段访问审计。`POST /orders/reconciliation/export` 需要 `API_ADMIN_ORDER_EXPORT`；`/orders/risks/**` 和 `/orders/reconciliation/export-tasks/**` 已补 `API_ADMIN_ORDER_RISK_*`、`API_ADMIN_ORDER_EXPORT_TASK_*` 权限记录并授权 `SUPER_ADMIN`。
- 契约错误码包含：`ADMIN_ORDER_PRODUCT_TYPE_INVALID`、`ADMIN_ORDER_TIME_RANGE_INVALID`、`ADMIN_ORDER_AMOUNT_INVALID`、`ADMIN_ORDER_REFUND_FAILED`、`ADMIN_ORDER_REMARK_REQUIRED`、`ADMIN_ORDER_REMARK_TAGS_STORAGE_REQUIRED`、`ADMIN_ORDER_RISK_NOT_FOUND`、`ADMIN_ORDER_RISK_STATUS_INVALID`、`ADMIN_ORDER_RISK_REMARK_REQUIRED`、`ADMIN_ORDER_EXPORT_FORMAT_REQUIRED`、`ADMIN_ORDER_EXPORT_TIME_RANGE_REQUIRED`、`ADMIN_ORDER_EXPORT_TASK_NOT_FOUND`、`ADMIN_ORDER_EXPORT_TASK_FILE_NOT_READY`、`ADMIN_ORDER_LOGISTICS_COMPANY_REQUIRED`、`ADMIN_ORDER_LOGISTICS_TRACKING_REQUIRED`、`ADMIN_ORDER_LOGISTICS_EXCEPTION_REASON_REQUIRED`、`ADMIN_ORDER_REVIEW_BLOCK_REASON_REQUIRED`。
- 2026-06-12 本地收尾已对齐 V32，风险和导出任务存储接口通过 admin-config compile 与 `OrderAdminRepositoryTest` 定向测试；待发布 UAT 后复验登录态读写和 V32 表存在性。
- 历史 UAT 已发布 `admin-config`，`V22__create_admin_order_analytics_management.sql` 表和权限数据已补执行；匿名订单接口返回 `401 ADMIN_AUTH_TOKEN_MISSING`，登录态订单/售后/物流/评价列表均返回 `200 OK`。PATCH 不存在 ID 返回无写入业务错误，验证后三张扩展表行数仍为 `0`。

### 数据分析

`/api/admin-config/analytics/insights` 是后端管理平台数据分析洞察接口，覆盖实时分析、转化漏斗和会员洞察页面。前端代理路径应使用 `/admin-config/analytics/insights`，不要继续使用裸 `/analytics/insights` mock 路径。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 数据分析 | GET | `/api/admin-config/analytics/insights` | query `keyword?`, `category?`, `status?` | `PageResult<AnalyticsInsightRecord>` | 查询实时分析、转化漏斗和会员洞察记录 |

字段和行为：

- `category` 支持 `realtime`、`funnel`、`member`；`status` 支持 `stable`、`watching`、`risk`。
- 当前由 `park_order`、`admin_order_aftersale`、`admin_order_logistics`、`admin_order_review` 实时聚合返回，不写入 mock 样例数据。
- 查询需要 `API_ADMIN_ANALYTICS_READ`。
- UAT 已发布 `admin-config`，匿名分析接口返回 `401 ADMIN_AUTH_TOKEN_MISSING`；登录态 `GET /api/admin-config/analytics/insights` 返回 `200 OK`，当前 `total=3`。

### 系统设置

`/api/admin-config/system/configs` 是后端管理平台系统设置通用配置接口，覆盖前端设备、字典、素材、通知、导出、集成、消息渠道、消息模板、消息记录、事件主题、事件场景、元事件和自动任务配置。前端代理路径应使用 `/admin-config/system/configs`，不要继续使用裸 `/system/configs` mock 路径。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 系统设置 | GET | `/api/admin-config/system/configs` | query `keyword?`, `kind?`, `status?`, `page=1`, `size=20` | `AdminAccessPageResponse<SystemConfigRecord>` | 分页查询系统设置配置 |
| 系统设置 | POST | `/api/admin-config/system/configs` | `SystemConfigPayload` | `SystemConfigRecord` | 新增系统设置配置，保存完整前端字段快照 |
| 系统设置 | PUT | `/api/admin-config/system/configs/{id}` | `SystemConfigPayload` | `SystemConfigRecord` | 编辑系统设置配置，`id` 为 `configId` |
| 全局常量 | GET | `/api/admin-config/constants/groups` | query `keyword?`, `bizDomain?`, `sceneCode?`, `configType?`, `status?`, `page=1`, `size=20` | `PageResult<AdminConstantGroup>` | 分页查询全局常量分组 |
| 全局常量 | POST | `/api/admin-config/constants/groups` | `AdminConstantGroupPayload` | `AdminConstantGroup` | 新增全局常量分组，`groupCode` 全局唯一 |
| 全局常量 | PUT | `/api/admin-config/constants/groups/{groupId}` | `AdminConstantGroupPayload` | `AdminConstantGroup` | 编辑全局常量分组 |
| 全局常量 | DELETE | `/api/admin-config/constants/groups/{groupId}` | 无 | `{ groupId, deleted }` | 删除未被引用且允许删除的非系统内置分组 |
| 全局常量 | GET | `/api/admin-config/constants/items` | query `groupId?`, `groupCode?`, `keyword?`, `status?`, `includeDisabled=false`, `page=1`, `size=20` | `PageResult<AdminConstantItem>` | 分页查询常量项，默认只返回启用项 |
| 全局常量 | POST | `/api/admin-config/constants/items` | `AdminConstantItemPayload` | `AdminConstantItem` | 新增常量项，同一分组内 `itemCode` 唯一 |
| 全局常量 | PUT | `/api/admin-config/constants/items/{itemId}` | `AdminConstantItemPayload` | `AdminConstantItem` | 编辑常量项；系统内置或已引用项限制编码和值变更 |
| 全局常量 | DELETE | `/api/admin-config/constants/items/{itemId}` | 无 | `{ itemId, deleted }` | 删除未被引用且非系统内置的常量项 |
| 全局常量 | GET | `/api/admin-config/constants/resolve` | query `groupCode?`, `groupCodes?`, `sceneCode?`, `includeDisabled=false` | `{ groups, groupMap, items?, resolvedAt }` | 按分组或场景解析业务可用常量项 |
| 全局常量 | POST | `/api/admin-config/constants/resolve-references` | `{ references: AdminConstantReference[] }` | `{ references, resolvedAt }` | 批量解析业务常量引用；禁用或缺失时返回历史快照 |
| 全局常量 | GET | `/api/admin-config/constants/items/{itemId}/references` | path `itemId` | `PageResult<AdminConstantReference>` | 查询常量项当前业务引用 |
| 导出下载中心 | GET | `/api/admin-config/export-center/tasks` | query `keyword?`, `bizDomain?`, `exportObject?`, `status?`, `createdStartAt?`, `createdEndAt?`, `current/page=1`, `pageSize/size=20` | `PageResult<AdminExportTask>` | 聚合会员、营销券、券码清单、发券失败行、三方券和通用管理域导出任务，返回 `totalCount/progress/progressPercent/fileSizeBytes/fileSize`，`progressPercent` 与 `progress` 数值一致以兼容 hkp-admin 现有进度列；订单财务导出不进入该中心 |
| 导出下载中心 | GET | `/api/admin-config/export-center/tasks/{taskId}` | path `taskId` | `AdminExportTask` | 查询导出任务详情，完成态返回 `downloadUrl/fileSizeBytes/fileSize` |
| 导出下载中心 | POST | `/api/admin-config/export-center/tasks` | `{ bizDomain?, exportObject, exportFormat?, filters?, columns?, operator? }` | `AdminExportTask` | 非订单业务页创建导出任务；下载中心页面不创建任务；`exportObject=couponCode` 按 `filters.batchId/couponTemplateId/keyword/codeType/codeStatus/exchangeStatus/issueTaskId/activityId/memberNo/memberPhone/exchangeMemberNo/exchangeMemberPhone/importBatchNo/providerName/externalBatchNo` 查询券码清单，批次详情只传 `filters.batchId` 即导出全批；`orderDetail/orderFinance` 返回 `ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED` |
| 导出下载中心 | POST | `/api/admin-config/export-center/estimate` | 同创建请求体 | `{ estimatedCount, largeTask, warnings, sensitiveColumns, allowedColumns }` | 非订单创建前预估数量、风险和字段权限提示，不落库；`couponCode` 返回当前筛选匹配券码总数和可选字段；订单对象返回 `ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED` |
| 导出下载中心 | GET | `/api/admin-config/export-center/options` | query `bizDomain?`, `exportObject?` | `{ domains, objects, columns, presets, formats }` | 查询业务域、导出对象、字段和模板选项；`exportObject=couponCode` 返回券码清单字段；无参或仅按业务域查询时默认只返回下载中心当前可见对象 |
| 导出下载中心 | GET | `/api/admin-config/export-center/tasks/{taskId}/download` | path `taskId` | `{ taskId, downloadUrl, fileSizeBytes, fileSize, ... }` | 仅 finished 且文件存在时返回 NG 静态下载地址 |
| 导出下载中心 | GET | `/api/admin-config/export-center/tasks/{taskId}/file` | path `taskId` | `text/csv` 或 `xlsx` 文件流 | 下载通用导出中心任务文件；会员/营销/三方券仍使用各自业务域文件 URL |
| 导出下载中心 | POST | `/api/admin-config/export-center/tasks/{taskId}/retry` | path `taskId` | `AdminExportTask` | 仅 failed 任务允许置回 queued |

字段和行为：

- `kind` 支持 `devices`、`dictionaries`、`assets`、`notifications`、`exports`、`integrations`、`messageTemplates`、`messageChannels`、`messageRecords`、`eventTopics`、`eventScenes`、`events`、`tasks`。
- 后端用索引列保存 `configId/configCode/title/kind/bizDomain/status/ownerTeam/ownerName/summary/sortOrder/publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`，并用 JSONB 保存完整 `SystemConfigRecord` 差异字段。
- `keyword` 支持匹配标题、编码、团队、负责人、摘要和完整 JSONB 快照。
- 新增和编辑需要 `API_ADMIN_SYSTEM_CONFIG_CREATE`、`API_ADMIN_SYSTEM_CONFIG_UPDATE`；查询需要 `API_ADMIN_SYSTEM_CONFIG_READ`。
- 全局常量中心需要 `API_ADMIN_CONSTANT_READ/CREATE/UPDATE/DELETE`；系统内置分组和常量项默认不可删除，被业务引用的分组/常量项不可删除，系统内置或已引用常量项不可修改 `itemCode/value`。
- 全局常量初始化种子包含 `ticket.productTag`、`ticket.entryAddress`、`ticket.servicePhone`、`ticket.posTerminal`、`ticket.gateDevice`，用于票务商品标签、入园地址、客服电话、POS 终端和闸机设备候选项。
- 导出下载中心需要 `API_ADMIN_EXPORT_CENTER_READ/DETAIL/DOWNLOAD/CREATE/ESTIMATE/RETRY`；聚合 `admin_member_export_task`、`admin_marketing_coupon_export_task`、`admin_third_party_coupon_export_task` 和非订单 `admin_export_center_task`，明确排除订单明细/订单财务导出任务。
- 导出中心列表按契约返回 `taskId/taskName/bizDomain/sourceModule/exportObject/exportFormat/status/totalCount/progress/fileName/operatorName/createdAt/startedAt/finishedAt/expiresAt/downloadUrl/fileSizeBytes/fileSize/failureReason/filtersSummary`；`progress` 为数字百分比（`queued=0`、`processing=50`、`finished=100`、`failed/expired=0`），`filtersSummary` 固定为 string，`fileSizeBytes/fileSize` 为导出文件字节数，`createdStartAt/createdEndAt` 支持 `YYYY-MM-DD`、`YYYY-MM-DD HH:mm:ss` 和 ISO offset 时间。
- `bizDomain` 返回 `member/coupon/thirdPartyCoupon/order/ticket/mall/hotel/audit`；查询传 `marketing` 时聚合营销券和三方券。`exportObject` 返回 `memberProfile/couponInstance/couponCode/issueFailure/thirdPartyUploadFailure/thirdPartyCouponCode/orderDetail/ticketProduct/mallProduct/hotelProfile/operationAudit` 等 camelCase 值；订单对象只用于字段模板识别，不允许通过全局下载中心创建。
- 通用导出任务写入 `admin_export_center_task` 后快速返回 `queued`；后台任务生成 CSV/XLSX 文件到 NG 静态目录并回填 `downloadUrl/filePath/fileSizeBytes/finishedAt/expiresAt/status=finished`，`downloadUrl` 指向 `/ng/exports/...` 静态文件，静态文件名不再默认追加额外随机 UUID，`/file` 端点仅保留为后端文件流兼容入口，文件有效期 7 天；文件字段按请求 `columns` 顺序输出，未传时按对象默认字段输出。
- 生产双机发布前必须确认两台承接 `/ng/` 的服务器共享或同步 NG 静态根目录；否则同一导出文件 URL 不能保证每次都下载成功。
- `GET /api/admin-config/export-center/options` 的 `objects[]` 返回 `downloadCenterVisible`；下载中心筛选项只应展示 `downloadCenterVisible=true` 的会员、券服务、三方券、票务、商城、酒店和审计对象。订单明细和订单财务保持 `downloadCenterVisible=false`，并由订单中心专项导出承接。
- 订单查询等“导出当前页”轻量能力属于前端本地 CSV 导出，只导浏览器当前表格页已加载数据，不调用后端导出任务接口、不落库、不进入下载中心。
- 导出任务稳定业务错误码：`ADMIN_EXPORT_ORDER_DOMAIN_UNSUPPORTED`、`ADMIN_EXPORT_TASK_NOT_FOUND`、`ADMIN_EXPORT_TASK_FILE_NOT_READY`、`ADMIN_EXPORT_TASK_FAILED`、`ADMIN_EXPORT_TASK_EXPIRED`、`ADMIN_EXPORT_TASK_RETRY_STATUS_INVALID`、`ADMIN_EXPORT_TASK_QUERY_TIME_INVALID`。
- 全局常量稳定业务错误码：`ADMIN_CONSTANT_GROUP_CODE_DUPLICATED`、`ADMIN_CONSTANT_GROUP_NOT_FOUND`、`ADMIN_CONSTANT_GROUP_BUILT_IN_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_GROUP_REFERENCED_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_CODE_DUPLICATED`、`ADMIN_CONSTANT_ITEM_NOT_FOUND`、`ADMIN_CONSTANT_ITEM_BUILT_IN_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_REFERENCED_DELETE_FORBIDDEN`、`ADMIN_CONSTANT_ITEM_VALUE_CHANGE_FORBIDDEN`、`ADMIN_CONSTANT_RESOLVE_PARAM_REQUIRED`。
- UAT 已发布 `admin-config`，`V21__create_admin_system_config.sql` 表和权限数据已补执行；匿名列表返回 `401 ADMIN_AUTH_TOKEN_MISSING`，登录态列表返回 `200 OK`。本次只做无写入验证，验证后 `admin_system_config` 行数仍为 `0`。
- 本次补入首批 11 类系统设置样例数据后，UAT 列表将不再全部为空：`notifications`、`dictionaries`、`messageTemplates`、`messageChannels`、`messageRecords`、`eventTopics`、`eventScenes`、`events`、`tasks`、`integrations`、`exports` 各 1 条。

### CMS 资源位配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| CMS | GET | `/api/admin-config/cms/resources` | query `sceneType=TICKET`, `pageCode=PURCHASE_HOME` | `List<CmsResourceSlotView>` | 查询全量资源位，包含后台管理用数据 |
| CMS | GET | `/api/admin-config/cms/resources/active` | query `sceneType=TICKET`, `pageCode=PURCHASE_HOME` | `List<CmsResourceSlotView>` | 查询启用且可见资源位，前台展示使用 |
| CMS | GET | `/api/admin-config/cms/resources/{slotCode}` | path `slotCode` | `CmsResourceSlotView` | 查询单个资源位 |
| CMS | POST | `/api/admin-config/cms/resources` | `CmsResourceSlotUpsertRequest` | `CmsResourceSlotView` | 新增或更新资源位，保存后刷新 Redis |
| CMS | DELETE | `/api/admin-config/cms/resources/{slotCode}` | path `slotCode` | `null` | 软删除资源位并刷新 Redis |

### 小程序广告配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 小程序广告页 | GET | `/api/admin-config/content/mini-program/ad-pages` | query `keyword?`, `pageCode?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<MiniProgramAdPageView>` | 分页查询广告页面 |
| 小程序广告页 | POST | `/api/admin-config/content/mini-program/ad-pages` | `MiniProgramAdPageUpsertRequest` | `MiniProgramAdPageView` | 新增广告页面 |
| 小程序广告页 | GET | `/api/admin-config/content/mini-program/ad-pages/{id}` | path `id=page.id/pageCode/pageNo` | `MiniProgramAdPageView` | 查询广告页面详情 |
| 小程序广告页 | PUT | `/api/admin-config/content/mini-program/ad-pages/{id}` | `MiniProgramAdPageUpsertRequest` | `MiniProgramAdPageView` | 编辑广告页面 |
| 小程序广告页 | PATCH | `/api/admin-config/content/mini-program/ad-pages/{id}/status` | `{ "status": "enabled" }` | `null` | 启停广告页面 |
| 小程序广告页 | DELETE | `/api/admin-config/content/mini-program/ad-pages/{id}` | path `id=page.id/pageCode/pageNo` | `null` | 逻辑删除广告页面 |
| 小程序广告位 | GET | `/api/admin-config/content/mini-program/ad-slots` | query `keyword?`, `pageId?`, `pageCode?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<MiniProgramAdSlotView>` | 分页查询广告资源位 |
| 小程序广告位 | POST | `/api/admin-config/content/mini-program/ad-slots` | `MiniProgramAdSlotUpsertRequest` | `MiniProgramAdSlotView` | 新增广告资源位 |
| 小程序广告位 | GET | `/api/admin-config/content/mini-program/ad-slots/{id}` | path `id=slot.id/slotCode/slotNo` | `MiniProgramAdSlotView` | 查询广告资源位详情 |
| 小程序广告位 | PUT | `/api/admin-config/content/mini-program/ad-slots/{id}` | `MiniProgramAdSlotUpsertRequest` | `MiniProgramAdSlotView` | 编辑广告资源位 |
| 小程序广告位 | PATCH | `/api/admin-config/content/mini-program/ad-slots/{id}/status` | `{ "status": "enabled" }` | `null` | 启停广告资源位 |
| 小程序广告位 | DELETE | `/api/admin-config/content/mini-program/ad-slots/{id}` | path `id=slot.id/slotCode/slotNo` | `null` | 逻辑删除广告资源位 |
| 小程序广告 | GET | `/api/admin-config/content/mini-program/ads` | query `keyword?`, `pageId?`, `pageCode?`, `slotId?`, `status?`, `page/current=1`, `size/pageSize=20`; 或 `pagecode=index` | 不带 `pagecode` 返回 `PageResult<MiniProgramAdView>`；带 `pagecode` 返回 `MiniProgramAdPageAdsResponse` | 广告分页或页面广告聚合；列表/后台聚合为轻量响应，不返回完整富文本 |
| 小程序广告 | POST | `/api/admin-config/content/mini-program/ads` | `MiniProgramAdUpsertRequest` | `MiniProgramAdView` | 新增广告 |
| 小程序广告 | GET | `/api/admin-config/content/mini-program/ads/{id}` | path `id=ad.id/adNo` | `MiniProgramAdView` | 查询广告详情 |
| 小程序广告 | PUT | `/api/admin-config/content/mini-program/ads/{id}` | `MiniProgramAdUpsertRequest` | `MiniProgramAdView` | 编辑广告 |
| 小程序广告 | PATCH | `/api/admin-config/content/mini-program/ads/{id}/status` | `{ "status": "enabled" }` | `null` | 启停广告 |
| 小程序广告 | DELETE | `/api/admin-config/content/mini-program/ads/{id}` | path `id=ad.id/adNo` | `null` | 逻辑删除广告 |
| 小程序广告 | POST | `/api/admin-config/content/mini-program/ads/sort` | `MiniProgramAdSortRequest`，支持 `orderedIds` 和兼容 `adNos` | `MiniProgramAdView[]` | 调整同一页面或资源位内广告排序 |

字段和枚举：

- `status` 对前端统一为 `enabled`、`disabled`。
- `jumpType` 支持 `currentMiniProgram`、`otherMiniProgram`、`h5`、`custom`。
- 时间字段 `effectiveAt`、`expiredAt`、`createdAt`、`updatedAt` 使用 `YYYY-MM-DD HH:mm:ss`。
- 广告页响应包含 `id`、`pageCode`、`pageName`、`operator`；`id` 可用于详情、编辑和状态接口。
- 资源位响应包含 `id`、`pageId`、`pageCode`、`pageName`、`fieldConfig`、`operator`；`fieldConfig.imageRules` 返回对象结构，兼容前端表单动态图片规则。
- 广告响应包含前端 PRD 字段 `id`、`adCode`、`adName`、`pageId/pageCode/pageName`、`slotId/slotCode/slotName`、`badgeText`、`backgroundImage`、`materialImage`、`iconImage`、`richTextHtml`、`jumpPath`、`jumpAppId`、`jumpUrl`、`jumpCustomValue`、`operator`，同时保留旧字段 `adNo`、`content`、`richText`、`imageUrl`、`mobileImageUrl`、`jumpTarget`、`jumpMiniProgramAppId`。
- 广告列表和后台 `pagecode` 聚合响应会省略完整 `richText/richTextHtml`，详情、编辑和复制请先调用 `GET /api/admin-config/content/mini-program/ads/{id}` 获取完整富文本。
- 字段映射：`adName` 为运营名称、必填且独立存储；`title` 为端侧展示标题、可为空，二者不再互相兜底；`badgeText` 与旧 `content` 互通；`backgroundImage/materialImage/iconImage` 优先读取独立列 `background_image/material_image/icon_image`，旧数据缺独立列时分别兼容回退 `image_url/mobile_image_url/image_url`；`imageUrl/mobileImageUrl` 保留为旧端兼容展示字段；`richTextHtml` 映射旧 `richText`；`jumpPath/jumpUrl/jumpCustomValue` 按 `jumpType` 映射旧 `jumpTarget`。
- DELETE 接口执行逻辑删除：将本实体 `deleted=true`、`status=DISABLED`；后台列表、详情、排序和小程序读取均只返回未删除记录，资源位/广告也会过滤已删除父级页面或资源位。
- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`；前端不再调用旧 `/api/content/mini-program/**`，统一改为 `/api/admin-config/content/mini-program/**`。

### 购票列表配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 购票 | GET | `/api/admin-config/purchase/menus` | query `sceneType=TICKET` | `List<PurchaseMenuItemView>` | 查询购票列表配置 |
| 购票 | GET | `/api/admin-config/purchase/menus/{menuNo}` | path `menuNo` | `PurchaseMenuItemView` | 查询购票配置详情 |
| 购票 | POST | `/api/admin-config/purchase/menus` | `PurchaseMenuUpsertRequest` | `PurchaseMenuItemView` | 新增或更新购票列表项，保存后刷新 Redis |
| 购票 | DELETE | `/api/admin-config/purchase/menus/{menuNo}` | path `menuNo` | `null` | 软删除购票列表项并刷新 Redis |

### 票务中心

`/api/admin-config/ticket/**` 是后端管理平台票务中心原生接口，覆盖前端 `/trade/ticket/products`、`/trade/ticket/inventory`、`/trade/ticket/rules`、`/trade/ticket/audit`。旧 `/api/admin-config/purchase/menus` 保留给小程序购票入口卡片配置，不再承载完整票种实名和库存日历。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 票务商品 | GET | `/api/admin-config/ticket/products` | query `keyword?`, `publishStatus?`, `productType?`, `categorySection?`, `channel?`, `page/current=1`, `size/pageSize=20` | `PageResult<TicketProductView>` | 分页查询门票、当日票、双日票、年卡、套票、跨业态套餐、渠道票、快速通、明星见面会；`productType=sameDay` 可筛当日票，`productType=doubleDay` 可筛双日票，`productType=package` 可筛套餐，`categorySection=fastPass/mascot/package` 可直接筛快速通、明星见面会或套餐分区 |
| 票务商品 | GET | `/api/admin-config/ticket/products/{id}` | path `id=productCode/dbId` | `TicketProductView` | 查询票务商品详情，返回票种实名、核验、每日售卖时间、入园时间、加购和审计记录 |
| 票务商品 | POST | `/api/admin-config/ticket/products` | `TicketProductUpsertRequest`，`productCode` 可省略 | `TicketProductView` | 新增票务商品；未传 `productCode` 时后端生成；`productType=mascot` 时强制 `categorySection=mascot`，分类名若仍是「快速通」等种子值会改成「见面会」 |
| 票务商品 | PUT | `/api/admin-config/ticket/products/{id}` | `TicketProductUpsertRequest`，`productCode` 可省略 | `TicketProductView` / 业务错误 | 编辑票务商品；未传 `productCode` 时沿用 path 对应商品编码；已发布商品返回 `TICKET_PRODUCT_PUBLISHED_LOCKED`；选见面会时同样强制分区和分类名，避免残留快速通 |
| 票务商品 | POST | `/api/admin-config/ticket/products/sort` | `{ "orderedIds": ["商品数据库ID", "..."] }` | `{ "updatedCount": 2, "orderedIds": ["..."] }` | 批量调整展示排序；`orderedIds` 必须覆盖全部未删除商品且不可重复；已发布商品允许排序，不触发正文写保护 |
| 票务商品 | PATCH | `/api/admin-config/ticket/products/{id}/status` | `{ "publishStatus": "pendingReview", "operator": "admin" }` | `TicketProductView` | 提交审核、审核通过、下线或归档 |
| 票务审核 | POST | `/api/admin-config/ticket/products/{id}/submit-review` | `{ "operator": "admin", "remark": "提交审核" }` | `TicketProductView` | 独立提交发布审核路径，推进 `pendingReview` 并追加 `auditRecords` |
| 票务审核 | GET | `/api/admin-config/ticket/audits` | query `keyword?`, `auditStatus=pending/approved/rejected/offline/archived/draft?`, `page/current=1`, `size/pageSize=20` | `PageResult<TicketProductAuditView>` | 查询票务发布审核队列，返回商品、检查项、提交人、审核人和驳回原因 |
| 票务审核 | GET | `/api/admin-config/ticket/audits/{auditId}` | path `auditId`，兼容 `productCode` | `TicketProductAuditView` | 查询审核详情和商品完整检查项 |
| 票务审核 | POST | `/api/admin-config/ticket/audits/{auditId}/approve` | `{ "operator": "admin", "remark": "审核通过" }` | `TicketProductView` | 仅待审核商品可通过，通过后进入 `published` 并追加审核流水 |
| 票务审核 | POST | `/api/admin-config/ticket/audits/{auditId}/reject` | `{ "operator": "admin", "remark": "驳回原因" }` | `TicketProductView` | 仅待审核商品可驳回，驳回后回到 `draft` 并记录驳回原因 |
| 库存日历 | GET | `/api/admin-config/ticket/inventory` | query `productId?`, `skuId?`, `startDate?`, `endDate?`, `publishStatus?`, `saleStatus?`；`page/current/size/pageSize` 可传但忽略 | `PageResult<TicketInventoryDayView>` | 按日期范围返回整段库存和价格日历，不按分页截断；未持久化日期会按商品票种合成默认日历行 |
| 库存日历 | PUT | `/api/admin-config/ticket/inventory/{id}` | `TicketInventoryDayUpdateRequest` | `TicketInventoryDayView` | 编辑单日票价、总库存、安全线、发布状态和售卖状态 |
| 库存日历 | POST | `/api/admin-config/ticket/inventory/batch` | `TicketInventoryBatchUpdateRequest` | `{ updatedCount, skippedCount, failedItems[] }` | 批量改价改库存按 `productId + startDate/endDate` 覆盖整段已生成日历，不使用列表分页；未传日期范围时仍按 `items[]` 逐条更新；不存在或无更新字段计入 skipped |
| 票码实例 | GET | `/api/admin-config/ticket/instances` | query `ticketNo?`, `orderNo?`, `productId?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<TicketInstance>` | 读取 `admin_ticket_instance`，支持票码、订单、商品和状态筛选 |
| 票码实例 | GET | `/api/admin-config/ticket/instances/{ticketNo}` | path `ticketNo` | `TicketInstance` | 返回票码详情，并附带 `operationLogs[]` 操作流水 |
| 票码实例 | POST | `/api/admin-config/ticket/instances/{ticketNo}/void` | `reason`, `operator?` | `TicketInstance` | 将票码置为 `voided`、清零剩余次数，并写入 `admin_ticket_instance_operation_log`；操作人按控制台登录态写 `账号编号/登录名` |
| 票码实例 | POST | `/api/admin-config/ticket/instances/{ticketNo}/resend` | 无 | `TicketInstance` | 记录最近补发时间和补发次数，并写入操作流水；操作人按控制台登录态写 `账号编号/登录名`，不伪造三方触达结果 |
| 票务核销 | GET | `/api/admin-config/ticket/verifications` | query `keyword?`, `status?`, `productType?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<TicketVerificationRecord>` | 读取票码 `verify` 操作流水；`keyword` 覆盖流水号、票码、订单号和票名，支持门票类型和核销操作时间（分钟格式 `YYYY-MM-DD HH:mm`）筛选 |
| 年卡资产 | GET | `/api/admin-config/ticket/annual-cards` | query `keyword?`, `mobile?`, `idCard?`, `orderNo?`, `memberNo?`, `cardNo?`, `status?`, `productCode?`, `createdAtStart?`, `createdAtEnd?`, `activatedAtStart?`, `activatedAtEnd?`, `page/current=1`, `size/pageSize=20` | `PageResult<AnnualCardAsset>` | 查询会员年卡资产，支持会员、手机号、证件、订单、卡号、状态和商品过滤 |
| 年卡资产 | GET | `/api/admin-config/ticket/annual-cards/{cardId}` | path `cardId/cardNo/orderItemNo` | `AnnualCardAsset` | 查询年卡详情，返回商品、持有人、有效期、激活、入园方式、订单和操作日志字段 |
| 年卡资产 | POST | `/api/admin-config/ticket/annual-cards/{cardId}/activate` | `{ "faceCaptureConfirmed": true, "physicalCardNo?": "...", "activationStoreId?": "...", "activationStoreName?": "...", "remark?": "..." }` | `AnnualCardAsset` | 仅允许 `PENDING_ACTIVATION` 年卡线下人脸确认后激活；`activationStoreName` 可缺省或为空；后端按 `cardRule` 计算有效期、回填会员编号并同步年卡履约快照；`activatedBy/activationLogs[].operator/statusLogs[].operator` 按控制台登录态写 `账号编号/登录名` |
| 年卡资产内部只读 | GET | `/api/admin-config/mini-program/members/annual-cards` | query `externalUserId?`, `memberNo?`, `status?`, `page/current=1`, `size/pageSize=20` | `{ list[], total, statusCounts }` | 仅供 BFF 按小程序登录态转发读取当前会员年卡资产；GET 固定放行控制台登录鉴权，写方法不放行 |
| 年卡资产内部只读 | GET | `/api/admin-config/mini-program/members/annual-cards/{cardId}` | path `cardId/cardNo/orderItemNo`，query `externalUserId?` | `AnnualCardAsset` | 仅供 BFF 转发年卡详情；GET 固定放行控制台登录鉴权，仍按会员身份限制非本人年卡 |

字段和枚举：

- `TicketProductView` 对齐前端 `TicketProduct`：包含 `productCode/sortOrder/title/productType/categorySection/classifyName/admissionMode/capacityMode/fulfillmentType/realNameRequired/requiredFields/travelerSlotMode/verificationMethods/entryMethods/usageInstructionHtml/cardRule/coverImages/tags/minPrice/maxPrice/stockMode/saleStartAt/saleEndAt/dailySaleStartTime/dailySaleEndTime/visitStartAt/visitEndAt/blackoutDates/entryTimeText/entryAddress/notice/refundRule/offlineSaleEnabled/offlineIssueMode/posTerminalScope/gateDeviceScope/verificationChannels/idCardVerificationRequired/memberCodeVerificationRequired/manualFallbackEnabled/addons/auditRecords/skuRules/packageItems/publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`。

> 2026-07-20 兼容：管理端商品保存请求中 `classifyName` 允许缺省——更新保留原值，新建按分区种子；发布前仍必须非空（`ADMIN_TICKET_CLASSIFY_NAME_MISSING`）。详见 `changes/2026-07-20-ticket-classify-name-upsert-compat.md`。
- `classifyName` 为票务分类展示名称，创建/编辑必填；发布前缺失返回 `ADMIN_TICKET_CLASSIFY_NAME_MISSING`。该值来自后台持久化，禁止按 `categorySection/productType` 运行时翻译。
- `sortOrder` 为展示排序整数，从 1 开始；列表/详情/创建/编辑响应均返回。默认查询顺序为 `sortOrder ASC, updatedAt DESC, id ASC`。
- `POST /api/admin-config/ticket/products/sort` 按 `orderedIds` 全量覆盖排序；空列表返回 `ADMIN_TICKET_PRODUCT_SORT_IDS_REQUIRED`，重复 ID 返回 `ADMIN_TICKET_PRODUCT_SORT_IDS_DUPLICATED`，缺失/未知/越权返回 `ADMIN_TICKET_PRODUCT_SORT_SCOPE_MISMATCH`。排序属于展示编排元数据，允许调整已发布商品，不触发 `TICKET_PRODUCT_PUBLISHED_LOCKED`。
- `dailySaleStartTime` 和 `dailySaleEndTime` 为每日售卖时间，格式 `HH:mm`，新增/编辑时为空默认 `00:00` 和 `16:00`，后端校验开始时间必须早于截止时间；`entryTimeText` 为空默认 `10:00-16:00`。
- 新增/编辑商品时 `productCode` 可不传；后端生成形如 `TICKET_yyyyMMddHHmmss_xxxxxxxx` 的唯一编码。`skuRules[].variantCode` 可不传，后端按 SKU 生成并保证本商品内唯一；显式重复会返回业务错误。
- 已发布票务商品不允许通过 `PUT /ticket/products/{id}` 修改商品正文，返回 `TICKET_PRODUCT_PUBLISHED_LOCKED`；价格库存仍通过 `/ticket/inventory/**` 维护。
- `skuRules` 对齐前端 `TicketSkuRule`：包含 `variantCode/name/audience/basePrice/marketPrice/minQuantity/maxQuantity/travelerSlotMode/travelerRoles/requiredFields/mobileRequired/certificateRequired/qualificationRule/verificationMethod/zhiyoubaoGoodsCode/offlineIdentityRequired/refundRule/packagePersonCount/packageComposition/dayMode`。`zhiyoubaoGoodsCode` 是普通智游宝门票的真实商品编码，普通 `TICKET_VOUCHER` 门票出票会作为智游宝 `<goodsCode>` 使用；年卡 `annualPass/annualCard` 和快速通 `fastPass` 不要求填写。普通智游宝门票未配置时小程序创建票务订单返回 `ORDER_TICKET_ZHIYOUBAO_GOODS_CODE_MISSING`。`productType=combo` 时 `packagePersonCount` / `packageComposition` / `dayMode` 均为可选；`dayMode` 有值时仅允许 `sameDay|doubleDay`；当日套餐缺 `badgeText` 时后端仍可按 `dayMode=sameDay` 自动补 `当日票`。
- `publishStatus` 支持 `draft`、`pendingReview`、`published`、`offline`、`archived`。
- `productType` 支持 `singleDay`、`sameDay`、`doubleDay`、`annualPass`、`combo`、`package`、`night`、`channel`、`monthPass`、`activityPass`、`multiUseCard`、`fastPass`、`mascot`；`sameDay` 展示为“当日票”，`doubleDay` 展示为“双日票”，`combo` 展示为“套票”，`package` 展示为“套餐”，`fastPass` 展示为“快速通”，`mascot` 展示为“明星见面会”。`package` 不得复用 `combo`；保存时强制 `categorySection=package`，缺 `classifyName` 时种子为「套餐」。双日票强制使用 `TICKET_VOUCHER`，配置成其它履约类型返回 `ADMIN_TICKET_DOUBLE_DAY_FULFILLMENT_INVALID`，提交审核/发布前仍必须为每个 SKU 配好智游宝商品编码。当日双日票继续通过 `badgeText=当日票` 保留只在当天展示的语义；二维码隐藏认订单项快照 `productType=doubleDay`，或任意 `productType=combo`（含当日/双日套票）。跨业态套餐主码由智游宝门票子项出票，全部子项核销后 `qrDisplayStatus=GRAY`。
- `packageItems[]` 仅 `productType=package` 必填，非套餐保存为空数组。子项字段：`itemNo/itemType/itemTypeText/itemName/quantity/unitOriginalPriceCent/unitSettlePriceCent/audienceText/location/description/includes/itemDetails/bookingRule/usageRule/usageRuleNote/fulfillmentType/fulfillmentTypeText/refProductCode/couponTemplateId/gift`。`itemDetails[]` 是分类明细，餐饮按饮品/主食/小食/甜品/赠品，POS 兑换券用 `category=券明细`，行字段 `name/quantity/unit/text`。`itemType` 支持 `DINING/TICKET/PHOTO/FAST_PASS/MASCOT/THEATER/MALL_COUPON`；`fulfillmentType` 支持 `MEMBER_COUPON/ZHIYOUBAO/LOCAL_FAST_PASS/APK`（`FAST_PASS/MASCOT/THEATER` 默认 `LOCAL_FAST_PASS`，历史 `APK` 保存时归一为 `LOCAL_FAST_PASS`）。缺子项返回 `ADMIN_TICKET_PACKAGE_ITEMS_REQUIRED`，非法类型返回 `ADMIN_TICKET_PACKAGE_ITEM_TYPE_INVALID` / `ADMIN_TICKET_PACKAGE_FULFILLMENT_INVALID`，发券子项缺券模板返回 `ADMIN_TICKET_PACKAGE_COUPON_REQUIRED`，`itemNo` 重复返回 `ADMIN_TICKET_PACKAGE_ITEM_NO_DUPLICATE`。
- `fulfillmentType` 支持 `TICKET_VOUCHER`、`LOCAL_FAST_PASS_VOUCHER`、`ANNUAL_CARD_ASSET`。年卡商品默认 `ANNUAL_CARD_ASSET`，快速通和明星见面会默认 `LOCAL_FAST_PASS_VOUCHER`，均免实名并使用本地二维码履约，普通门票默认 `TICKET_VOUCHER`；年卡 `cardRule` 至少包含 `activationRequired/activationMode/validityStartMode/validDays/validMonths/entryMethods/physicalCardSupported/faceActivationRequired`。
- `TicketInventoryDayView.id` 为库存日历编辑 ID，前端 PUT 时原样放入 path；`saleStatus` 支持 `onSale`、`soldOut`、`closed`、`restricted`。
- 票务库存统计按库存编号、SKU 和游玩日期读取实际订单占用：`soldStock` 为原始日历已售加订单库存 `CONFIRMED` 数量，`lockedStock` 为原始锁定加 `LOCKED` 数量；`availableStock=max(totalStock-soldStock-lockedStock-safetyStock,0)`。取消释放及退款库存不计入动态占用，统计按数量而非订单笔数。编辑库存不会把显示统计写回原始已售/锁定，避免重复扣减；总量调整仍保护当前已售加锁定的下限。前端继续直接读取这三个字段。
- `TicketInventoryBatchUpdateRequest` 仍可用 `items[]` 用 `id`/`inventoryNo` 或 `productCode/productId + skuId + date/inventoryDate + timeSlot?` 定位；仅更新已持久化记录，返回 `updatedCount/skippedCount/failedItems[]`。若同时传 `productId/productCode + startDate + endDate`，按日期范围覆盖已生成库存，忽略 `items[]`。
- 列表 `GET /ticket/inventory` 忽略 `page/current/size/pageSize`，按 `startDate/endDate` 返回整段日历。前端无需改分页参数，批量用本次查询结果即可覆盖筛选区间。
- 票码实例接口读取 `admin_ticket_instance`；`status` 支持 `unused/used/partiallyUsed/refunded/voided/expired`，列表和详情默认只返回脱敏会员、持有人手机号和证件展示字段。
- 票码作废必须提交 `reason`，后端写入操作流水，`operationType=void`；补发写入 `operationType=resend`，只记录补发动作，不伪造三方短信、模板消息或文件触达成功。
- 票码作废仅允许 `unused/partiallyUsed`，其他状态返回 `ADMIN_TICKET_INSTANCE_VOID_STATUS_INVALID`；票码不存在返回 `ADMIN_TICKET_INSTANCE_NOT_FOUND`。
- `TicketProductAuditView.auditId` 形如 `{productCode}_AUDIT`；`checks[]` 包含 `basic/sku/channel/traveler/zhiyoubao/inventory`，状态为 `passed/failed`，用于发布审核页直接展示阻断项；`zhiyoubao` 检查只阻断普通智游宝门票，年卡、快速通和明星见面会返回通过。
- 原生票务核销流水 `/ticket/verifications` 支持票码、订单号、门票类型、核销时间和状态筛选；票务商品结构化字段深度落库继续按后续业务批次推进。
- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`；需具备 `API_ADMIN_TICKET_*` 对应 API 权限。

### 商城中心

`/api/admin-config/mall/**` 是后端管理平台商城中心原生接口，覆盖前端 `/trade/mall/products`、`/trade/mall/categories`、`/trade/mall/recommendations`、`/trade/mall/gifts`、`/trade/mall/inventory`。商城商品可通过 `ticketProductCodes/ticketBundleRules` 关联已存在票务商品；后端只校验票务商品编码，不在商城配置阶段扣减票务库存。

UAT 状态（2026-06-09）：`admin_mall_*` 表和商城权限已存在，登录态商城列表类接口返回 200，但当前商城配置数据为空；`/api/admin-config/mall/ticket-options` 返回 200 且可返回票务商品选项。新增/编辑、详情和状态变更需准备测试数据后继续联调。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 商城商品 | GET | `/api/admin-config/mall/products` | query `keyword?`, `publishStatus?`, `saleStatus?`, `productType?`, `businessScope?`, `shelfStatus?`, `healthFlag?`, `categoryId?`, `merchantId?`, `channel?`, `updatedStartAt?`, `updatedEndAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<ProductView>` | 分页查询 SPU、SKU、规格、媒体、配送、售后、业务域、货架健康和票务关联字段 |
| 商城商品 | GET | `/api/admin-config/mall/products/{id}` | path `id=spuId/productCode/dbId` | `ProductView` | 查询商城商品详情 |
| 商城商品 | POST | `/api/admin-config/mall/products` | `ProductUpsertRequest`，`productCode?` 可省略 | `ProductView` | 新增商城商品；未传 `productCode` 时后端按 `spuId` 或业务流水号自动生成 |
| 商城商品 | PUT | `/api/admin-config/mall/products` | `ProductUpsertRequest`，`spuId/productCode?` | `ProductView` | 兼容 collection PUT 保存商品；业务行为与商品 upsert 一致 |
| 商城商品 | PUT | `/api/admin-config/mall/products/{id}` | `ProductUpsertRequest` | `ProductView` | 编辑商城商品 |
| 商城商品 | PATCH | `/api/admin-config/mall/products/{id}/status` | `{ "publishStatus": "published", "saleStatus": "onSale", "operator": "admin" }` | `ProductView` | 变更发布状态或售卖状态；进入 `published` 或 `onSale` 前会跑发布检查 |
| 商城商品 | PATCH/POST | `/api/admin-config/mall/products/{id}/operation` | `operation/operationType/action`, `reason?`, `remark?`, `operator?` | `ProductView` | 执行 `submitReview/publish/offline/archive/deleteDraft`；`POST` 为兼容别名，后端校验来源状态；`publish` 前会跑发布检查；`archive/deleteDraft` 会阻断已售/锁定库存、推荐位或赠品引用 |
| 商城商品 | POST | `/api/admin-config/mall/products/{id}/publish-check` | path `id=spuId/productCode/dbId` | `PublishCheckResult` | 返回发布检查项，包含 `severity/actionHint/targetPath`；检查项覆盖 `baseInfo/category/mainImage/detail/sku/stock/delivery/afterSale/channel/recommendGiftConflict` |
| 商城分类 | GET | `/api/admin-config/mall/categories` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<CategoryView>` | 查询分类层级、图标、Banner 和关联商品数 |
| 商城分类 | POST | `/api/admin-config/mall/categories` | `CategoryUpsertRequest`，`categoryId?` 可省略 | `CategoryView` | 新增商城分类；未传 `categoryId` 时后端自动生成；`parentId` 必须存在且不能指向自身或子孙分类 |
| 商城分类 | PUT | `/api/admin-config/mall/categories` | `CategoryUpsertRequest`，`categoryId?` | `CategoryView` | 兼容 collection PUT 保存分类；同样校验父级存在和防环 |
| 商城分类 | PUT | `/api/admin-config/mall/categories/{id}` | `CategoryUpsertRequest` | `CategoryView` | 编辑商城分类；同样校验父级存在和防环 |
| 商城分类 | PATCH | `/api/admin-config/mall/categories/{id}/operation` | `operation/operationType/action`, `reason?`, `operator?` | `CategoryView` | 执行 `enable/disable/archive/deleteDraft` 分类运营动作；`deleteDraft` 仅允许草稿分类并软删除；`archive/deleteDraft` 会阻断子分类、商品或推荐位引用 |
| 搜索推荐 | GET | `/api/admin-config/mall/recommendations` | query `keyword?`, `publishStatus?`, `placement?`, `page/current=1`, `size/pageSize=20` | `PageResult<RecommendationView>` | 查询首页推荐、搜索热词、分类货架和购物车推荐 |
| 搜索推荐 | POST | `/api/admin-config/mall/recommendations` | `RecommendationUpsertRequest`，`poolId?` 可省略 | `RecommendationView` | 新增推荐池或热搜词；未传 `poolId` 时后端自动生成 |
| 搜索推荐 | PUT | `/api/admin-config/mall/recommendations` | `RecommendationUpsertRequest`，`poolId?` | `RecommendationView` | 兼容 collection PUT 保存推荐池或热搜词 |
| 搜索推荐 | PUT | `/api/admin-config/mall/recommendations/{id}` | `RecommendationUpsertRequest` | `RecommendationView` | 编辑推荐池或热搜词 |
| 赠品规则 | GET | `/api/admin-config/mall/gifts` | query `keyword?`, `publishStatus?`, `conditionType?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<GiftRuleView>` | 查询满额赠、满件赠、指定商品赠、券模板赠送和库存限制 |
| 赠品规则 | POST | `/api/admin-config/mall/gifts` | `GiftRuleUpsertRequest`，`giftRuleId?` 可省略 | `GiftRuleView` | 新增赠品规则；未传 `giftRuleId` 时后端自动生成 |
| 赠品规则 | PUT | `/api/admin-config/mall/gifts` | `GiftRuleUpsertRequest`，`giftRuleId?` | `GiftRuleView` | 兼容 collection PUT 保存赠品规则 |
| 赠品规则 | PUT | `/api/admin-config/mall/gifts/{id}` | `GiftRuleUpsertRequest` | `GiftRuleView` | 编辑赠品规则 |
| 赠品规则 | PATCH | `/api/admin-config/mall/gifts/{id}/status` | `{ "publishStatus": "published", "operator": "admin" }` | `GiftRuleView` | 变更赠品规则发布状态 |
| 库存配送 | GET | `/api/admin-config/mall/inventory` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<InventoryRecordView>` | 查询 SKU 价格、库存、仓点、渠道和配送限制 |
| 库存配送 | PUT | `/api/admin-config/mall/inventory/{id}` | `InventoryUpdateRequest` | `InventoryRecordView` | 编辑 SKU 价格、库存、仓点、渠道和配送限制 |
| 库存配送 | GET | `/api/admin-config/mall/delivery/options` | 无 | `DeliveryOptions` | 返回配送模板和自提点选项，包含 `providerCode/providerName/billingRuleText/regionRuleText/enabled` |
| 票务选择 | GET | `/api/admin-config/mall/ticket-options` | query `keyword?`, `limit=50` | `List<TicketProductOption>` | 查询可关联票务商品，供商城套票、加购票、赠票选择器使用 |

补充：`/api/admin-config/mini-program/mall/**` 是给 BFF 用的内部公开别名，不是 `hkp-admin` 直接调用入口。这组路径已加入 admin-config `publicPaths`，不要求控制台登录态；BFF 再基于这些接口做首页、分类、商品详情、推荐位、赠品和收藏链路聚合。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 内部商城商品 | GET | `/api/admin-config/mini-program/mall/products` | query `keyword?`, `categoryId?`, `merchantId?`, `page/current=1`, `size/pageSize=20` | `PageResult<ProductView>` | BFF 内部读取小程序可见商品；只返回 `published/onSale/miniProgram` 商品 |
| 内部商城商品 | GET | `/api/admin-config/mini-program/mall/products/{id}` | path `id=spuId/productCode/dbId` | `ProductView` | BFF 内部读取小程序可见商品详情；非可售商品直接返回 `BFF_MALL_PRODUCT_NOT_AVAILABLE` |
| 内部商城分类 | GET | `/api/admin-config/mini-program/mall/categories` | query `keyword?`, `page/current=1`, `size/pageSize=20` | `PageResult<CategoryView>` | BFF 内部读取小程序可见商城分类 |
| 内部商城分类 | GET | `/api/admin-config/mini-program/mall/categories/tree` | query `keyword?`, `page/current=1`, `size/pageSize=200` | `PageResult<CategoryView>` | BFF 内部读取小程序可见商城分类树 |
| 内部商城推荐 | GET | `/api/admin-config/mini-program/mall/recommendations` | query `keyword?`, `placement?`, `page/current=1`, `size/pageSize=20` | `PageResult<RecommendationView>` | BFF 内部读取小程序可见推荐位 |
| 内部商城赠品 | GET | `/api/admin-config/mini-program/mall/gifts` | query `keyword?`, `page/current=1`, `size/pageSize=20` | `PageResult<GiftRuleView>` | BFF 内部读取小程序可见赠品规则，只返回当前生效窗口内数据 |

字段和枚举：

- `ProductView` 对齐前端 `MallProduct`：包含 `spuId/productCode/title/subtitle/categoryIds/brandName/characterName/merchantId/merchantName/productType/businessScope/linkedBizId/linkedBizTitle/linkedBizRuleText/memberLevelCodes/pointsPrice/shelfStatus/healthFlags/fulfillmentMethods/tags/salesText/minPrice/maxPrice/marketMinPrice/marketMaxPrice/saleStatus/saleStartAt/saleEndAt/mainImageUrl/galleryImages/detailImages/detailHtml/shareTitle/shareImageUrl/servicePhone/paramGroups/limitPerOrder/limitPerMember/canRefund/canAfterSale/afterSaleRule/couponIds/promotionText/recommendProductIds/specGroups/skus/shippingRule/auditRecords/ticketProductCodes/ticketBundleRules/publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`。
- 商城票务联动字段：`ticketProductCodes` 为关联票务商品编码数组；`ticketBundleRules` 为套票、加购票或赠票规则数组。保存时后端校验编码必须存在于 `admin_ticket_product` 且未删除。
- `productType` 支持 `normal`、`exchange`、`gift`、`virtual`；前端提交 `physical/pointsExchange/ticketLinked/hotelLinked/memberBenefit` 时后端会兼容映射到现有存储枚举。`saleStatus` 支持 `onSale`、`offSale`、`soldOut`、`preSale`。
- `ProductUpsertRequest.mainImageUrl` 草稿态可为空；发布检查会拦截缺少基础信息、已发布分类、主图、详情、有效 SKU、可售库存、配送模板、售后规则、小程序渠道和推荐赠品冲突等问题。`PublishCheckItem.targetPath` 分别回传 `basic`、`basic.categoryIds`、`media.mainImageUrl`、`media.detail`、`sku`、`sku.stock`、`trade.shippingRule.deliveryTemplateId`、`trade.afterSaleRule`、`marketing.channels`、`marketing`，供前端定位表单步骤。
- `PATCH /api/admin-config/mall/products/{id}/status` 若把商品从非发布/非可售状态切到 `published` 或 `onSale`，会复用 `publish-check` 规则；失败返回 `400 ADMIN_MALL_PRODUCT_PUBLISH_CHECK_FAILED` 和首个阻断原因，避免旧状态接口绕过发布检查。
- `PATCH/POST /api/admin-config/mall/products/{id}/operation` 会校验商品状态流：`submitReview` 仅支持 `draft/offline`，`publish` 支持 `draft/pendingReview/offline`，`offline` 支持 `pendingReview/published`，`archive` 支持 `draft/offline`，`deleteDraft` 仅支持 `draft`；非法状态返回 `ADMIN_MALL_PRODUCT_STATUS_TRANSITION_INVALID`。
- 商品 `archive/deleteDraft` 若存在已售或锁定 SKU、推荐位引用、赠品适用或赠品商品引用，返回 `ADMIN_MALL_PRODUCT_DELETE_DRAFT_REFERENCED`。
- 商城分类保存会校验 `parentId`：父级不存在或已归档返回 `ADMIN_MALL_CATEGORY_PARENT_NOT_FOUND`，指向自身返回 `ADMIN_MALL_CATEGORY_PARENT_SELF_INVALID`，指向子孙分类返回 `ADMIN_MALL_CATEGORY_PARENT_DESCENDANT_INVALID`。
- 商城分类 `deleteDraft` 仅允许草稿分类；`archive/deleteDraft` 若存在子分类、关联商品或推荐位引用，返回 `ADMIN_MALL_CATEGORY_DELETE_DRAFT_REFERENCED`。
- `RecommendationView/RecommendationUpsertRequest` 支持 `sourceRefType/sourceRefId/sourceRefIds/sourceRefLabel`，供前端保存推荐源引用。
- `GiftRuleView/GiftRuleUpsertRequest` 支持 `couponTemplateIds`，列表响应同时返回 `issuedCount/lockedCount/remainingCount/unavailableReason`。
- 商城金额字段单位统一为分：`price/minPrice/maxPrice/marketPrice/costPrice/freightAmount/freeShippingThreshold` 均为整数分；前端不得按元提交。
- 商城库存字段语义：`stock` 为当前可售库存，`totalStock` 为总库存，`soldStock` 为已售，`lockedStock` 为锁定，`safetyStock` 为安全线。`PUT /mall/inventory/{id}` 会同步库存记录和 SKU 快照，不接受负库存。
- `shippingRule.shippingMode` 支持 `express`、`pickup`、`none`；`warehouseId` 支持 `centralWarehouse`、`parkStore`、`hotelConcierge`、`pickupPoint`。
- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`；需具备 `API_ADMIN_MALL_*` 对应 API 权限。

### 营销中心

`/api/admin-config/marketing/**` 是后端管理平台营销中心原生接口，覆盖前端 `/customer/marketing/campaigns`、`/customer/marketing/coupons`、`/customer/marketing/coupon-packages`、`/customer/marketing/coupon-batches`、`/customer/marketing/coupon-codes`、`/customer/marketing/third-party-coupons`、`/customer/marketing/claim-activities`、`/customer/marketing/issue-tasks`、`/customer/marketing/member-coupon-assets`、`/customer/marketing/segments`、`/customer/marketing/budgets`、`/customer/marketing/mutex-schemes`。前端代理路径应使用 `/admin-config/marketing/**`，不要继续使用裸 `/marketing/**` mock 路径。

`/api/admin-config/activity-center/free-claim-activities/**` 是活动中心“免费领券”新闭环前缀，底层复用既有 `admin_marketing_claim_activity` 活动事实和 CRM 券实例，不新建第二套活动表。新建接口会为 P0 固定策略补 `activityType=couponCenter/placement=couponCenter/displayTab=recommend/claimMethod=manualClaim/memberScope=all` 等默认值，旧 `/api/admin-config/marketing/claim-activities` 仍保持显式字段必填规则。

| 领域 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 活动中心免费领券 | GET | `/api/admin-config/activity-center/free-claim-activities` | query `activityName?/keyword?`, `activityStatus?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询免费领券活动卡配置 |
| 活动中心免费领券 | GET | `/api/admin-config/activity-center/free-claim-activities/{activityId}` | path `activityId` | `MarketingRecord` | 查询活动配置、入口、礼品、统计和审计字段 |
| 活动中心免费领券 | POST | `/api/admin-config/activity-center/free-claim-activities` | `FreeClaimActivityPayload` | `MarketingRecord` | 创建草稿免费领券活动；请求里的 `activityId/activityCode/giftItems[].giftId/pagePath/sharePath` 由后端忽略并生成，P0 固定投放和手动领取字段由新前缀补默认值 |
| 活动中心免费领券 | PUT | `/api/admin-config/activity-center/free-claim-activities/{activityId}` | `FreeClaimActivityPayload` | `MarketingRecord` | 编辑免费领券活动；仅 `draft/paused` 允许编辑，其他状态返回 `ADMIN_ACTIVITY_CENTER_FREE_CLAIM_UPDATE_NOT_ALLOWED` |
| 活动中心免费领券 | PATCH | `/api/admin-config/activity-center/free-claim-activities/{activityId}/operation` | `{ operationType=publish/pause/resume/end/syncStock, remark?, operator? }` | `MarketingRecord` | 发布、暂停、恢复、结束和库存同步，状态流复用营销领券活动；`publish/resume` 会先跑发布检查，普通券子项按 `issueBatchId -> batchId -> giftObjectId` 解析发券批次并校验批次绑定模板，批次状态 `running/pending` 视为可用于排期发布，通过后强制返回 `publishStatus=published`，并按活动时间窗返回 `activityStatus=scheduled/running/ended`，不再出现发布 200 但仍为草稿 |
| 活动中心免费领券 | GET | `/api/admin-config/activity-center/free-claim-activities/{activityId}/records` | query `keyword?`, `couponStatus/status?`, `memberNo?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 按活动维度查询会员领取记录，底层为 `coupon-instances?activityId=...` 同源券实例 |
| 活动中心免费领券 | GET | `/api/admin-config/activity-center/free-claim-activities/{activityId}/effects` | path `activityId` | `MarketingRecord` | 返回活动维度券实例统计，包含 `totalCount/availableCount/lockedCount/usedCount/expiredCount/voidedCount/memberCount/packageCount/redeemRate/claimedCount/usedCount/conversionOrderCount/conversionAmount` |
| 活动中心免费领券 | POST | `/api/admin-config/activity-center/free-claim-activities/{activityId}/publish-check` | path `activityId` | `{ passed, blockers[], warnings[] }` | 发布前检查活动名称、时间、礼品、小程序入口生成状态；普通券 `giftItems[].giftObjectId` 语义为发券批次 ID，后端按 `issueBatchId -> batchId -> giftObjectId` 查 `COUPON_BATCH`，再校验批次绑定 `templateId/couponTemplateId/templateNo` 对应的券模板存在、启用/上架、库存可用、与活动时间窗存在可发放/可领取交集；批次状态 `running/pending` 不再被误判为未启用；检查失败通过 `blockers[]` 返回，并区分“发券批次”和“优惠券模板” |
| 活动 | GET | `/api/admin-config/marketing/campaigns` | query `keyword?`, `publishStatus?`, `executeStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询营销活动、入口、预算、目标人群和关联对象 |
| 活动 | GET | `/api/admin-config/marketing/campaigns/{id}` | path `id=campaignId/dbId` | `MarketingRecord` | 查询营销活动详情 |
| 活动 | POST | `/api/admin-config/marketing/campaigns` | `MarketingCampaignPayload` | `MarketingRecord` | 新增营销活动；请求里的 `campaignId/activityCode` 由后端忽略并生成，响应统一返回服务端事实 `campaignId/activityCode` |
| 活动 | PUT | `/api/admin-config/marketing/campaigns/{id}` | `MarketingCampaignPayload` | `MarketingRecord` | 编辑营销活动；请求里的 `campaignId/activityCode` 会被后端忽略，服务端事实编号保持不变 |
| 优惠券模板 | GET | `/api/admin-config/marketing/coupons` | query `keyword?`, `publishStatus?`, `couponType?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询券面、有效期、适用范围和发放规则 |
| 优惠券模板 | GET | `/api/admin-config/marketing/coupons/{id}` | path `id=couponTemplateId/dbId` | `MarketingRecord` | 查询优惠券模板详情 |
| 优惠券模板 | POST | `/api/admin-config/marketing/coupons` | `MarketingCouponTemplatePayload` | `MarketingRecord` | 新增优惠券模板；`couponTemplateId/couponCode` 由后端生成并忽略前端伪传；折扣券保存时会把 `discountPercent/maxDiscountCent` 同步到 promotion 同源模板；若同时配置多个 `applicableBusinessTypes/applicableSceneTypes`，promotion 同源模板会写成 `sceneType=ALL`；若配置 `validityType=afterClaim` 和 `validDaysAfterClaim`，promotion 同源模板会保存相对有效期规则；若配置 `refundReturnPolicy`，promotion 同源模板会同步真实退款返还口径，后续退款退券不再统一走全退逻辑；请求里的 `issueRules[].status` 会被后端忽略 券模板支持券详情四项展示配置 `usageThresholdText/applicableScopeText/claimSourceText/usageInstructionHtml`（模板顶层字符串；前三项 ≤500 字保留换行，`usageInstructionHtml` 为服务端加固后的富文本正文，去 script/事件属性/javascript: 地址）；四项随模板保存并同步到 promotion 同源模板，GET 列表/详情原样返回，缺失或空串代表未配置；冻结模板仅更新四项不触碰交易规则，复制模板会带上四项；超长报 `ADMIN_MARKETING_COUPON_DISPLAY_TEXT_TOO_LONG`；|
| 优惠券模板 | PUT | `/api/admin-config/marketing/coupons/{id}` | `MarketingCouponTemplatePayload` | `MarketingRecord` | 编辑优惠券模板；请求里的 `couponTemplateId/couponCode` 会被后端忽略，服务端事实编号保持不变；折扣券保存时会把 `discountPercent/maxDiscountCent` 同步到 promotion 同源模板；若同时配置多个 `applicableBusinessTypes/applicableSceneTypes`，promotion 同源模板会写成 `sceneType=ALL`；若配置 `validityType=afterClaim` 和 `validDaysAfterClaim`，promotion 同源模板会保存相对有效期规则；若配置 `refundReturnPolicy`，promotion 同源模板会同步真实退款返还口径，后续退款退券不再统一走全退逻辑；请求里的 `issueRules[].status` 会被后端忽略 券模板支持券详情四项展示配置 `usageThresholdText/applicableScopeText/claimSourceText/usageInstructionHtml`（模板顶层字符串；前三项 ≤500 字保留换行，`usageInstructionHtml` 为服务端加固后的富文本正文，去 script/事件属性/javascript: 地址）；四项随模板保存并同步到 promotion 同源模板，GET 列表/详情原样返回，缺失或空串代表未配置；冻结模板仅更新四项不触碰交易规则，复制模板会带上四项；超长报 `ADMIN_MARKETING_COUPON_DISPLAY_TEXT_TOO_LONG`；|
| 券包 | GET | `/api/admin-config/marketing/coupon-packages` | query `keyword?`, `packageStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询券包模板和会员券包记录 |
| 券包 | POST | `/api/admin-config/marketing/coupon-packages` | `MarketingCouponPackagePayload` | `MarketingRecord` | 新增券包；`packageId/packageCode/publishStatus/packageStatus/lockStatus/availableStock/batchCount/instanceCount/issuedPackageCount/redeemedPackageCount/linked*/riskTags/memberRecords/auditRecords` 由后端生成或忽略 |
| 券包 | PUT | `/api/admin-config/marketing/coupon-packages/{id}` | `MarketingCouponPackagePayload` | `MarketingRecord` | 编辑券包；请求里的 `packageId/packageCode` 会被后端忽略，服务端事实编号保持不变；模板状态、库存水位、统计和关联关系继续由专用状态流/建批接口维护，通用更新不会接受这些服务端事实字段 |
| 券包 | POST | `/api/admin-config/marketing/coupon-packages/{id}/grant` | `MarketingCouponPackageGrantPayload` | `MarketingRecord` | 赠送券包给单个会员；请求只使用手机号和发放参数，不接收或返回会员内部标识，也不再接受 `items/packageItems/couponItems` 覆盖包内券规则；包内券只从券包模板事实源读取，响应返回发放汇总 `taskId/memberNo/memberName/memberPhone/packageNos/couponNos/successCount/failCount/skippedCount/taskStatus/syncStatus` |
| 券包 | POST | `/api/admin-config/marketing/coupon-packages/{id}/copy` | `{ packageName?, remark?, operator? }` | `MarketingRecord` | 复制券包模板；复制包内券配置并重置 `linkedBatchIds/memberRecords/riskTags/instanceCount/issuedPackageCount` 等运行态字段 |
| 券包 | PATCH | `/api/admin-config/marketing/coupon-packages/{id}/operation` | `{ operationType=stop/void/restore/archive, remark?, voidReason?, operator? }` | `MarketingRecord` | 操作券包模板状态；`void` 会把模板 `availableStock` 置 0 并补 `人工作废` 风险标签；兼容旧前端：当 `id` 实际为会员券包实例号 `packageNo`，或动作是 `expire/unlock/extend/freeze/unfreeze/refundReturn` 这类实例动作时，后端会转入券包实例状态流 |
| 券包 | POST | `/api/admin-config/marketing/coupon-packages/{id}/batches` | `MarketingCouponPackageBatchPayload` | `MarketingRecord` | 基于券包模板创建券包批次；请求只接收券包批次字段，后端会忽略普通发券批次遗留字段 `templateId/templateTitle/couponTemplateId/batchType/externalBatchNo` 和服务端事实字段 `availableStock/lockedStock/approvalStatus/batchStatus/riskLevel/linkedActivityIds/linkedTaskIds/auditRecords`；模板 `batchCount/linkedBatchIds` 会回写，并把 `draft/editable` 模板切到 `active/batchRelated` |
| 券包实例 | GET | `/api/admin-config/marketing/coupon-package-instances` | query `keyword?`, `memberNo?`, `packageNo?`, `packageId/couponPackageId?`, `source?`, `packageStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 从 CRM 会员券实例按 `packageNo` 聚合，返回 `packageNo/packageId/packageName/memberNo/memberPhone/source/sourceId/sourceName/couponNos/packageStatus/claimAt/expiredAt/operationRecords` |
| 券包实例 | GET | `/api/admin-config/marketing/coupon-package-instances/{packageNo}` | path `packageNo` | `MarketingRecord` | 按券包实例号回查包内券实例；不存在返回 `ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND` |
| 券包实例 | PATCH | `/api/admin-config/marketing/coupon-package-instances/{packageNo}/operation` | `{ operationType=void/expire/unlock, reason?, remark?, operator? }` | `MarketingRecord` | 按 `packageNo` 聚合包内真实会员券实例执行作废、标记过期或释放锁定；不存在返回 `ADMIN_MARKETING_COUPON_PACKAGE_INSTANCE_NOT_FOUND` |
| 券实例 | GET | `/api/admin-config/marketing/coupon-instances` | query `keyword?`, `couponStatus/status?`, `memberNo?`, `couponTemplateId?`, `batchId?`, `issueTaskId?`, `activityId?`, `packageNo?`, `source?`, `orderNo?`, `businessType?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询会员券实例，支持活动、券包、订单号和业态精确过滤；`memberPhone` 已脱敏；后台执行发券任务生成的新券实例会继承真实 `couponTemplateId/couponTemplateName`，不再回落到占位值 `coupon_template`；小程序按 `activityId` 手动领券产生的 `couponNo` 也会同步写入这里，可直接按 `activityId/source=claimActivity` 回查 |
| 券实例 | GET | `/api/admin-config/marketing/coupon-instances/statistics` | query 同券实例列表过滤参数 | `MarketingRecord` | 基于真实 CRM 券实例统计 `totalCount/availableCount/lockedCount/usedCount/expiredCount/voidedCount/memberCount/packageCount/redeemRate`；活动维度统计会包含小程序手动领券产出的同源 CRM 券实例 |
| 券实例 | POST | `/api/admin-config/marketing/coupon-instances/export` | body `filters?`, `columns?`, `exportFormat=xlsx/csv`, `operator?` | `MarketingRecord` | 创建 queued 导出任务，落库筛选快照和当前匹配总数；文件由异步 worker 生成到 NG 静态目录，不返回假下载链接；CSV 按传入列顺序输出中文表头，券状态/业务类型/发放来源/退款返还状态输出中文展示值，并强制补齐券名、用户手机号、用户昵称、领取时间和核销时间 |
| 券实例 | GET | `/api/admin-config/marketing/coupon-instances/{couponNo}` | path `couponNo` | `MarketingRecord` | 查询单张会员券实例详情，返回 `activityId/activityName/packageNo/packageId/packageName/orderNo/businessType/storeName/operatorName/deviceId/refundReturnStatus/operationRecords` 等前端可读字段；定向发券生成的新券会回显真实 `couponTemplateId/couponTemplateName/batchId/sourceId/sourceName`，不暴露会员内部标识；小程序手动领券生成的券实例也会回显 `source=claimActivity/sourceName=activityName` 和对应活动身份 |
| 券实例 | PATCH | `/api/admin-config/marketing/coupon-instances/{couponNo}/operation` | `operationType=void/expire/unlock/extend/freeze/unfreeze/refundReturn`, `newExpiredAt?`, `orderNo?`, `afterSaleNo?`, `reason?`, `idempotencyKey?`, `remark?`, `operator?` | `MarketingRecord` | 支持券实例作废、标记过期、释放锁定、延期、冻结、解冻和人工退款返还；操作写入 `operationRecords`，延期真实更新 `validEndAt`，退款返还写 `refundReturnStatus=returned`；非延期操作不需要传 `newExpiredAt`，不会再因空延期时间触发 PostgreSQL 参数类型 500；若命中历史 CRM 券且 `promotion_member_coupon` 缺行，后端会按 CRM 券实例和会员小程序身份先补齐同源资产，再重放本次运营动作 |
| 券实例 | GET | `/api/admin-config/marketing/coupon-instances/{couponNo}/verify-history` | query `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 读取 `admin_coupon_verification` 真实核销流水；无流水返回空分页 |
| 会员券资产 | GET | `/api/admin-config/marketing/member-coupon-assets` | query `keyword?`, `couponStatus/status?`, `memberNo?`, `couponTemplateId?`, `source?`, `businessType?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 按会员聚合 CRM 券实例，返回会员脱敏手机号、状态分布和最新券资产 |
| 会员券资产 | POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant` | `couponTemplateId/templateId`, `batchId?`, `sendNumber/quantity/count?`, `issueItems?`, `couponItems?`, `operator?`, `remark?` | `MarketingRecord` | 基于真实会员档案创建 CRM 发券任务、收件人和会员券实例；普通优惠券即时发券支持 `issueItems[]`，返回本次生成 `couponNos` |
| 会员券通知 | POST | `/api/admin-config/marketing/member-coupon-assets/{memberNo}/grant-and-notify` | `{ couponTemplateId, idempotencyKey, data, page?, miniprogramState?, lang?, operator?, remark? }` | `GrantAndNotifyMemberCouponResponse` | 在发券前预检 `coupon-issued` 模板；同一幂等键同参数只发一张券，随后推送微信订阅消息；不接收 `phone/openId`，从 CRM 当前会员身份解析目标 |
| 券批次 | GET | `/api/admin-config/marketing/coupon-batches` | query `keyword?`, `batchStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询发券批次、库存、预算和活动占用 |
| 券批次 | POST | `/api/admin-config/marketing/coupon-batches` | `MarketingCouponBatchPayload` | `MarketingRecord` | 新增券批次；请求里的 `batchId` 由后端忽略并生成；请求只接收运营显式确认的批次业务配置，后端不再静默补默认 `batchName/batchType/stockLimitMode/sendNumber/budgetAmount/validityType/effectType/channels/startAt`；`finite` 库存模式缺 `totalStock`、`afterIssue` 缺 `validDaysAfterIssue`、`fixedHour/afterDays` 缺对应延迟字段时返回稳定业务校验错误；`templateId` 既可绑定优惠券模板，也可在“从券包创建批次”场景下绑定券包模板，`templateTitle` 统一按真实模板/券包事实回填 |
| 券批次 | PATCH | `/api/admin-config/marketing/coupon-batches/{id}/status` | `MarketingCouponBatchStatusPayload` | `MarketingRecord` | 暂停、恢复、终止和作废类状态调整 |
| 券批次 | PATCH | `/api/admin-config/marketing/coupon-batches/{id}/stock` | `MarketingCouponBatchStockPayload` | `MarketingRecord` | 增减批次总库存和可用库存 |
| 券码 | GET | `/api/admin-config/marketing/coupon-codes` | query `keyword?`, `publishStatus?`, `codeType?`, `codeStatus/status?`, `couponTemplateId/templateId/templateNo?`, `batchId/issueBatchId?`, `exchangeStatus?`, `issueTaskId/taskId?`, `activityId/claimActivityId?`, `memberNo?`, `memberPhone/phone?`, `exchangeMemberNo?`, `exchangeMemberPhone/exchangePhone?`, `importBatchNo?`, `providerName?`, `externalBatchNo?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询自有券码、三方券码、核销和退款返还状态；`size/pageSize` 默认 20，最大 5000；返回 `couponNo/exchangeCode/exchangeCodeDisplay/legacyExchangeCode/exchangeCodeGeneratedAt/exchangeStatus/exchangeMemberNo/exchangeMemberName/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo/issuedCouponNos`；`couponNo` 是内部台账号，新生成自有码的 `exchangeCode` 是 8 位短兑换码，会员手机号默认脱敏；关键字支持内部号、短兑换码、历史长码、外部码、发出券号、兑换会员和手机号；该列表与导出中心 `exportObject=couponCode` 同源 |
| 券码批次台账 | GET | `/api/admin-config/marketing/coupon-codes/batch-ledgers` | 无 | `MarketingRecord[]` | 按生成/导入批次聚合券码台账，一次返回 `batchKey/importBatchNo/batchName/codeType/couponTemplateName/batchId/batchTitle/exportTotal/redeemedCount/unassignedCount/abnormalCount/usedRate/createdAt/operator`；异常口径为 `locked/syncFailed/voided`；管理端点「台账」应走此接口，不要再分页扫全量 `/coupon-codes` |
| 券码 | POST | `/api/admin-config/marketing/coupon-codes/generate` | `MarketingCouponCodeBatchGeneratePayload` | `MarketingRecord[]` | 系统生成自有券码，单次最多生成 100000 条，超过返回 `ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE`；请求继续承接 `codePrefix/defaultCodeStatus` 运营输入，仍忽略 `successCount/failedCount/fileName` 这类伪结果字段；响应返回本次生成的券码记录数组，超过 200 张时为避免响应过大只返回空数组，实际张数以请求 `generateTotal` 和批次台账为准；后端为每条记录生成 8 位短 `exchangeCode` 写入 `promotion_coupon_exchange_code` 供小程序兑换，`couponNo` 只保留为内部台账号并回填到 `legacyExchangeCode` 便于排查 |
| 券码 | POST | `/api/admin-config/marketing/coupon-codes/import` | `MarketingCouponCodeImportPayload` | `MarketingRecord[]` | 导入三方券码码包，单次最多写入 100000 条，超过返回 `ADMIN_MARKETING_COUPON_CODE_BATCH_TOO_LARGE`；请求继续承接 `codePrefix/defaultCodeStatus/fileName/externalCouponNo/exchangeCode`，仍忽略 `successCount/failedCount` 这类伪结果字段；响应返回导入后的券码记录数组，超过 200 张时只返回空数组；`externalCouponNo/importFileName/importBatchNo/exchangeCode/exchangeCodeDisplay` 会按真实导入码和文件/批次名回写；后端不会强制把外部码改写成内部 `couponNo` |
| 券码 | PATCH | `/api/admin-config/marketing/coupon-codes/{id}/status` | `MarketingCouponCodeStatusPayload` | `MarketingRecord` | 作废、退款返还、三方券同步重试等状态调整；停用、作废、过期会同步影响小程序兑换表，已兑换状态不会被后台状态调整覆盖回可用 |
| 三方券模板 | GET | `/api/admin-config/marketing/third-party-coupons` | query `keyword?`, `providerCode?`, `templateStatus/status?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<ThirdPartyCouponRecord>` | 分页查询三方兑换券模板和库存汇总 |
| 三方券模板 | POST | `/api/admin-config/marketing/third-party-coupons` | `thirdPartyCouponId?`, `couponName`, `providerCode?`, `providerName?`, `couponType?`, `faceValueCent?`, `salePriceCent?`, `validStartAt?`, `validEndAt?`, `operator?` 及扩展字段 | `ThirdPartyCouponRecord` | 新增三方券模板；只保存后台库存配置，不调用供应商 API |
| 三方券模板 | GET | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}` | path `thirdPartyCouponId` | `ThirdPartyCouponRecord` | 查询三方券模板详情，不存在返回 `ADMIN_THIRD_PARTY_COUPON_NOT_FOUND` |
| 三方券模板 | PUT | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}` | 同新增字段 | `ThirdPartyCouponRecord` | 编辑三方券模板 |
| 三方券模板 | PATCH | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/operation` | `operation/operationType/action=enable/disable/archive`, `templateStatus?`, `remark?`, `operator?` | `ThirdPartyCouponRecord` | 变更模板运营状态；不触发智游宝、深大或 BFF worker |
| 三方券批次 | GET | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` | query `keyword?`, `batchStatus/status?`, `uploadStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<ThirdPartyCouponRecord>` | 查询指定模板下的三方券导入批次 |
| 三方券批次 | POST | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches` | `batchName`, `providerBatchNo?`, `codes/codeRows/rows/items[]` | `ThirdPartyCouponRecord` | JSON 直传券码行创建导入批次；后端忽略 `batchId/importBatchId/uploadRecordId/fileId/fileName/importFileName/fileUrl/fileHash/traceId/taskStatus/parseStatus/operator`、顶层 `defaultCodeStatus/uploadStatus/syncStatus/successCount/failCount/failureCount` 和行级 `codeStatus/status`，批次身份、上传记录、状态、统计字段统一以后端状态机和解析事实为准 |
| 三方券批次 | POST | `/api/admin-config/marketing/third-party-coupons/{thirdPartyCouponId}/batches:upload` | `multipart/form-data`：`file`、`batchName`、`providerBatchNo?`、`duplicateStrategy?`、`remark?`、`idempotencyKey?` | `ThirdPartyCouponRecord` | 上传 `.xlsx` 文件创建导入批次；服务端保存原文件、解析券码、写入批次/上传记录/券码库存，返回 `batchId/importBatchNo/uploadRecordId/importTaskId/fileId/fileName/fileHash/fileUrl/taskStatus/uploadStatus/parseStatus/totalCount/successCount/failCount/duplicateCount/skippedCount/failureRows[]/failedFileId/failedDownloadUrl/codeInventoryUrl/traceId/nextActions[]` |
| 三方券批次 | PATCH | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/operation` | `operation/operationType/action=pause/resume/close/void/archive`, `batchStatus?`, `remark?`, `operator?` | `ThirdPartyCouponRecord` | 变更批次状态；`void` 会作废本批次 `available/failed` 库存码 |
| 三方券上传记录 | GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/upload-records` | query `keyword?`, `status/uploadStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<ThirdPartyCouponRecord>` | 查询批次导入上传记录和失败行快照 |
| 三方券上传记录 | POST | `/api/admin-config/marketing/third-party-coupon-uploads/{uploadRecordId}/failures/export` | `operator?` | `ThirdPartyCouponRecord` | 创建 `queued` 导出任务；后台根据上传失败快照生成 CSV 文件到 NG 静态目录并回填 `downloadUrl/filePath/fileSizeBytes/status=finished` |
| 三方券批次 | GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/statistics` | path `batchId` | `ThirdPartyCouponRecord` | 统计 `totalCount/availableCount/lockedCount/usedCount/voidedCount/expiredCount/failedCount` |
| 三方券码库存 | GET | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes` | query `keyword?`, `codeStatus/status?`, `page/current=1`, `size/pageSize=20` | `PageResult<ThirdPartyCouponRecord>` | 分页查询指定批次三方券码库存 |
| 三方券码库存 | POST | `/api/admin-config/marketing/third-party-coupon-batches/{batchId}/codes/export` | `keyword?`, `codeStatus/status?`, `operator?` | `ThirdPartyCouponRecord` | 创建 `queued` 导出任务；后台按筛选条件生成 CSV 码清单到 NG 静态目录，单次最多导出 50000 条 |
| 领券活动 | GET | `/api/admin-config/marketing/claim-activities` | query `keyword?`, `activityStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询免费领券和积分兑换领券活动 |
| 领券活动 | POST | `/api/admin-config/marketing/claim-activities` | `MarketingClaimActivityPayload` | `MarketingRecord` | 新增领券活动；请求里的 `activityId/activityCode/giftItems[].giftId` 由后端忽略并生成或维护；创建请求不再要求前端提交 `pagePath/sharePath`，后端会按投放位生成 `pagePath/sharePath/entryStatus` 或返回未生成状态；当前版本若 `giftItems[].giftType=couponPackage`，后端会直接返回 `ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED`，不再接受只选券包模板、没有券包批次事实源的假礼品配置 |
| 领券活动 | PATCH | `/api/admin-config/marketing/claim-activities/{id}/operation` | `MarketingClaimActivityOperationPayload` | `MarketingRecord` | 发布、暂停、恢复、结束和库存同步 |
| 小程序领券活动只读 | GET | `/api/admin-config/mini-program/marketing/claim-activities/{activityId}` | path `activityId` | `MiniProgramClaimActivityView` | 小程序/BFF 内部读取已发布活动礼品；该路径在 admin-config public paths 中开放只读，不要求管理端 JWT；响应只含活动身份、状态、时间窗、入口、`claimMethod`、`giftItems[]` 和 `claimable`，BFF `/api/bff/promotion/coupons/claim` 传 `activityId` 时仅支持 `claimMethod=manualClaim` |
| 新人注册礼 | GET | `/api/admin-config/marketing/new-user-gifts` | query `keyword?`, `activityStatus?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询新人注册礼活动，返回活动身份、发布时间窗、弹窗文案和触发/发放/展示统计 |
| 新人注册礼 | GET | `/api/admin-config/marketing/new-user-gifts/{id}` | path `id=activityId` | `MarketingRecord` | 查询单个新人注册礼活动详情 |
| 新人注册礼 | POST | `/api/admin-config/marketing/new-user-gifts` | `MarketingNewUserGiftPayload` | `MarketingRecord` | 新增新人注册礼活动；请求里的 `activityId/activityCode/triggeredCount/issuedCount/failedCount/shownCount/confirmedCount/claimedPackageCount` 由后端忽略并生成或统计；`giftItems[]` 至少 1 项普通券礼品，当前运营口径可配置 5 项 |
| 新人注册礼 | PUT | `/api/admin-config/marketing/new-user-gifts/{id}` | `MarketingNewUserGiftPayload` | `MarketingRecord` | 编辑新人注册礼活动；运行态统计和记录事实仍由后端维护 |
| 新人注册礼 | PATCH | `/api/admin-config/marketing/new-user-gifts/{id}/operation` | `{ "operation": "publish|pause|resume|end", "operator?": "..." }` | `MarketingRecord` | 发布、暂停、恢复、结束新人注册礼活动；发布时会校验时间窗重叠和礼品配置完整性 |
| 新人注册礼记录 | GET | `/api/admin-config/marketing/new-user-gifts/{id}/records` | query `memberNo?`, `memberPhone?`, `issueStatus?`, `popupStatus?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询新人注册礼触发记录，返回会员、触发、发放、弹窗状态和真实 `couponNos[]` |
| 新人注册礼记录 | POST | `/api/admin-config/marketing/new-user-gifts/{id}/records/{recordId}/retry` | `{ "operator?": "...", "triggerScene?": "manualRetry" }` | `MarketingRecord` | 重试失败或待处理的新人礼发放记录，复用真实发券任务链，不伪造成功状态 |
| 小程序新人礼当前态 | GET | `/api/admin-config/mini-program/marketing/new-user-gift` | query `memberNo` | `MiniProgramNewUserGiftView \| null` | BFF 内部读取当前会员待展示新人礼；该路径在 admin-config public paths 中开放，不要求管理端 JWT |
| 小程序新人礼触发 | POST | `/api/admin-config/mini-program/marketing/new-user-gift/trigger` | `{ "memberNo": "...", "triggerScene?": "register", "operator?": "miniProgram" }` | `MiniProgramNewUserGiftView \| null` | BFF 在手机号授权成功后触发新人礼发放；已存在待展示记录时直接回当前记录 |
| 小程序新人礼确认 | POST | `/api/admin-config/mini-program/marketing/new-user-gift/{activityId}/confirm` | `{ "memberNo": "...", "recordId": "...", "action": "shown\|confirmed\|closed", "operator?": "miniProgram" }` | `{ popupStatus, confirmedAt? }` | BFF 回写新人礼弹窗展示、确认或关闭状态 |
| 发券任务 | GET | `/api/admin-config/marketing/issue-tasks` | query `keyword?`, `taskStatus?`, `approvalStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询定向、分群、导入和自动化发券任务 |
| 发券任务 | POST | `/api/admin-config/marketing/issue-tasks` | `MarketingIssueTaskPayload` | `MarketingRecord` | 新增发券任务；请求里的 `taskId` 由后端忽略并生成；`SINGLE` 单会员模式支持直接提交 `targetMobile`/`mobile`，后端会按手机号解析收件会员，不再要求前端显式填写会员编号；定向发券普通优惠券内容项支持 `issueItems[]`，可按 `couponTemplateId/templateId + couponBatchId/batchId + sendNumber/quantity/count` 建任务；创建请求里的 `targetMemberNo/targetMemberName/memberVerifyStatus/importFileName/memberFileList` 会被后端忽略，`issueItems[].itemType=couponPackage` 当前直接返回稳定业务错误 |
| 发券任务 | PATCH | `/api/admin-config/marketing/issue-tasks/{id}/operation` | `MarketingIssueTaskOperationPayload` | `MarketingRecord` | 提交审批、审批通过、执行、暂停、重试和取消；`execute/retry` 同步执行普通券任务时，顶层响应回填本次生成 `couponNos[]` 以及 `successCount/failCount/skippedCount`，并按真实批次/模板事实补齐新券实例的 `couponTemplateId/couponTemplateName/batchTitle` |
| 发券任务 | GET | `/api/admin-config/marketing/issue-tasks/{id}/recipients` | query `page/current=1`, `size/pageSize=20`, `status?`, `keyword?`, `chunkNo?` | `PageResult<MarketingRecord>` | 分页查询发券任务收件人，响应 `{ total, list }` |
| 发券任务 | GET | `/api/admin-config/marketing/issue-tasks/{id}/failures` | query `page/current=1`, `size/pageSize=20`, `keyword?`, `chunkNo?` | `PageResult<MarketingRecord>` | 分页查询失败收件人，返回 `recipientStatus/failureReason/retryCount/couponNos/packageNos` |
| 发券任务 | POST | `/api/admin-config/marketing/issue-tasks/{id}/failures/export` | `operator?`, `filters?` | `MarketingRecord` | 创建 `queued` 导出任务；后台基于真实失败行生成 CSV 文件到 NG 静态目录，完成后返回 `exportTaskId/exportId/downloadUrl/filePath/objectKey/fileName/totalCount/fileSizeBytes/fileSize` |
| 发券任务 | POST | `/api/admin-config/marketing/issue-tasks/{id}/failures/retry` | `operator?`, `remark?` | `MarketingRecord` | 重试失败收件人，复用发券任务运营动作，不伪造成功数量 |
| 人群分组 | GET | `/api/admin-config/marketing/segments` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询动态、静态和导入人群分组 |
| 人群分组 | POST | `/api/admin-config/marketing/segments` | `MarketingSegmentPayload` | `MarketingRecord` | 新增人群分组 |
| 预算与核销 | GET | `/api/admin-config/marketing/budgets` | query `keyword?`, `reconcileStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询预算使用、券实例和核销流水汇总 |
| 互斥规则 | GET | `/api/admin-config/marketing/mutex-schemes` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MarketingRecord>` | 分页查询优惠共享互斥矩阵和特殊券规则 |
| 互斥规则 | GET | `/api/admin-config/marketing/mutex-schemes/{id}` | path `id=schemeId/dbId` | `MarketingRecord` | 查询共享互斥方案详情 |
| 互斥规则 | POST | `/api/admin-config/marketing/mutex-schemes` | `MarketingMutexSchemePayload` | `MarketingRecord` | 新增共享互斥方案 |
| 互斥规则 | PUT | `/api/admin-config/marketing/mutex-schemes` | `MarketingMutexSchemePayload`，需含 `schemeId/id/recordId` 任一字段 | `MarketingRecord` | 兼容 collection PUT 编辑共享互斥方案 |
| 互斥规则 | PUT | `/api/admin-config/marketing/mutex-schemes/{id}` | `MarketingMutexSchemePayload` | `MarketingRecord` | 编辑共享互斥方案 |

字段和规则：

- `MarketingRecord` 会按前端 `Marketing*` 类型字段原样展开，后端同时保留 `recordId/title/publishStatus/status/payload` 管理索引。
- 列表统一支持 `page/current`、`size/pageSize`，默认 `1/20`，最大 `200`；`GET /coupon-codes` 单页最大 `5000`。批次台账请用 `GET /coupon-codes/batch-ledgers`，不要对全量券码循环分页。
- 后端保存完整前端配置快照到 JSONB，并抽取业务主键、标题、发布状态、运行状态做筛选索引；`POST /issue-tasks` 同时写 `admin_marketing_issue_task` 快照和真实 `crm_coupon_issue_task`。
- `POST/PUT /marketing/coupons` 保存模板时，如果前端只传 `applicableObjectIds` 未显式传 `targetScope`，后端会按对象集合推导并同步 promotion `target_scope/target_ids`；`stackingPolicyId` 也会回退同步到 `promotion_coupon_template.mutual_group_code`，保证小程序可用券过滤和互斥组试算使用真实模板口径。
- `POST/PUT /marketing/coupons` 保存模板时，如果配置 `validityType=afterClaim` 和 `validDaysAfterClaim`，后端会同步写入 promotion `validity_type/valid_days_after_claim`；后续小程序领券生成的会员券有效期按领取时刻计算，不再只依赖模板固定 `validStartAt/validEndAt`。
- `POST/PUT /marketing/coupons` 保存模板时，如果配置 `refundReturnPolicy=returnOnFullRefund/noReturnAfterRedeem/manualReview/partialReturn`，后端会同步写入 promotion `refund_return_policy`；后续 `/api/bff/promotion/coupons/refund-return` 会按模板口径返回 `returned/pendingReview/notReturned`，不再所有券统一直接返还。
- `PATCH /issue-tasks/{id}/operation` 支持 `operation`、`operationType`、`action` 兼容字段。`execute/retry` 仅同步处理 `SINGLE` 和小批量 `IMPORT/SEGMENT`；当前版本未启用异步发券 worker，大批量或无显式小批量收件人的任务直接返回 `400 ADMIN_MARKETING_ISSUE_TASK_ASYNC_WORKER_REQUIRED`，不再落 `READY/PENDING` 假闭环。
- 该行为已随 `3cdc8b4` 发布到 UAT；`GET http://47.99.149.184:8086/actuator/health` 返回 `200 UP`，匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 和匿名 `PATCH /api/admin-config/marketing/issue-tasks/task-smoke/operation` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /issue-tasks`、`PATCH /issue-tasks/{id}/operation` 的单会员发券模式现在支持直接从 `targetMobile` 解析收件人手机号；前端隐藏的 `targetMemberNo/targetMemberName` 只保留为上下文信息，后端执行时不再要求必须显式传 `mobile` 才能创建或执行单会员发券任务。
- 该行为已随 `5183e35` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `UP`，匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 和匿名 `PATCH /api/admin-config/marketing/issue-tasks/task-smoke/operation` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /issue-tasks` 创建任务时不会再接受名单导入模式遗留的 `importFileName/memberFileList`，旧前端即使误传，后端也会直接忽略，不把它们写成任务事实。
- 该行为已随 `09056e1` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `UP`，匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 和匿名 `POST /api/admin-config/marketing/issue-tasks` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /issue-tasks` 现在兼容定向发券普通优惠券内容项 `issueItems[]`：每个内容项可提交 `couponTemplateId/templateId`、`couponBatchId/batchId`、`sendNumber/quantity/count`，后端会同步回填旧链路仍在读取的顶层 `couponTemplateId/batchId/estimatedCoupons`。`PATCH /issue-tasks/{id}/operation` 执行时，未匹配到会员的手机号会按内容项和数量展开失败收件人行，不再只记一条聚合失败。
- `POST /issue-tasks` 若提交 `issueItems[].itemType=couponPackage`，当前会直接返回 `400 ADMIN_MARKETING_ISSUE_TASK_COUPON_PACKAGE_UNSUPPORTED`；这条链路还没开放券包批次和包内券快照，不再允许旧前端或手工请求伪造券包内容项。
- 该行为已随 `754068e` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `UP`，匿名 `GET /api/admin-config/marketing/issue-tasks?page=1&size=1` 和匿名 `POST /api/admin-config/marketing/issue-tasks` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /coupon-packages/{id}/grant` 仍只要求手机号和发放参数；后端按手机号查询 `crm_member_profile`，创建 `PACKAGE_GRANT` 小任务，并同步生成 `crm_member_coupon_instance`、收件人和发放流水。
- `POST /coupon-packages/{id}/grant` 不再接受请求里的 `items/packageItems/couponItems` 覆盖包内券配置；赠送动作只读取券包模板中的 `packageItems` 事实源。若券包未配置包内券，后端直接返回 `400 ADMIN_MARKETING_COUPON_PACKAGE_ITEMS_REQUIRED`。
- `POST /coupon-packages/{id}/grant` 的响应已收紧为“发放汇总对象”，不再把券包模板详情和本次发放结果混在一层；模板库存和实例数如需刷新，前端应重新读取券包详情/列表。
- `POST /coupon-packages`、`PUT /coupon-packages/{id}` 现在会忽略 `publishStatus/packageStatus/lockStatus/availableStock/batchCount/instanceCount/issuedPackageCount/redeemedPackageCount/linked*/riskTags/memberRecords/auditRecords` 这类服务端事实字段；券包模板创建/编辑只承接运营配置，状态、库存和实例关系继续由后端生成或专用接口维护。
- `POST /coupon-packages` 现在不再静默补券包模板默认业务决策。创建请求必须显式提交 `packageName/packageType/packageStockMode/claimLimitPerMember/channels/effectiveAt/expiredAt/packageItems[]`；`packageStockMode=finite` 时必须提交 `totalStock`。包内券 `packageItems[]` 还必须显式提交 `couponTemplateId/quantity/validityType/effectType`；`validityType=afterIssue` 时必须带 `validDaysAfterIssue`，`validityType=fixed` 时必须带 `effectStartAt/effectEndAt`，`effectType=fixedHour/afterDays` 时必须带对应延迟字段。缺字段统一返回 `400 ADMIN_MARKETING_COUPON_PACKAGE_FIELD_REQUIRED`，非法枚举或非正数返回 `400 ADMIN_MARKETING_COUPON_PACKAGE_FIELD_INVALID`。
- `POST /coupon-packages/{id}/copy` 会复制包内券配置，但重置 `linkedBatchIds/memberRecords/riskTags/instanceCount/issuedPackageCount/redeemedPackageCount` 等运行态字段；复制后的模板初始 `packageStatus=draft`、`lockStatus=editable`。
- `PATCH /coupon-packages/{id}/operation` 是券包模板状态流，不再复用会员券包实例操作；支持 `stop/void/restore/archive`，其中 `void` 会把模板 `availableStock` 置 0 并追加 `人工作废` 风险标签。
- `POST /coupon-packages/{id}/batches` 会创建真实券包批次，并把模板 `batchCount/linkedBatchIds` 回写；模板若仍是 `draft/editable`，会同步切到 `active/batchRelated`。
- `POST /coupon-packages/{id}/batches` 现在只接收券包批次 DTO 字段；旧前端即使误传普通发券批次字段 `templateId/templateTitle/couponTemplateId/batchType/externalBatchNo`，或误传 `availableStock/lockedStock/approvalStatus/batchStatus/riskLevel/linkedActivityIds/linkedTaskIds/auditRecords` 这类服务端事实字段，后端也会直接忽略，并继续按路径里的 `packageId` 和模板事实生成批次。
- `POST /coupon-packages/{id}/batches` 现在不再静默补券包批次默认投放策略。创建请求必须显式提交 `batchName/stockLimitMode/sendNumber/budgetAmount/validityType/effectType/startAt/endAt/channels/settlementSubject`；`stockLimitMode=finite` 时必须提交 `totalStock`，`validityType=afterIssue` 时必须提交 `validDaysAfterIssue`，`effectType=fixedHour/afterDays` 时必须提交对应延迟字段。缺字段统一返回 `400 ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_REQUIRED`，非法枚举或非正数返回 `400 ADMIN_MARKETING_COUPON_PACKAGE_BATCH_FIELD_INVALID`。
- `POST /coupon-batches` 现在不再静默补默认批次业务决策。创建请求必须显式提交 `templateId/batchName/batchType/stockLimitMode/sendNumber/budgetAmount/validityType/effectType/startAt/channels`；`stockLimitMode=finite` 时必须提交 `totalStock`，`validityType=afterIssue` 时必须提交 `validDaysAfterIssue`，`effectType=fixedHour/afterDays` 时必须提交对应延迟字段。缺字段统一返回 `400 ADMIN_MARKETING_COUPON_BATCH_FIELD_REQUIRED`，非法枚举或非正数返回 `400 ADMIN_MARKETING_COUPON_BATCH_FIELD_INVALID`。
- `POST /coupon-batches` 的 `templateTitle` 不再接受前端默认或伪传值，后端会按 `templateId` 读取真实模板标题后再落库和回响应；`templateId` 当前既支持真实 `couponTemplateId`，也支持“从券包创建批次”场景下的 `packageId`。
- `POST /claim-activities` 当前版本不接受 `giftItems[].giftType=couponPackage`；如果旧前端或手工请求继续提交只选券包模板、但没有券包批次和包内券快照的礼品项，后端会直接返回 `400 ADMIN_MARKETING_CLAIM_ACTIVITY_COUPON_PACKAGE_UNSUPPORTED`，要求先使用普通优惠券批次礼品。
- `POST /new-user-gifts`、`PUT /new-user-gifts/{id}` 当前固定只承接“新人注册礼”这一类自动发券活动：后端会强制 `activityType=newUserGift`、`triggerType=register`、`memberScope=newlyRegistered`、`dedupeScope=member`，并忽略前端伪传的 `activityId/activityCode/triggeredCount/issuedCount/failedCount/shownCount/confirmedCount/claimedPackageCount` 等运行态字段。
- `POST /new-user-gifts`、`PUT /new-user-gifts/{id}` 的 `giftItems[]` 至少需要 1 项普通券礼品，当前运营口径可配置 5 项；每项必须显式提交 `giftObjectId/couponTemplateId`，后端会按真实券模板回填 `couponName/displayName/templateName/amountText/thresholdText/validityText` 等展示字段，不再把运营礼品名 `giftObjectName` 当作券名返回；`couponType=GIFT` 或 0 元模板的 `amountText` 返回 `专享`。缺字段统一返回 `400 ADMIN_NEW_USER_GIFT_FIELD_REQUIRED`，非法枚举返回 `400 ADMIN_NEW_USER_GIFT_FIELD_INVALID`。
- `PATCH /new-user-gifts/{id}/operation` 支持 `publish/pause/resume/end`。`publish/resume` 会按活动 `startAt/endAt` 实时推导 `activityStatus=scheduled/running/ended`，并阻断同时间窗内第二个已发布新人礼活动。
- `GET /new-user-gifts/{id}/records` 返回会员触发记录，字段包括 `recordId/memberNo/memberName/memberPhone/triggerScene/triggerAt/issueStatus/issueMessage/couponNos/packageNo/popupStatus/popupShownAt/confirmedAt/retryCount/taskId`。
- `POST /new-user-gifts/{id}/records/{recordId}/retry` 只允许重试 `pending/failed` 记录；重试仍走真实发券任务、券实例、收件人和流水表，不再 mock 成功。
- `POST /mini-program/marketing/new-user-gift/trigger` 会按会员事实链触发一次真实新人礼发放；命中待展示记录时直接返回当前 `recordId/activityId/popupTitle/popupSubtitle/popupButtonText/popupImageUrl/giftItems[]/couponNos[]/popupStatus`，不再要求前端自己拼 3 张礼品卡。
- `POST /mini-program/marketing/new-user-gift/{activityId}/confirm` 只接受 `shown/confirmed/closed` 三种动作；`shown` 仅回写曝光，`confirmed/closed` 都会把弹窗状态收口到 `confirmed`，同时补 `confirmedAt`。
- `POST /claim-activities` 现在不再静默补活动投放策略。创建请求必须显式提交 `activityName/activityType/batchId/placement/displayTab/claimMethod/eligibilityType/participateLimitType/giftJoinType/giftSendType/claimLimitPerMember/sortOrder/startAt/endAt/giftItems[]`；`eligibilityType!=all` 时必须提交 `eligibilityRules[]`，`participateLimitType=total/period` 时必须提交对应次数字段，`giftItems[]` 必须显式带 `giftType/giftObjectId/giftTotalCount/sendNumber`。缺字段统一返回 `400 ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_REQUIRED`，非法枚举或非正数返回 `400 ADMIN_MARKETING_CLAIM_ACTIVITY_FIELD_INVALID`。
- `POST /claim-activities` 的普通券礼品项不再接受活动层覆盖批次规则的 legacy 字段。旧前端或手工请求即使继续传 `giftItems[].validityType/effectType/validDaysAfterIssue/effectDelayHours/effectDelayDays/effectStartAt/effectEndAt`，后端也会直接忽略，最终券实例有效期和生效方式仍以 `giftObjectId` 指向的真实发券批次和券模板快照为准。
- `POST /claim-activities` 创建时不再承接前端手填的 `pagePath/sharePath`。后端会按 `placement/displayTab/claimMethod + activityId` 生成 canonical 入口字段：`couponCenter` 和 `homeMemberBenefits` 当前会返回真实 `pagePath/sharePath/scene/envVersion/entryGeneratedAt/entryStatus=generated`；商品详情、票务详情、酒店详情等还缺目标对象字段的投放位，当前返回 `entryStatus=notGenerated`，列表和详情应展示“未生成”而不是伪造二维码。
- 该行为已随 `9c12a27` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/claim-activities?page=1&size=1` 和匿名 `POST /api/admin-config/marketing/claim-activities` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- 该行为已随 `50336cc` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/claim-activities?page=1&size=1` 和匿名 `POST /api/admin-config/marketing/claim-activities` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /issue-tasks` 现在不再静默补默认投放策略。创建请求必须显式提交 `taskName/batchId/issueMode/issueTargetType/relateChannel/sendNumber/validityType/effectType/duplicateStrategy/blacklistPolicy`；`issueTargetType=singleMember` 时必须提交 `targetMobile`，`issueTargetType=segment` 时必须提交 `segmentId`，`validityType=afterIssue/fixed` 和 `effectType=fixedHour/afterDays` 时必须提交对应时效字段；`notifyEnabled=true` 时必须提交 `notifyChannels[]`。缺字段统一返回 `400 ADMIN_MARKETING_ISSUE_TASK_FIELD_REQUIRED`，非法枚举或非正数返回 `400 ADMIN_MARKETING_ISSUE_TASK_FIELD_INVALID`。
- 该行为已随 `f0261e2` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/coupon-packages?page=1&size=1`、匿名 `POST /api/admin-config/marketing/coupon-packages/package-smoke/batches`、匿名 `POST /api/admin-config/marketing/claim-activities`、匿名 `POST /api/admin-config/marketing/issue-tasks` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `PATCH /coupon-package-instances/{packageNo}/operation` 是会员券包实例运营入口，按聚合后的 `packageNo` 驱动包内真实会员券实例执行 `void/expire/unlock`。
- `POST /coupon-codes/generate` 当前直接返回本次生成的 `MarketingRecord[]`，前端应按数组长度提示实际生成张数。
- `POST /coupon-codes/generate` 继续只按 `generateTotal` 决定生成数量，但会重新承接前端当前提交的 `codePrefix/defaultCodeStatus`；`successCount/failedCount/fileName` 仍视为伪结果字段并直接忽略。
- `POST /coupon-codes/import` 当前继续返回导入后的 `MarketingRecord[]`，并重新承接前端当前提交的 `codePrefix/defaultCodeStatus/fileName`；`successCount/failedCount` 仍视为伪结果字段并直接忽略。
- 券码详情和台账里的 `importFileName/importBatchNo` 现在会按真实导入文件名和导入批次名回写；未显式提交 `codePrefix` 时，后端才回退按批次身份推导默认前缀。
- 管理端新生成自有券码会生成独立 8 位短 `exchangeCode`，字符为 6 个大写字母和 2 个数字随机排序，排除易混淆 `O/I/0/1`；`couponNo` 保持内部台账号，回填 `legacyExchangeCode` 供排查历史长码。
- 管理端券码 `exchangeCode` 同步入库到 `promotion_coupon_exchange_code`；生成、导入和状态调整与后台台账在同一事务链路里完成，不允许后台台账成功但小程序兑换表缺失的半成功。三方导入保留外部码，不强制改写成内部 `couponNo`。
- 券码列表和详情会回显小程序兑换运行态字段：`exchangeCode/exchangeCodeDisplay/legacyExchangeCode/exchangeCodeGeneratedAt/exchangeStatus/exchangeMemberNo/exchangeMemberName/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo/issuedCouponNos`。历史未同步数据返回 `exchangeStatus=NOT_SYNCED`，前端可展示“待后端同步”。
- 券码批次详情导出走统一下载中心：`POST /api/admin-config/export-center/tasks` 传 `exportObject=couponCode`、`exportFormat=xlsx/csv`、`filters.batchId`、`columns[]`；后端按券码列表同源筛选生成 `admin_export_center_task`，完成后在下载中心返回 NG 静态文件地址。`GET /api/admin-config/export-center/options?exportObject=couponCode` 会返回 `exchangeCode/couponNo/legacyExchangeCode/externalCouponNo/couponTemplateName/batchTitle/codeType/codeStatus/exchangeStatus/exchangeMemberPhone/exchangeUsedAt/issuedCouponNo` 等字段。
- 该行为已随 `e3d4ce9` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/coupon-codes?page=1&size=1`、`POST /api/admin-config/marketing/coupon-codes/generate`、`POST /api/admin-config/marketing/coupon-codes/import`、`POST /api/admin-config/marketing/coupon-batches` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `POST /member-coupon-assets/{memberNo}/grant`、`POST /coupon-packages/{id}/grant`：目标会员若缺少小程序身份 `externalUserId`，直接返回 `400 ADMIN_MARKETING_MEMBER_EXTERNAL_USER_ID_REQUIRED`，不再继续生成只存在于 CRM 表、但小程序不可见的券资产。
- `POST /member-coupon-assets/{memberNo}/grant` 现在兼容普通优惠券 `issueItems[]`：如果内容项自己已带 `sendNumber/quantity/count`，后端直接按内容项数量发券，不再和顶层 `sendNumber/quantity/count` 叠乘；旧前端不传 `issueItems[]` 时，仍按顶层数量兜底。
- 该行为已随 `572589e` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/member-coupon-assets?page=1&size=1` 和匿名 `POST /api/admin-config/marketing/member-coupon-assets/MBR-SMOKE/grant` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- `PATCH /issue-tasks/{id}/operation`：同步执行任务命中未绑定小程序身份的会员时，收件人会记为 `FAILED`，失败原因固定为“目标会员未绑定小程序身份，不能同步小程序券资产”，不再静默当成功。
- 该行为已随 `bcee91a` 发布到 UAT；当前外部匿名探针 `GET /api/admin-config/marketing/coupon-packages?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`，服务健康检查 `GET http://47.99.149.184:8086/actuator/health` 返回 `200 UP`。
- 券实例字段为 `couponNo/memberNo/memberName/memberPhone/couponTemplateId/batchId/issueTaskId/couponStatus/claimAt/lockedAt/redeemedAt/expiredAt/source`，其中 `memberPhone` 脱敏。
- 三方券库存接口是管理后台库存域：写入 `admin_third_party_coupon_*` 表，不写 `crm_member_coupon_instance`、不创建 CRM 发券任务、不触发 BFF worker，也不对接智游宝/深大供应商 API。
- 三方券批次 POST 只导入请求中真实提供的 `codes/codeRows/rows/items[]`，不会自动生成或 mock 券码；导入失败明细和码清单导出先记录 `queued` 导出任务，后台生成真实 CSV 文件后回填 NG 静态下载地址和 `fileSizeBytes/fileSize`。
- `POST /marketing/third-party-coupons/{thirdPartyCouponId}/batches` 会忽略前端伪传的系统身份、文件事实和运行态字段 `batchId/importBatchId/uploadRecordId/fileId/fileName/importFileName/fileUrl/fileHash/traceId/taskStatus/parseStatus/operator`，也会继续清掉顶层 `defaultCodeStatus/uploadStatus/syncStatus/successCount/failCount/failureCount` 和行级 `codeStatus/status`；批次创建时固定先落 `batchStatus=draft/uploadStatus=processing`，成功写入的三方券码固定按 `codeStatus=available` 入库。
- `POST /marketing/third-party-coupons/{thirdPartyCouponId}/batches:upload` 为新的文件导入入口，只接受 `.xlsx` 文件；后端负责保存原文件、解析券码、生成 `uploadRecordId/importTaskId/fileId/fileHash`，并返回 `duplicateCount/skippedCount/failureRows[]/failedFileId/failedDownloadUrl` 等导入结果字段。空行只计入 `skippedCount`，重复券码进入 `failureRows[]` 且 `failureCode=ADMIN_THIRD_PARTY_COUPON_CODE_DUPLICATED`。
- 该行为已随 `5eafaca` 发布到 UAT；部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`，匿名 `GET /api/admin-config/marketing/third-party-coupons?page=1&size=1`、`POST /api/admin-config/marketing/third-party-coupons/tpc-smoke/batches` 和 `POST /api/admin-config/marketing/third-party-coupons/tpc-smoke/batches:upload` 均返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- 该接口是管理后台配置接口，必须携带后台控制台 `Authorization: Bearer <accessToken>`；不使用小程序 BFF token，也不要求小程序签名。
- 小程序会员相关当前用户身份仍只能由 BFF token 服务端转换；营销管理端不得要求前端提交或读取会员内部标识。

### 酒店中心

`/api/admin-config/hotel/**` 是后端管理平台酒店中心原生接口，覆盖前端 `/trade/hotel/profile`、`/trade/hotel/rooms`、`/trade/hotel/inventory`、`/trade/hotel/rules`。前端代理路径应使用 `/admin-config/hotel/**`，不要继续使用裸 `/hotel/**` mock 路径。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 酒店资料 | GET | `/api/admin-config/hotel/profiles` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<HotelProfileView>` | 分页查询酒店资料、图集、定位、入住离店和发布字段 |
| 酒店资料 | GET | `/api/admin-config/hotel/profiles/{id}` | path `id=hotelId/dbId` | `HotelProfileView` | 查询酒店资料详情 |
| 酒店资料 | POST | `/api/admin-config/hotel/profiles` | `HotelProfileUpsertRequest` | `HotelProfileView` | 新增酒店资料 |
| 酒店资料 | PUT | `/api/admin-config/hotel/profiles/{id}` | `HotelProfileUpsertRequest` | `HotelProfileView` | 编辑酒店资料 |
| 酒店资料 | PATCH | `/api/admin-config/hotel/profiles/{id}/status` | `{ "publishStatus": "published", "operator": "admin" }` | `HotelProfileView` | 提交审核、发布、下线或归档 |
| 房型套餐 | GET | `/api/admin-config/hotel/rooms` | query `keyword?`, `publishStatus?`, `saleStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<HotelRoomView>` | 分页查询房型、套餐、设施、筛选标签和价规 |
| 房型套餐 | GET | `/api/admin-config/hotel/rooms/{id}` | path `id=roomTypeId/dbId` | `HotelRoomView` | 查询房型套餐详情，返回聚合 `ratePlans` |
| 房型套餐 | POST | `/api/admin-config/hotel/rooms` | `HotelRoomUpsertRequest` | `HotelRoomView` | 新增房型套餐和价规 |
| 房型套餐 | PUT | `/api/admin-config/hotel/rooms/{id}` | `HotelRoomUpsertRequest` | `HotelRoomView` | 编辑房型套餐和价规 |
| 房型套餐 | PATCH | `/api/admin-config/hotel/rooms/{id}/status` | `{ "publishStatus": "published", "operator": "admin" }` | `HotelRoomView` | 变更房型套餐发布状态 |
| 房态库存 | GET | `/api/admin-config/hotel/inventory` | query `hotelId?`, `roomTypeId?`, `ratePlanId?`, `startDate?`, `endDate?`, `saleStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<HotelInventoryDayView>` | 查询日期价格、库存、满房、停售和入住限制；未持久化日期会按房型价规合成默认日历行 |
| 房态库存 | PUT | `/api/admin-config/hotel/inventory/{id}` | `HotelInventoryDayUpdateRequest` | `HotelInventoryDayView` | 编辑单日价格、市场价、总库存、安全线、停售、最少/最多入住晚数 |
| 房态库存 | POST | `/api/admin-config/hotel/inventory/batch` | `HotelInventoryBatchUpdateRequest` | `HotelInventoryBatchUpdateResult` | 按日期范围、星期、房型和价规批量处理价格、库存、停售、关到关离和连住限制 |
| 房态日志 | GET | `/api/admin-config/hotel/inventory/audit` | query `hotelId?`, `roomTypeId?`, `ratePlanId?`, `startDate?`, `endDate?`, `page/current=1`, `size/pageSize=20` | `PageResult<HotelInventoryAuditLogView>` | 查询真实房态调整日志，不再要求前端用当前库存行拼装假日志 |
| 校验可售 | POST | `/api/admin-config/hotel/inventory/saleability-check` | `HotelInventorySaleabilityCheckRequest` | `HotelInventorySaleabilityCheckView` | 后端按日期库存、停售、关到关离和价规状态返回可售结果、限制标签和试算金额 |
| 入住规则 | GET | `/api/admin-config/hotel/rules` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<HotelBookingRuleView>` | 分页查询入住人数、联系人、发票、取消规则和核验方式 |
| 入住规则 | POST | `/api/admin-config/hotel/rules` | `HotelBookingRuleUpsertRequest` | `HotelBookingRuleView` | 新增入住和取消规则 |
| 入住规则 | PUT | `/api/admin-config/hotel/rules/{id}` | `HotelBookingRuleUpsertRequest` | `HotelBookingRuleView` | 编辑入住和取消规则 |
| 入住规则 | PATCH | `/api/admin-config/hotel/rules/{id}/status` | `{ "publishStatus": "published", "operator": "admin" }` | `HotelBookingRuleView` | 变更规则发布状态 |

字段和枚举：

- `HotelProfileView` 对齐前端 `HotelProfile`：包含 `hotelId/hotelName/label/heroTitle/heroSubtitle/address/areaText/latitude/longitude/locationName/locationAddress/introText/introRichText/phoneNumber/galleryImages/checkInTimeText/checkOutTimeText/bookingWindowDays/maxNights/maxRooms/publishStatus/channels/effectiveAt/expiredAt/operator/updatedAt`。
- `HotelRoomView` 对齐前端 `HotelRoomType`，并额外返回 `hotelId` 便于房态和后台联动；`ratePlans` 聚合自独立 `admin_hotel_rate_plan` 表。
- 酒店资料、房型套餐、入住规则写入 `effectiveAt/expiredAt` 时，后端接受 `YYYY-MM-DD`、`YYYY-MM-DD HH:mm`、`YYYY-MM-DD HH:mm:ss` 和 ISO-8601；只传日期时按东八区当天 `00:00` 生效。非法格式仍返回 `400 ADMIN_HOTEL_TIME_INVALID`。
- `HotelInventoryDayView.inventoryId` 为房态库存编辑 ID，格式为 `hotelId~roomTypeId~ratePlanId~date`，前端 PUT 时原样放入 path。
- `HotelInventoryBatchUpdateRequest` 对齐 `hkp-admin` 当前批量房态表单：`priceMode=keep/set/increase/decrease`、`marketPriceMode=keep/set/clear`、`stockMode=keep/set/increase/decrease`；后端会把 `remark` 同步写入限制原因和审计备注。
- `HotelInventoryBatchUpdateResult` 返回 `affectedDays/affectedItems/batchNo/warnings[]`；没有匹配到房态时不会伪造成功数据。
- `HotelInventoryAuditLogView` 返回 `auditId/batchNo/inventoryId/date/bizObject/action/beforeText/afterText/operator/operatedAt/remark`，其中 `bizObject` 已拼好 `酒店 / 房型 / 价规 / 日期`，前端日志页可直接展示。
- `HotelInventorySaleabilityCheckView` 返回 `available/unavailableReason/roomCount/nightCount/totalAmount/minAvailableStock/nights[]`；`nights[]` 每晚含 `date/price/availableStock/totalStock/saleStatus/restrictionTags/missingInventory`。
- `publishStatus` 支持 `draft`、`pendingReview`、`published`、`offline`、`archived`。
- `saleStatus`/价规 `status` 支持 `onSale`、`offSale`、`soldOut`、`notStarted`、`restricted`。
- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`；需具备 `API_ADMIN_HOTEL_*` 对应 API 权限。

### 会员中心

`/api/admin-config/members/**` 是后端管理平台会员中心原生接口，覆盖前端会员档案、会员权益、等级积分、成长值方案、会员码核销流水、地址视图和会员功能入口。前端代理路径使用 `/admin-config/members/**`，不要继续使用裸 `/members/**` mock 路径；会员功能入口路径使用 `entries`。

安全边界：

- 会员档案列表不会返回真实 `openId`、`externalUserId` 或数据库 `memberId`。`platform/appId` 来自会员主表；`externalUserId/openId` 仅在详情渠道身份中返回脱敏值。
- 管理后台可显示业务会员编号 `memberNo`、手机号和基础资料，用于运营查询、调级、调账、冻结、黑名单和注销闭环；小程序当前会员身份仍由 BFF token 服务端转换。
- 会员码返回 `MEMBER_CODE_TOKEN:*` 展示令牌，不把 `openId/externalUserId` 放入二维码内容。

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 会员档案 | GET | `/api/admin-config/members/profiles` | query `keyword?`, `levelCode?`, `memberType?`, `memberSchemeId?`, `sourceChannel?`, `legacyBound?`, `riskFlag?`, `status?`, `registeredStartAt?`, `registeredEndAt?`, `lastPaidStartAt?`, `lastPaidEndAt?`, `joinStoreId?`, `hasPhone?`, `hasPurchasedTicket?`, `hasPurchasedFastPass?`, `hasPurchasedAnnualCard?`, `purchaseStartAt?`, `purchaseEndAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<ProfileView>` | 分页查询会员资料、等级积分、资产摘要、标签和运营状态；`keyword` 对完整手机号/会员编号走精确匹配，对昵称走模糊匹配；黑名单页用 `riskFlag=blacklist`；传 `memberSchemeId` 时按会员方案真实过滤；支持注册时间、最近消费时间、入会门店、有无手机号、买过普通门票/快速通/年卡和购买行为统计窗口筛选；列表返回 `registeredAt/joinStoreId/joinStoreName/joinStoreDisplay/lastPaidAt/ticketPurchaseCount/fastPassPurchaseCount/annualCardPurchaseCount/hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard`；`couponCount` 按当前会员 `externalUserId` 在 `promotion_member_coupon` 中的 `AVAILABLE` 且未过期券数统计，和小程序 `/api/bff/member/coupons` 默认列表口径一致；资产摘要中 `cardCoinBalanceCent` 仅表示 K 币/卡币，`activityBalanceCent` 表示活动币，`cardBalanceCent` 仅保留为账户总额 |
| 会员档案 | GET | `/api/admin-config/members/profiles/lookup` | query `keyword?`, `memberNo?`, `phoneCountryCode?`, `phone?`, `cardNo?` | `ProfileLookupView` | 会员补录/线下开卡前置查询；至少传一个查询条件；命中返回 `exists/canCreate=false/suggestedAction/targetMemberNo/targetPhone/targetJoinStoreId/targetJoinStoreName/targetCards` 等目标会员信息，未命中返回 `exists=false/canCreate=true/suggestedAction=create` |
| 会员档案 | POST | `/api/admin-config/members/profiles` | `ProfileCreateRequest`：`phone`, `phoneCountryCode?`, `cardNo?`, `memberNo?`, `memberSchemeId?`, `memberSchemeName?`, `levelCode?`, `joinStoreId?`, `joinStoreName?`, `sourceChannel=offlineManual?`, `supplementMode?`, `targetMemberNo?`, `openCard?`, `cardSchemeId?`, `cardSchemeName?`, `cardType?`, `autoGenerateCardNo?`, `operatorReason?`, `remark?`, `operator?` | `ProfileView` / 业务错误 | 会员补录/线下开卡真实写入 `crm_member_profile`；重复会员且 `supplementMode=supplementCard` 时可给目标会员补主卡，未传卡号且 `autoGenerateCardNo=true` 时后端生成卡号 |
| 会员档案 | GET | `/api/admin-config/members/profiles/{memberNo}` | path `memberNo` | `ProfileView` / 业务错误 | 查询会员档案详情；除列表字段外，详情读取已落库的券实例/券包、成长积分流水、等级变更、冻结、手机号变更、余额资产、年卡资产、交易摘要、储值流水、卡状态流水、权益领取记录和风险标签；`cardAssets[]` 与顶层均明确返回 `cardCoinBalanceCent/activityBalanceCent/cardBalanceCent`，分别表示 K 币、活动币和账户总额；`growthRecords[]` 返回当前会员的成长值流水，字段同成长值记录列表 `GrowthRecordView`，`pointsRecords[]` 返回同源积分/K 币流水视图；`annualCards[]` 返回年卡 `cardId/cardNo/product/status/holder/order/valid/activation` 摘要；`couponHoldings/transactionRecords/pointsRecords` 会额外补 `orderNoDisplay`，`growthRecords` 会补 `bizNoDisplay` 供前端直接展示别名列；会员不存在返回 `ADMIN_MEMBER_PROFILE_NOT_FOUND` |
| 会员门店 | GET | `/api/admin-config/members/stores` | query `keyword?`, `storeType=memberJoin/mallPickup/mallWarehouse?`, `scene?`, `status?`, `memberSchemeId?`, `page/current=1`, `size/pageSize=20` | `PageResult<StoreOption>` | 从会员加入门店、商城自提门店和商城仓库枚举中汇总真实出现过的门店/仓库选项；支持分页和场景/状态过滤，没有真实数据时返回空分页，不返回 mock 门店 |
| 会员档案导出 | POST | `/api/admin-config/members/profiles/export` | `{ exportFormat, filters?, columns?, operator? }`，`exportFormat=xlsx/csv` | `MemberExportTask` | 创建 `admin_member_export_task` 并快速返回 `status/taskStatus=queued`；后端固定使用控制台登录态写入创建人，前端无需传 `operator`；后台生成 CSV/XLSX 文件到 NG 静态目录，完成后回填 `downloadUrl/filePath/fileSizeBytes/finishedAt` |
| 会员档案导出任务 | GET | `/api/admin-config/members/profiles/export-tasks` | query `keyword?`, `status?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<MemberExportTask>` | 读取会员档案导出任务并返回 `fileSizeBytes/fileSize`，时间按任务创建时间过滤 |
| 会员档案导出任务 | GET | `/api/admin-config/members/profiles/export-tasks/{taskId}/download` | path `taskId` | `{ downloadUrl, fileSizeBytes, fileSize }` / 业务错误 | 任务已有 `downloadUrl` 时返回 NG 静态下载地址；文件未生成返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY` |
| 会员档案导出文件 | GET | `/api/admin-config/members/profiles/export-tasks/{taskId}/file` | path `taskId` | `text/csv` 或 `xlsx` 文件流 | 直接下载导出任务生成文件；文件丢失返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_MISSING` |
| 会员导出记录 | POST | `/api/admin-config/members/exports` | `{ exportObject, exportFormat?, keyword?, filters?, columns?, operator?, remark? }`，`exportObject=profile/address/code/change/blacklist/asset`，`exportFormat` 默认 `xlsx`；`filters` 支持会员档案列表同源筛选 `keyword/status/levelCode/memberType/memberSchemeId/sourceChannel/legacyBound/riskFlag/registeredStartAt/registeredEndAt/lastPaidStartAt/lastPaidEndAt/joinStoreId/hasPhone/hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard/purchaseStartAt/purchaseEndAt/startAt/endAt` | `MemberExportTask` | 通用导出入口，登记 `queued` 任务后后台生成 profile/address/code/change/blacklist/asset 文件；后端固定使用控制台登录态写入创建人，前端无需传 `operator`；`profile/asset` 导出复用会员档案列表筛选快照，不再只按 `keyword/status` 过滤 |
| 会员导出记录 | GET | `/api/admin-config/members/exports` | query `exportObject?`, `keyword?`, `status/taskStatus?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<MemberExportTask>` | 通用导出列表，可按 `exportObject=profile/address/code/change/blacklist/asset` 过滤并返回 `fileSizeBytes/fileSize`；`profile` 兼容历史 `profiles` |
| 会员导出记录 | GET | `/api/admin-config/members/exports/{exportId}/download` | path `exportId` | `{ downloadUrl, fileSizeBytes, fileSize }` / 业务错误 | 复用 profile 导出下载，完成态返回 NG 静态下载地址；文件未生成返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY` |
| 会员导出文件 | GET | `/api/admin-config/members/exports/{exportId}/file` | path `exportId` | `text/csv` 或 `xlsx` 文件流 | 直接下载通用导出任务生成文件 |
| 会员批量导入 | POST | `/api/admin-config/members/imports/upload` | `multipart/form-data`: `importType=profile/tag/legacyBind`, `file`; 或 JSON `{ importType?, fileName, fileUrl?, columns?, rows?, operator? }` | `MemberImportTask` | 登记 uploaded 导入任务；multipart 会解析 CSV/XLSX 首个 Sheet 并把行快照放入 `submitPayload.rows` |
| 会员批量导入 | POST | `/api/admin-config/members/imports/{taskId}/submit` | `{ operator?, ...submitOptions }` | `MemberImportTask` | 同步执行导入并回填 `finished/failed`、`totalCount/successCount/failCount/errorRows`；支持 `profile/tag/legacyBind` |
| 会员批量导入 | GET | `/api/admin-config/members/imports` | query `keyword?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<MemberImportTask>` | 查询导入任务状态、上传文件、统计和错误文件 |
| 会员批量导入 | GET | `/api/admin-config/members/imports/{taskId}/errors` | query `page/current=1`, `size/pageSize=20` | `PageResult<Map>` | 查询导入错误行；任务未执行时返回空分页 |
| 会员档案 | PATCH | `/api/admin-config/members/profiles/{memberNo}/operation` | `ProfileOperationRequest` | `ProfileView` | 支持 `adjustLevel/adjustAsset/freezeAsset/changePhone/blacklist/removeBlacklist/disableMember` |
| 会员变更记录 | GET | `/api/admin-config/members/change-records` | query `memberNo?`, `keyword?`, `changeType?`, `startAt?`, `endAt?`, `page/current=1`, `size/pageSize=20` | `PageResult<ChangeRecordView>` | 读取 `admin_member_profile_operation_log`，无日志时返回空分页；`changeType` 支持 `phone/level/points/asset/freeze/blacklist/status` |
| 会员黑名单 | GET | `/api/admin-config/members/blacklist` | query `keyword?`, `status?`, `page/current=1`, `size/pageSize=20` | `PageResult<BlacklistView>` | `status=active/all` 由 `crm_member_profile.blacklist_flag=true` 派生当前黑名单；`status=removed` 从 `removeBlacklist` 操作日志返回移出历史 |
| 会员黑名单 | POST | `/api/admin-config/members/blacklist` | `{ memberNo, reason?, remark?, operatorName? }` | `ProfileView` | 复用 profile operation `blacklist` 写入会员档案和操作日志；会员不存在返回 `ADMIN_MEMBER_PROFILE_NOT_FOUND` |
| 会员黑名单 | PATCH | `/api/admin-config/members/blacklist/{memberNo}/remove` | `{ reason?, remark?, operatorName? }` | `ProfileView` | 复用 profile operation `removeBlacklist` 写入会员档案和操作日志；会员不存在返回 `ADMIN_MEMBER_PROFILE_NOT_FOUND` |
| 会员权益 | GET | `/api/admin-config/members/benefits` | query `keyword?`, `memberSchemeId?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<BenefitView>` | 分页查询会员权益、适用等级、关联券模板和发放批次；列表和详情补充 `memberSchemeIds/memberSchemeNames` 归属快照，传 `memberSchemeId` 时按会员方案真实过滤 |
| 会员权益 | GET | `/api/admin-config/members/benefits/{id}` | path `id=benefitNo` | `BenefitView` | 查询会员权益详情 |
| 会员权益 | POST | `/api/admin-config/members/benefits` | `BenefitUpsertRequest` | `BenefitView` | 新增会员权益 |
| 会员权益 | PUT | `/api/admin-config/members/benefits/{id}` | `BenefitUpsertRequest` | `BenefitView` | 编辑会员权益 |
| 会员权益 | POST | `/api/admin-config/members/benefits/{id}/grant` | JSON `BenefitGrantRequest` 或 `multipart/form-data`: `file?`, `fileName?`, `needRegister?`, `allowRegister?`, `memberSchemeId?`, `memberSchemeName?`, `cardLevelCode?`, `cardLevelName?`, `storeId?`, `storeName?`, `shopId?`, `shopName?`, `grantReason?`, `operatorRemark?`, `remark?`, `operator?` | `BenefitView` | multipart 会解析名单并同步追加 `claimRecords/grantBatches`，批次返回 `finished/partialFinished/failed` 和成功失败统计；JSON 无名单时批次返回 failed |
| 等级积分 | GET | `/api/admin-config/members/levels` | query `keyword?`, `memberSchemeId?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<LevelRuleView>` | 分页查询会员等级、成长值门槛、积分倍率和保级规则；列表和详情补充 `memberSchemeIds/memberSchemeNames` 归属快照，传 `memberSchemeId` 时按会员方案真实过滤 |
| 等级积分 | GET | `/api/admin-config/members/levels/{id}` | path `id=levelCode` | `LevelRuleView` | 查询会员等级详情 |
| 等级积分 | POST | `/api/admin-config/members/levels` | `LevelRuleUpsertRequest` | `LevelRuleView` | 新增会员等级 |
| 等级积分 | PUT | `/api/admin-config/members/levels/{id}` | `LevelRuleUpsertRequest` | `LevelRuleView` | 编辑会员等级 |
| 成长值记录 | GET | `/api/admin-config/members/growth` | query `keyword?`, `page/current=1`, `size/pageSize=20` | `PageResult<GrowthRecordView>` | 分页查询成长值和积分流水 |
| 成长值方案 | GET | `/api/admin-config/members/growth-schemes` | query `keyword?`, `memberSchemeId?`, `schemeStatus?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<GrowthSchemeView>` | 分页查询成长值方案和入账规则；传 `memberSchemeId` 时同时命中 `member_scheme_id` 直属方案和会员方案 `growthPolicy.linkedGrowthSchemeId` 关联方案 |
| 成长值方案 | GET | `/api/admin-config/members/growth-schemes/{id}` | path `id=schemeId` | `GrowthSchemeView` | 查询成长值方案详情 |
| 成长值方案 | POST | `/api/admin-config/members/growth-schemes` | `GrowthSchemeUpsertRequest` | `GrowthSchemeView` | 新增成长值方案 |
| 成长值方案 | PUT | `/api/admin-config/members/growth-schemes/{id}` | `GrowthSchemeUpsertRequest` | `GrowthSchemeView` | 编辑成长值方案 |
| 成长值方案 | PATCH | `/api/admin-config/members/growth-schemes/{id}/status` | `{ "schemeStatus": "enabled", "operator": "admin" }` | `GrowthSchemeView` | 启停成长值方案 |
| 会员方案 | GET | `/api/admin-config/members/schemes` | query `keyword?`, `schemeStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<MemberScheme>` | 分页查询单品牌会员方案 |
| 会员方案 | GET | `/api/admin-config/members/schemes/{id}` | path `id=schemeId` | `MemberScheme` | 查询会员方案详情 |
| 会员方案 | GET | `/api/admin-config/members/schemes/{id}/configuration` | path `id=schemeId` | `{ scheme, levels, benefits, growthSchemes, joinStores, allStores }` | 按会员方案聚合返回关联等级、权益、成长值方案和门店字典，供补录、批量权益发放、资产调账等页面联动 |
| 会员方案 | POST | `/api/admin-config/members/schemes` | `{ schemeName, schemeStatus, effectiveAt, expiredAt?, growthPolicy, pointsPolicy, downgradePolicy, benefitGrantPolicy, operatorName? }` | `MemberScheme` | 新增会员方案；`schemeId` 可省略由后端生成 |
| 会员方案 | PUT | `/api/admin-config/members/schemes/{id}` | 同 POST | `MemberScheme` | 编辑会员方案 |
| 会员码 | GET | `/api/admin-config/members/codes` | query `keyword?`, `page/current=1`, `size/pageSize=20` | `PageResult<CodeRecordView>` | 查询会员码展示令牌和近 20 条核销流水 |
| 地址视图 | GET | `/api/admin-config/members/addresses` | query `keyword?`, `page/current=1`, `size/pageSize=20` | `PageResult<AddressRecordView>` | 查询会员收货联系人和地址 |
| 会员功能入口 | GET | `/api/admin-config/members/entries` | query `keyword?`, `publishStatus?`, `page/current=1`, `size/pageSize=20` | `PageResult<EntryItemView>` | 分页查询商城、券、兑换、酒店和服务入口配置 |
| 会员功能入口 | GET | `/api/admin-config/members/entries/{id}` | path `id=itemNo` | `EntryItemView` | 查询会员功能入口详情 |
| 会员功能入口 | POST | `/api/admin-config/members/entries` | `EntryItemUpsertRequest` | `EntryItemView` | 新增会员功能入口 |
| 会员功能入口 | PUT | `/api/admin-config/members/entries/{id}` | `EntryItemUpsertRequest` | `EntryItemView` | 编辑会员功能入口 |

字段和枚举：

- `publishStatus` 支持 `draft`、`pendingReview`、`published`、`offline`、`archived`。
- `ProfileView.status` 支持 `active`、`silent`、`disabled`；`silent` 由最近访问时间超过 90 天自动计算。
- `BenefitView.benefitType` 支持 `birthday`、`parking`、`couponPack`、`discount`、`service`、`activity`。
- `GrowthSchemeView.schemeStatus` 支持 `enabled`、`disabled`。
- `EntryItemView.itemType` 支持 `MALL`、`COUPON`、`EXCHANGE`、`HOTEL`、`SERVICE`。
- `EntryItemView` 的金额、K 币、库存、限领等数值字段在当前入口不适用时会直接省略，不再返回 JSON `null`；前端按“字段缺失即无该能力”处理。
- `GET /members/profiles` 列表保持轻量，不加载 360 子表；`GET /members/profiles/{memberNo}` 详情额外返回 `couponHoldings/channelUsers/cardAssets/transactionRecords/growthRecords/levelChangeRecords/benefitRecords/pointsRecords/freezeRecords/phoneChangeRecords/couponPackages/riskRecords/storedValueRecords/cardStateRecords`。
- `couponHoldings` 来自 `crm_member_coupon_instance`，状态映射为 `available/frozen/used/expired/voided`；`couponPackages` 基于会员券实例按券包或发券任务聚合。
- `couponHoldings/transactionRecords/pointsRecords` 现在会补 `orderNoDisplay`，成长值记录列表会补 `bizNoDisplay`；当前别名直接镜像既有 `businessNo/orderNo/bizNo` 事实字段，供 hkp-admin 会员 360 新列直接展示。
- `GET /profiles/lookup` 和 `POST /profiles` 的手机号匹配口径现在会同时使用 `phoneCountryCode + phone`；当前端显式传区号时，跨区号同号会员不会再被误判成同一人。
- `GET /profiles` 会员高级筛选时间参数支持 `YYYY-MM-DD`、`YYYY-MM-DD HH:mm[:ss]` 和 ISO offset 时间；同一类时间同时传开始和结束时，结束必须晚于开始，否则返回 `ADMIN_MEMBER_QUERY_TIME_RANGE_INVALID`。
- `hasPurchasedTicket/hasPurchasedFastPass/hasPurchasedAnnualCard` 同时传 `true` 时按交集过滤；传 `false` 表示明确筛选未购买，参数不传表示不限制。购买行为只统计已支付且非全额退款订单，普通票排除快速通和年卡履约，快速通按 `LOCAL_FAST_PASS_VOUCHER` 或同义商品属性识别，年卡按 `ANNUAL_CARD_ASSET` 或同义商品属性识别。
- `growthRecords/pointsRecords` 来自 `admin_member_growth_record`；支付成功写 `increase`，退款成功写 `decrease`，`growth_value/points_value` 为负数并扣减会员净成长值/K 币；等级、冻结和手机号变更来自 `admin_member_profile_operation_log`。
- `channelUsers` 来自 `crm_member_profile.platform/app_id/external_user_id`，只返回脱敏 `openId/externalUserId`，不作为运营主查询标识。
- `transactionRecords` 来自 `park_order`，按 `memberNo` 和会员主表 `externalUserId` 匹配订单 `user_id/external_user_id`，返回 `transactionNo/type/source/storeName/occurredAt/amountCent/payMethod/orderNo`。
- `benefitRecords` 来自 `crm_member_benefit.claim_records` 中匹配当前 `memberNo` 的真实领取记录；没有领取记录时返回空数组。
- `storedValueRecords/cardStateRecords` 来自 `admin_member_profile_operation_log`，分别过滤调账/清零和冻结/解冻/挂失/作废/换开卡门店等卡操作。
- `cardAssets` 已补 `openStoreId/openStoreName/rechargeAmountTotalCent/rechargeTimesTotal/consumptionAmountTotalCent/consumptionTimesTotal/validUntil/stateUpdatedAt/pointsBalance/growthValue`；其中无真实累计充值/消费统计时字段为 `null`，不把缺失金额伪造成 `0`。
- `rightsCards` 从 `crm_member_benefit.claim_records` 中匹配当前会员的领取记录派生；无领取记录时返回空数组。
- 会员档案导出创建写入 `admin_member_export_task` 并快速返回 `queued`，后台生成 CSV/XLSX 文件到 NG 静态目录；创建人以后端控制台登录态 `账号编号/登录名` 为准，不再依赖前端 `operator`；`downloadUrl` 指向 `/ng/exports/...` 静态文件，文件名不再默认追加额外随机 UUID，`filePath` 保存服务端文件路径，`fileSizeBytes/fileSize` 保存文件字节数，文件丢失会返回 `ADMIN_MEMBER_EXPORT_TASK_FILE_MISSING`。
- 通用 `/members/exports/**` 使用同一导出任务表生成 `profile/address/code/change/blacklist/asset` 文件，响应额外带 `exportId/exportObject/taskStatus/fileName/filterSummary/fileSizeBytes/fileSize/failedReason`；`exportObject=profile` 兼容历史存储值 `profiles`。会员 `profile/asset` 导出会保存并执行会员列表同源高级筛选，导出范围与列表查询保持一致。
- 会员变更记录来自 `admin_member_profile_operation_log`。新写入的会员运营、会员卡运营、批量导入、标签导入、老会员绑定和资产批调日志会带 `beforeValue/afterValue` JSON 快照；历史日志无前置快照时 `beforeValue` 仍可能为空。
- 会员黑名单列表由会员档案 `blacklist_flag` 派生，`POST/PATCH remove` 走已有档案运营动作并真实更新会员档案；`status=removed` 返回 `removeBlacklist` 操作日志派生的移出历史。
- 会员批量导入写入 `admin_member_import_task`，`upload` 返回 `uploaded`，`submit` 同步处理并返回 `finished/failed`；`profile` 会新增会员档案，`tag` 会合并 `memberTags`，`legacyBind` 会 upsert `crm_legacy_member_bind` 并可按导入行资产字段迁移余额/积分/成长值。
- 会员方案写入 `admin_member_scheme`，`growthPolicy/pointsPolicy` 为对象快照，`schemeStatus` 支持 `enabled/disabled`，`effectiveAt` 必填。
- 管理接口必须携带控制台 `Authorization: Bearer <accessToken>`；需具备 `API_ADMIN_MEMBER_*` 对应 API 权限。导出任务新增 `API_ADMIN_MEMBER_EXPORT_CREATE`、`API_ADMIN_MEMBER_EXPORT_TASK_READ`、`API_ADMIN_MEMBER_EXPORT_TASK_DOWNLOAD` 并授权 `SUPER_ADMIN`。导入与会员方案新增 `API_ADMIN_MEMBER_IMPORT_UPLOAD`、`API_ADMIN_MEMBER_IMPORT_SUBMIT`、`API_ADMIN_MEMBER_IMPORT_READ`、`API_ADMIN_MEMBER_SCHEME_READ`、`API_ADMIN_MEMBER_SCHEME_WRITE`、`API_ADMIN_MEMBER_SCHEME_UPDATE` 并授权 `SUPER_ADMIN`。
- 会员导出契约错误码包含：`ADMIN_MEMBER_EXPORT_FORMAT_REQUIRED`、`ADMIN_MEMBER_EXPORT_FORMAT_INVALID`、`ADMIN_MEMBER_EXPORT_FILTERS_INVALID`、`ADMIN_MEMBER_EXPORT_COLUMNS_INVALID`、`ADMIN_MEMBER_EXPORT_TIME_RANGE_INVALID`、`ADMIN_MEMBER_QUERY_TIME_RANGE_INVALID`、`ADMIN_MEMBER_EXPORT_TASK_STATUS_INVALID`、`ADMIN_MEMBER_EXPORT_TASK_NOT_FOUND`、`ADMIN_MEMBER_EXPORT_TASK_FILE_NOT_READY`、`ADMIN_MEMBER_EXPORT_TASK_FILE_MISSING`、`ADMIN_MEMBER_EXPORT_TASK_FILE_READ_FAILED`、`ADMIN_MEMBER_EXPORT_TASK_FILE_WRITE_FAILED`。
- 通用导出、变更记录和黑名单新增错误码包含：`ADMIN_MEMBER_EXPORT_OBJECT_INVALID`、`ADMIN_MEMBER_CHANGE_TYPE_INVALID`、`ADMIN_MEMBER_BLACKLIST_STATUS_INVALID`；黑名单写动作复用 `ADMIN_MEMBER_PROFILE_NOT_FOUND`、`ADMIN_MEMBER_OPERATION_INVALID`、`ADMIN_MEMBER_PARAM_INVALID`。
- 会员导入和会员方案新增错误码包含：`ADMIN_MEMBER_IMPORT_TYPE_INVALID`、`ADMIN_MEMBER_IMPORT_FILE_READ_FAILED`、`ADMIN_MEMBER_IMPORT_TASK_NOT_FOUND`、`ADMIN_MEMBER_IMPORT_TASK_STATUS_INVALID`、`ADMIN_MEMBER_SCHEME_NOT_FOUND`、`ADMIN_MEMBER_SCHEME_EFFECTIVE_AT_REQUIRED`、`ADMIN_MEMBER_SCHEME_TIME_RANGE_INVALID`、`ADMIN_MEMBER_TYPE_INVALID`、`ADMIN_MEMBER_STATUS_INVALID`。

### CRM 会员等级配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| CRM 等级 | GET | `/api/admin-config/crm/levels` | 无 | `List<CrmMemberLevelRuleView>` | 查询全量会员等级 |
| CRM 等级 | GET | `/api/admin-config/crm/levels/active` | 无 | `List<CrmMemberLevelRuleView>` | 查询启用会员等级，前台展示使用 |
| CRM 等级 | GET | `/api/admin-config/crm/levels/{levelCode}` | path `levelCode` | `CrmMemberLevelRuleView` | 查询会员等级详情 |
| CRM 等级 | POST | `/api/admin-config/crm/levels` | `CrmLevelRuleUpsertRequest` | `CrmMemberLevelRuleView` | 新增或更新会员等级 |
| CRM 等级 | DELETE | `/api/admin-config/crm/levels/{levelCode}` | path `levelCode` | `null` | 软删除会员等级 |

### CRM 会员权益配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| CRM 权益 | GET | `/api/admin-config/crm/benefits` | query `levelCode=L1` | `List<CrmMemberBenefitView>` | 查询某等级全量权益 |
| CRM 权益 | GET | `/api/admin-config/crm/benefits/active` | query `levelCode=L1` | `List<CrmMemberBenefitView>` | 查询某等级启用权益，前台展示使用 |
| CRM 权益 | GET | `/api/admin-config/crm/benefits/{benefitNo}` | path `benefitNo` | `CrmMemberBenefitView` | 查询权益详情 |
| CRM 权益 | POST | `/api/admin-config/crm/benefits` | `CrmBenefitUpsertRequest` | `CrmMemberBenefitView` | 新增或更新会员权益 |
| CRM 权益 | DELETE | `/api/admin-config/crm/benefits/{benefitNo}` | path `benefitNo` | `null` | 软删除会员权益 |

### CRM 会员功能入口配置

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| CRM 入口 | GET | `/api/admin-config/crm/entries/items` | query `itemType=SERVICE` | `List<CrmEntryConfigItemView>` | 查询会员功能入口全量配置；券类/兑换类入口会显式回填 `templateNo/couponTemplateId/exchangeCode/couponQuantity`，不用只靠 `extraPayload` 排查动作字段 |
| CRM 入口 | GET | `/api/admin-config/crm/entries/items/active` | query `itemType=SERVICE` | `List<CrmEntryConfigItemView>` | 查询启用会员功能入口配置，前台展示使用；券类/兑换类入口同样显式返回动作字段 |
| CRM 入口 | GET | `/api/admin-config/crm/entries/items/{itemNo}` | path `itemNo` | `CrmEntryConfigItemView` | 查询会员功能入口配置详情；券类/兑换类详情显式返回 `templateNo/couponTemplateId/exchangeCode/couponQuantity` |
| CRM 入口 | POST | `/api/admin-config/crm/entries/items` | `CrmEntryConfigItemUpsertRequest` | `CrmEntryConfigItemView` | 新增或更新商城、领券、兑换、酒店、服务入口配置 |
| CRM 入口 | DELETE | `/api/admin-config/crm/entries/items/{itemNo}` | path `itemNo` | `null` | 软删除会员功能入口配置 |
| CRM 入口 P1 兼容 | GET | `/api/admin-config/crm/p1/items` | query `itemType=SERVICE` | `List<CrmEntryConfigItemView>` | 兼容 hkp-admin fbfd497；等价于 `/crm/entries/items` |
| CRM 入口 P1 兼容 | GET | `/api/admin-config/crm/p1/items/active` | query `itemType=SERVICE` | `List<CrmEntryConfigItemView>` | 兼容 hkp-admin fbfd497；等价于 `/crm/entries/items/active` |
| CRM 入口 P1 兼容 | GET | `/api/admin-config/crm/p1/items/{itemNo}` | path `itemNo` | `CrmEntryConfigItemView` | 兼容 hkp-admin fbfd497；等价于 `/crm/entries/items/{itemNo}` |
| CRM 入口 P1 兼容 | POST | `/api/admin-config/crm/p1/items` | `CrmEntryConfigItemUpsertRequest` | `CrmEntryConfigItemView` | 兼容 hkp-admin fbfd497；等价于 `/crm/entries/items` |
| CRM 入口 P1 兼容 | DELETE | `/api/admin-config/crm/p1/items/{itemNo}` | path `itemNo` | `null` | 兼容 hkp-admin fbfd497；等价于 `/crm/entries/items/{itemNo}` |

兼容说明：`/api/admin-config/crm/p1/items/**` 仅作为管理后台旧路径别名保留，业务逻辑、请求/响应模型、限流资源和 API 权限均复用 `CRM_ENTRY_ITEM` / `/api/admin-config/crm/entries/items/**`。

`CrmEntryConfigItemView` 当前除展示字段外，新增动作字段：

- `templateNo`：领券中心直接领取时使用的 promotion 模板号
- `couponTemplateId`：CRM 配置所指向的券模板编号
- `exchangeCode`：兑换码模式下的显式兑换码
- `couponQuantity`：单次动作应发放的券数量

这些字段由后端从 `extraPayload` 解析后显式回填；`extraPayload` 仍保留原始 JSON 便于兼容旧前端和排查。

### 促销发布

| 模块 | 方法 | Path | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 促销发布 | POST | `/api/admin-config/promotion/publish/incremental` | `PromotionPublishRequest` | `PromotionPublishResponse` | 控制台保存促销活动、券模板或节假日配置后，写入发布流水并同步 Redis 增量事件 |

## 主要保存请求字段

### `AdminConsoleCaptchaResponse`

| 字段 | 说明 |
| --- | --- |
| `captchaKey` | 验证码标识，登录时随 `captchaCode` 一起提交 |
| `imageBase64` | PNG 图片 Base64，不包含 `data:image/png;base64,` 前缀 |
| `expiresIn` | 验证码有效秒数，UAT 默认为 300 |

### `AdminConsoleLoginRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `username` | 是 | 后台账号用户名，服务端按小写账号匹配 |
| `password` | 是 | 后台账号密码 |
| `captchaKey` | 是 | 调用 `/api/admin-config/auth/captcha` 返回的验证码标识 |
| `captchaCode` | 是 | 用户输入的图形验证码，服务端不区分大小写 |

### `VerifierLoginRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `username` | 是 | 已分配 `VERIFIER_OPERATOR` 角色的后台账号 |
| `password` | 是 | 后台账号密码 |

### `VerifyCouponRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `couponCode` | 是 | 商米设备扫描或手工录入的小程序 CRM 券码，最长 256 字符；兼容别名 `couponNo` |
| `deviceNo` | 是 | 商米设备唯一标识，APK 使用厂商、型号和 Android ID 哈希生成，最长 128 字符；兼容别名 `deviceCode`、`terminalNo` |

### `CouponVerificationResponse`

| 字段 | 说明 |
| --- | --- |
| `verificationNo` | 我方核销流水号 |
| `couponCode` | 原始券码 |
| `couponName` | CRM 券名称 |
| `status` | `SUCCESS`、`FAILED` 或 `PROCESSING` |
| `operatorName` | 核销操作员展示名称 |
| `verifiedAt` | 核销记录时间，Unix 毫秒 |
| `message` | 核销结果说明；深大上报失败但 CRM 本地核销成功时返回补偿提示 |

### `AdminConsoleRefreshRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `refreshToken` | 是 | 登录或刷新接口返回的刷新令牌 |

### `AdminConsoleLogoutRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `refreshToken` | 否 | 传入时一并失效该刷新令牌 |

### `AdminConsolePasswordChangeRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `currentPassword` | 是 | 当前账号原密码 |
| `newPassword` | 是 | 新密码，8 到 64 位 |
| `confirmPassword` | 是 | 确认新密码，必须与 `newPassword` 一致 |

### `AdminConsoleProfileUpdateRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `displayName` | 是 | 展示名称，最多 128 字符 |
| `phone` | 否 | 手机号，最多 32 字符 |
| `email` | 否 | 邮箱，需符合邮箱格式，最多 128 字符 |

### `AdminConsoleTokenResponse`

| 字段 | 说明 |
| --- | --- |
| `tokenType` | 固定 `Bearer` |
| `accessToken` | 控制台访问令牌 |
| `expiresIn` | accessToken 有效秒数，UAT 默认为 1800 |
| `refreshToken` | 刷新令牌 |
| `refreshExpiresIn` | refreshToken 有效秒数，UAT 默认为 43200 |
| `user` | `AdminAccessSessionView`，包含当前账号、启用角色和启用权限编码 |

### `AdminAccessSessionView`

认证初始化专用轻量视图，用于 `POST /api/admin-config/auth/login`、`POST /api/admin-config/auth/refresh` 和 `GET /api/admin-config/auth/me`。权限管理页面如需完整角色权限资源详情，继续调用 `/api/admin-config/access/accounts/{accountNo}/permissions`。

| 字段 | 说明 |
| --- | --- |
| `account` | `AdminAccessAccountView`，当前账号基础信息 |
| `roles` | `AdminAccessSessionRoleView[]`，仅返回启用角色的 `roleCode/roleName/roleType/status` |
| `permissions` | `AdminAccessSessionPermissionView[]`，仅返回启用权限编码 |

### `AdminAccessSessionRoleView`

| 字段 | 说明 |
| --- | --- |
| `roleCode` | 角色编码 |
| `roleName` | 角色名称 |
| `roleType` | 角色类型 |
| `status` | 角色状态 |

### `AdminAccessSessionPermissionView`

| 字段 | 说明 |
| --- | --- |
| `permissionCode` | 权限编码 |

### `AdminFileUploadResponse`

| 字段 | 说明 |
| --- | --- |
| `storageType` | 当前返回 `LOCAL`，为后续切换 S3/MinIO 预留 |
| `objectKey` | 相对对象键，例如 `2026/06/07/xxx.jpg` |
| `fileName` | 服务端生成的随机文件名 |
| `originalName` | 上传时的原始文件名，仅用于展示和审计 |
| `url` | 可公开访问的完整图片地址，前端保存此字段 |
| `contentType` | 服务端按文件内容识别出的 MIME 类型 |
| `size` | 文件字节数 |
| `sha256` | 文件 SHA-256 摘要 |

文件上传错误码：

| HTTP | 错误码 | 说明 |
| --- | --- | --- |
| 400 | `ADMIN_FILE_EMPTY` | 未提交 `file` 字段或文件为空 |
| 400 | `ADMIN_FILE_TOO_LARGE` | 文件超过 10MB |
| 400 | `ADMIN_FILE_TYPE_NOT_ALLOWED` | 文件内容不是允许的图片类型 |
| 400 | `ADMIN_FILE_STORAGE_ERROR` | 文件写入存储目录失败 |

### `AdminAccessAccountUpsertRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `accountNo` | 否 | 账号编号，新增时可为空，更新时传入 |
| `username` | 是 | 登录用户名，服务端小写存储 |
| `displayName` | 是 | 展示名称 |
| `phone` | 否 | 手机号 |
| `email` | 否 | 邮箱 |
| `status` | 否 | `ENABLED`、`DISABLED`、`LOCKED`，默认 `ENABLED` |
| `superAdmin` | 否 | 是否超级管理员 |
| `roleCodes` | 否 | 分配的角色编码列表 |
| `remark` | 否 | 备注 |
| `initialPassword` | 新增必填 | 初始密码，8 到 128 位；更新账号时可为空 |
| `updatedBy` | 否 | 更新人 |

### `AdminAccessPasswordResetRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `newPassword` | 是 | 新密码，8 到 128 位 |
| `updatedBy` | 否 | 更新人 |

### `AdminAccessRoleUpsertRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `roleCode` | 是 | 角色编码 |
| `roleName` | 是 | 角色名称 |
| `roleType` | 否 | `SYSTEM`、`CUSTOM`，默认 `CUSTOM` |
| `dataScope` | 否 | `ALL`、`SELF`、`DEPT`、`CUSTOM`，默认 `ALL` |
| `sortOrder` | 否 | 排序值 |
| `status` | 否 | `ENABLED`、`DISABLED`，默认 `ENABLED` |
| `description` | 否 | 角色说明 |
| `permissionCodes` | 否 | 分配的权限编码列表 |
| `updatedBy` | 否 | 更新人 |

### `AdminAccessPermissionUpsertRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `permissionCode` | 是 | 权限编码 |
| `parentCode` | 否 | 父级权限编码，根节点为空 |
| `permissionType` | 否 | `MENU`、`BUTTON`、`API`，默认 `MENU` |
| `permissionName` | 是 | 权限名称 |
| `routePath` | 否 | 前端路由路径 |
| `component` | 否 | 前端组件路径 |
| `apiMethod` | 否 | 接口方法，例如 `GET`、`POST`、`DELETE` |
| `apiPath` | 否 | 接口路径 |
| `icon` | 否 | 菜单图标 |
| `sortOrder` | 否 | 排序值 |
| `visible` | 否 | 菜单是否可见，默认 `true` |
| `status` | 否 | `ENABLED`、`DISABLED`，默认 `ENABLED` |
| `description` | 否 | 说明 |
| `updatedBy` | 否 | 更新人 |

### `AdminGovernanceAuditLogView`

| 字段 | 说明 |
| --- | --- |
| `auditId` | 操作审计日志编号 |
| `operatorAccountNo` / `operatorUsername` / `operatorDisplayName` | 操作人账号编号、登录名和展示名；`operatorDisplayName` 对管理端写操作统一为 `账号编号/登录名` |
| `action` | 操作动作，通常为 HTTP 方法 |
| `objectType` / `objectId` | 按请求路径解析出的操作对象类型和对象编号 |
| `requestMethod` / `requestPath` / `requestQuery` | 请求方法、路径和查询参数 |
| `httpStatus` / `success` | HTTP 状态码和是否成功 |
| `errorCode` / `errorMessage` | 失败时的业务错误码和错误描述 |
| `clientIp` / `userAgent` | 客户端 IP 和设备浏览器标识 |
| `traceId` | 请求链路追踪 ID |
| `occurredAt` / `durationMs` | 操作发生时间和耗时毫秒数 |

### `AdminAccessAuditLogView`

| 字段 | 说明 |
| --- | --- |
| `auditId` | 操作审计日志编号 |
| `bizObjectType` / `bizObjectNo` | 前端审计工作台展示的对象类型和业务对象编号 |
| `action` | 操作动作 |
| `result` / `riskLevel` | 前端标签枚举，`result` 为 `success`、`failed` 或 `blocked`，`riskLevel` 为 `low`、`medium` 或 `high` |
| `operator` / `operatedAt` | 操作人 `账号编号/登录名` 和操作时间 |
| `changeSummary` | 前端列表摘要，默认由请求方法、路径和错误码组成 |
| `changeBefore` / `changeAfter` | 兼容字段，当前返回空对象 |
| `remark` | 失败时的错误描述 |
| `ip` / `deviceInfo` / `requestSource` | 客户端 IP、浏览器设备信息和请求来源 |
| `resourceScope` / `correlationId` / `exportTaskId` | 操作对象范围、traceId 和导出任务兼容字段 |

### `AdminGovernanceLoginLogView`

| 字段 | 说明 |
| --- | --- |
| `loginId` | 登录日志编号 |
| `username` | 登录时提交的用户名 |
| `accountNo` / `displayName` | 登录成功后关联的账号编号和展示名，失败时可能为空 |
| `success` | 是否登录成功 |
| `errorCode` / `errorMessage` | 登录失败时的业务错误码和错误描述 |
| `clientIp` / `userAgent` | 客户端 IP 和设备浏览器标识 |
| `loginAt` | 登录发生时间 |

### `CmsResourceSlotUpsertRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `sceneType` | 是 | 场景类型，例如 `TICKET` |
| `pageCode` | 是 | 页面编码，例如 `PURCHASE_HOME` |
| `slotCode` | 是 | 资源位编码 |
| `slotName` | 是 | 资源位名称 |
| `imageUrl` | 是 | 图片地址 |
| `mobileImageUrl` | 否 | 移动端图片地址 |
| `linkType` | 是 | 跳转类型 |
| `linkTarget` | 是 | 跳转目标 |
| `sortOrder` | 否 | 排序值 |
| `status` | 否 | 状态，例如 `ENABLED` |
| `holidayAvailable` | 否 | 节假日是否可用 |
| `startAt` / `endAt` | 否 | 上下线时间 |
| `description` | 否 | 说明 |
| `updatedBy` | 否 | 更新人 |

### `PurchaseMenuUpsertRequest`

字段：`menuNo`、`sceneType`、`menuName`、`subtitle`、`imageUrl`、`linkType`、`linkTarget`、`priceCent`、`originalPriceCent`、`badgeText`、`sortOrder`、`status`、`holidayAvailable`、`startAt`、`endAt`、`description`、`updatedBy`。

必填：`menuNo`、`sceneType`、`menuName`、`linkType`、`linkTarget`。

### `CrmLevelRuleUpsertRequest`

字段：`levelCode`、`levelName`、`levelNo`、`growthThreshold`、`badgeColor`、`iconUrl`、`sortOrder`、`status`、`description`、`updatedBy`。

必填：`levelCode`、`levelName`、`levelNo`、`growthThreshold`。

### `CrmBenefitUpsertRequest`

字段：`benefitNo`、`levelCode`、`benefitType`、`benefitTitle`、`benefitSummary`、`iconUrl`、`highlightText`、`sortOrder`、`status`、`startAt`、`endAt`、`description`、`updatedBy`。

必填：`benefitNo`、`levelCode`、`benefitType`、`benefitTitle`、`benefitSummary`。

### `CrmEntryConfigItemUpsertRequest`

字段：`itemNo`、`itemType`、`itemName`、`subtitle`、`imageUrl`、`linkType`、`linkTarget`、`priceCent`、`originalPriceCent`、`pointsCost`、`stockTotal`、`stockAvailable`、`badgeText`、`tagText`、`sortOrder`、`status`、`startAt`、`endAt`、`extraPayload`、`description`、`updatedBy`。

必填：`itemNo`、`itemType`、`itemName`。

### `PromotionPublishRequest`

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `publishType` | 是 | `ACTIVITY`、`COUPON_TEMPLATE`、`HOLIDAY` |
| `changeType` | 是 | `UPSERT`、`DISABLE`、`DELETE` |
| `sceneType` | 是 | `ALL`、`TICKET`、`MALL`、`DINING` |
| `targetNo` | 是 | 发布目标编号 |
| `syncVersion` | 否 | 增量发布版本号，空时服务端生成 |
| `payload` | 是 | 增量配置内容 |
| `publishedBy` | 否 | 发布人 |

## 会员卡和资产调整接口

以下接口补齐 hkp-admin 会员工作台真实接口，不返回 mock 数据：

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/members/profiles/phone-lookup` | 按手机号查重，支持 `excludeMemberNo`，返回目标会员和卡资产摘要 |
| `GET` | `/api/admin-config/members/cards/{cardNo}` | 查询会员卡详情，返回余额、积分成长值、最近储值流水和卡状态流水 |
| `PATCH` | `/api/admin-config/members/cards/{cardNo}/operation` | 执行会员卡调账、冻结/解冻、挂失/解挂、作废、变更绑定门店 |
| `POST` | `/api/admin-config/members/cards/{cardNo}/balance-clear/preview` | 按当前真实余额预览清零金额 |
| `POST` | `/api/admin-config/members/cards/{cardNo}/balance-clear/confirm` | 确认清零并写入会员操作日志 |
| `GET` | `/api/admin-config/members/asset-adjustments` | 查询会员资产调整任务列表，仅返回 `assetAdjustment` 类型任务 |
| `GET` | `/api/admin-config/members/asset-adjustments/{taskId}` | 查询会员资产调整任务详情 |
| `POST` | `/api/admin-config/members/asset-adjustments/upload` | 创建资产调整上传任务，支持 JSON 和 `multipart/form-data` |
| `POST` | `/api/admin-config/members/asset-adjustments/{taskId}/submit` | 同步执行资产调整并回填成功/失败统计 |
| `GET` | `/api/admin-config/members/asset-adjustments/{taskId}/errors` | 查询资产调整任务错误行 |

## 营销券包实例操作兼容入口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `PATCH` | `/api/admin-config/marketing/coupon-packages/{packageNo}/operation` | 兼容旧 hkp-admin 调用；当路径参数不是券包模板 ID 或动作属于实例状态流时，后端按 `packageNo` 聚合包内真实会员券实例执行 `void`、`expire`、`unlock` 等操作。新前端优先使用 `/api/admin-config/marketing/coupon-package-instances/{packageNo}/operation`。 |

## 导出任务恢复保护

admin-config 会在启动完成后和运行中定时扫描超时 `processing` 导出任务，并自动标记为 `failed`，避免服务发布或强制重启后任务长期卡在“生成中”。前端无需改路径、字段或状态判断，继续按现有 `status/progress/progressPercent/failureReason` 展示。

覆盖范围：

- `GET /api/admin-config/members/exports`
- `GET /api/admin-config/orders/reconciliation/export-tasks`
- `GET /api/admin-config/export-center/tasks`
- `/api/admin-config/marketing/**/export` 创建的营销券和三方券导出任务

默认只恢复超过 10 分钟仍未完成的 `processing` 任务；恢复后的失败原因是“生产服务重启中断，任务已自动标记失败，请重新导出”。

## 活动中心促销折扣

`/api/admin-config/activity-center/promotion-discount-activities/**` 是活动中心“促销折扣”配置前缀。后台可配置 `ORDER_THRESHOLD_REDUCTION`、`ORDER_DISCOUNT`、`MEMBER_LEVEL_DISCOUNT` 三类活动；发布后后端按 `TICKET/HOTEL/MALL` 场景拆写 `promotion_activity`，会员等级折扣再按 `memberLevelRules[]` 拆成运行态活动，供既有小程序促销报价链路读取。

2026-07-02 运行态修复：新增 `V81__ensure_admin_promotion_discount_activity.sql` 幂等确保 `admin_marketing_promotion_discount_activity` 表、索引、约束和促销折扣 API 权限存在。该修复不新增路径、不改变请求或响应字段，用于关闭登录态列表接口因运行库表/权限缺失导致的 `500 INTERNAL_ERROR`。

| 模块 | 方法 | 路径 | 请求 | 响应 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 活动中心促销折扣 | GET | `/api/admin-config/activity-center/promotion-discount-activities` | query `keyword?`, `activityStatus?`, `publishStatus?`, `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` | 分页查询促销折扣活动 |
| 活动中心促销折扣 | GET | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}` | path `activityId` | `MarketingRecord` | 查询活动详情 |
| 活动中心促销折扣 | POST | `/api/admin-config/activity-center/promotion-discount-activities` | `PromotionDiscountActivityPayload` | `MarketingRecord` | 创建草稿；后端忽略请求里的 `activityId/activityCode/runtimeActivityNos/effectSummary` 并生成活动 ID |
| 活动中心促销折扣 | PUT | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}` | `PromotionDiscountActivityPayload` | `MarketingRecord` | 编辑活动；仅 `draft/paused` 可编辑 |
| 活动中心促销折扣 | PATCH | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}/operation` | `{ operationType=publish/pause/resume/end/copy, remark?, operator? }` | `MarketingRecord` | `publish/resume` 先执行发布检查，通过后同步运行态 `promotion_activity`；`pause/end` 会把对应运行态活动置为不可命中 |
| 活动中心促销折扣 | POST | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}/publish-check` | path `activityId` | `{ activityId, passed, blockers[], warnings[] }` | 检查活动名称、类型、场景、时间、满减/折扣/会员等级规则和定向目标 |
| 活动中心促销折扣 | POST | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}/quote-preview` | `{ sceneType?, memberLevel?, orderAmountCent?, items[]? }` | `{ quoteId, activityId, sceneType, orderAmountCent, discountAmountCent, payableAmountCent, discountLines[], warnings[] }` | 后台试算预览，不新增小程序接口 |
| 活动中心促销折扣 | GET | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}/effects` | path `activityId` | `MarketingRecord` | 返回 `quoteCount/usedCount/discountAmountCent/orderAmountCent/conversionOrderCount` 等效果占位统计 |
| 活动中心促销折扣 | GET | `/api/admin-config/activity-center/promotion-discount-activities/{activityId}/operation-logs` | query `page/current?`, `size/pageSize?` | `PageResult<MarketingRecord>` | 返回活动 `operationRecords/auditRecords` |

## 前台展示相关读取接口

这些接口虽然在 `admin-config` 服务中，但会被 BFF 聚合给小程序使用：

- `GET /api/admin-config/cms/resources/active`
- `GET /api/admin-config/crm/levels/active`
- `GET /api/admin-config/crm/benefits/active`
- `GET /api/admin-config/crm/entries/items/active`

小程序前端不要直连这些接口，应通过 `mini-program-api.md` 中的 BFF 接口调用。
