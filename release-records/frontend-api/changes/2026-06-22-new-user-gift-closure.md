# 新人注册礼后台与小程序闭环

## 背景

- `hkp-admin` 新增了新人注册礼工作台和执行矩阵，要求后台配置、发放记录、小程序登录后弹窗和确认链路全部走真实后端。
- 旧后端没有对应活动表、触发记录表，也没有小程序侧“手机号授权后触发新人礼”和“查询/确认当前弹窗”的运行时接口。

## 前端可见变化

| 接口 | 变化 |
| --- | --- |
| `GET /api/admin-config/marketing/new-user-gifts` | 新增新人注册礼活动列表 |
| `GET /api/admin-config/marketing/new-user-gifts/{id}` | 新增新人注册礼活动详情 |
| `POST /api/admin-config/marketing/new-user-gifts` | 新增新人注册礼活动创建 |
| `PUT /api/admin-config/marketing/new-user-gifts/{id}` | 新增新人注册礼活动编辑 |
| `PATCH /api/admin-config/marketing/new-user-gifts/{id}/operation` | 新增新人注册礼活动发布/暂停/恢复/结束 |
| `GET /api/admin-config/marketing/new-user-gifts/{id}/records` | 新增新人注册礼触发记录分页 |
| `POST /api/admin-config/marketing/new-user-gifts/{id}/records/{recordId}/retry` | 新增新人注册礼记录重试 |
| `GET /api/bff/auth/member/status` | 响应新增 `newUserGift` |
| `POST /api/bff/auth/mini-program/phone/authorize` | 响应新增 `isRegister/registeredNow/newUserGift`；本次刚绑手机号时会同步触发新人礼 |
| `GET /api/bff/member/new-user-gift` | 新增查询当前待展示新人礼 |
| `POST /api/bff/member/new-user-gift/{activityId}/confirm` | 新增回写新人礼弹窗状态 |

## 前端动作

- 管理端新人注册礼页改调 `/api/admin-config/marketing/new-user-gifts/**`，不再继续挂在领券活动或发券任务假链路下。
- 小程序手机号授权成功后，直接读 `MiniProgramPhoneAuthorizeResponse.newUserGift`；后续页面重进可读 `GET /api/bff/member/new-user-gift`。
- 弹窗展示后回 `shown`，用户确认领取或关闭都回 `confirmed/closed`，请求里只传 `recordId` 和 `action`。

## 验证

- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service,hellokitty-park-member-service,hellokitty-park-common -am -DskipTests compile`
- `~/.local/bin/mvn -q -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am -Dsurefire.failIfNoSpecifiedTests=false -Dtest=MarketingAdminRepositoryTest test`
- 待随本次 `admin-config,bff` 发布到 UAT 后补公网鉴权和路由回读证据
