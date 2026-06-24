# 管理后台会员中心原生接口

## 变更日期

2026-06-09

## 影响端

后端管理平台

## 新增接口

| 模块 | 方法 | Path | 说明 |
| --- | --- | --- | --- |
| 会员档案 | GET | `/api/admin-config/members/profiles` | 分页查询会员资料、等级积分、资产摘要和运营状态 |
| 会员档案 | PATCH | `/api/admin-config/members/profiles/{memberNo}/operation` | 执行调级、调账、冻结、手机号变更、黑名单和注销 |
| 会员权益 | GET | `/api/admin-config/members/benefits` | 分页查询会员权益 |
| 会员权益 | GET | `/api/admin-config/members/benefits/{id}` | 查询权益详情 |
| 会员权益 | POST | `/api/admin-config/members/benefits` | 新增会员权益 |
| 会员权益 | PUT | `/api/admin-config/members/benefits/{id}` | 编辑会员权益 |
| 会员权益 | POST | `/api/admin-config/members/benefits/{id}/grant` | 提交权益发放批次 |
| 等级积分 | GET | `/api/admin-config/members/levels` | 分页查询会员等级 |
| 等级积分 | GET | `/api/admin-config/members/levels/{id}` | 查询会员等级详情 |
| 等级积分 | POST | `/api/admin-config/members/levels` | 新增会员等级 |
| 等级积分 | PUT | `/api/admin-config/members/levels/{id}` | 编辑会员等级 |
| 成长值记录 | GET | `/api/admin-config/members/growth` | 分页查询成长值记录 |
| 成长值方案 | GET | `/api/admin-config/members/growth-schemes` | 分页查询成长值方案 |
| 成长值方案 | GET | `/api/admin-config/members/growth-schemes/{id}` | 查询成长值方案详情 |
| 成长值方案 | POST | `/api/admin-config/members/growth-schemes` | 新增成长值方案 |
| 成长值方案 | PUT | `/api/admin-config/members/growth-schemes/{id}` | 编辑成长值方案 |
| 成长值方案 | PATCH | `/api/admin-config/members/growth-schemes/{id}/status` | 启停成长值方案 |
| 会员码 | GET | `/api/admin-config/members/codes` | 分页查询会员码和核销流水 |
| 地址视图 | GET | `/api/admin-config/members/addresses` | 分页查询会员地址 |
| 会员功能入口 | GET | `/api/admin-config/members/entries` | 分页查询商城、券、兑换、酒店和服务入口 |
| 会员功能入口 | GET | `/api/admin-config/members/entries/{id}` | 查询会员入口详情 |
| 会员功能入口 | POST | `/api/admin-config/members/entries` | 新增会员入口 |
| 会员功能入口 | PUT | `/api/admin-config/members/entries/{id}` | 编辑会员入口 |

## 权限资源

- 新增一级菜单 `MEMBER`，二级页面包含 `MEMBER_PROFILE`、`MEMBER_BENEFIT`、`MEMBER_LEVEL`、`MEMBER_GROWTH`、`MEMBER_CODE`、`MEMBER_ADDRESS`、`MEMBER_ENTRY_ITEM`。
- 新增按钮权限 `MEMBER_PROFILE_OPERATION`、`MEMBER_BENEFIT_EDIT`、`MEMBER_BENEFIT_GRANT`、`MEMBER_LEVEL_EDIT`、`MEMBER_GROWTH_EDIT`、`MEMBER_ENTRY_ITEM_EDIT`。
- 新增 API 权限 `API_ADMIN_MEMBER_READ`、`API_ADMIN_MEMBER_CREATE`、`API_ADMIN_MEMBER_UPDATE`、`API_ADMIN_MEMBER_OPERATION`。
- `SUPER_ADMIN` 默认拥有以上权限。

## 前端影响

- `hkp-admin/src/services/member.ts` 已从裸 `/members/**` 切到 `/admin-config/members/**`。
- 会员功能入口接口统一使用 `/admin-config/members/entries/**`，不要继续使用旧入口简称做后端路径。
- 会员档案不会返回真实 `openId`、`externalUserId` 或数据库 `memberId`；`platform/appId/externalUserId` 为兼容字段，只返回脱敏占位。
- 会员码二维码内容返回 `MEMBER_CODE_TOKEN:*` 展示令牌，不把真实开放平台身份写入前端。

## 验证

- 本地 `admin-config` 模块编译通过。
- UAT 已发布：服务器侧 Jenkins job shell fallback，分支 `uat`，模块 `admin-config,order,thirdparty`，构建号 `codex-admin-config-order-thirdparty-d16b3d4`。
- UAT SQL：已确认会员扩展字段和 `admin_member_*` 表存在，并用已部署 jar 内的 `V17__create_admin_member_management.sql` 补执行权限数据。
- UAT 验证补充（2026-06-09）：`GET /api/admin-config/status` 返回 `200 OK/UP`；匿名 `GET /api/admin-config/members/profiles?page=1&size=1` 返回 `401 ADMIN_AUTH_TOKEN_MISSING`。
- UAT 登录态已验证：`/members/profiles`、`/members/benefits`、`/members/levels`、`/members/growth`、`/members/growth-schemes`、`/members/codes`、`/members/addresses`、`/members/entries` 列表均返回 `200 OK`；其中会员档案 2 条、权益 4 条、等级 3 条、成长值方案 1 条、会员码 2 条、入口配置 11 条，成长值记录和地址当前为空。
- UAT 登录态详情已验证：`GET /api/admin-config/members/entries/SERVICE_MEMBER_BENEFIT`、`/members/benefits/BENEFIT_L1_SHOPPING`、`/members/levels/L1` 均返回 `200 OK`。
- 登录态写操作、权益发放、会员运营操作和权限树页面联调仍需后续验证。
