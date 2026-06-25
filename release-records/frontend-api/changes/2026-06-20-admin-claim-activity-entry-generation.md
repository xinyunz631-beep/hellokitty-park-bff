# 管理端领券活动入口改为后端生成

日期：2026-06-20

## 影响范围

- 管理端领券活动：
  - `POST /api/admin-config/marketing/claim-activities`

## 变更内容

### 1. 创建请求不再要求前端提交 `pagePath/sharePath`

- `POST /api/admin-config/marketing/claim-activities`
  - 后端现在会忽略旧前端、浏览器脏缓存或手工请求继续传入的 `pagePath/sharePath`
  - 创建请求仍只承接活动业务配置、投放位、领券分组、领取方式、人群资格、礼品和分享素材

### 2. 领券活动入口字段改成后端按投放位生成

- 当前后端会按 `placement/displayTab/claimMethod + activityId` 生成 canonical 入口字段
- `couponCenter`
  - 返回 `/pkg-member/pages/coupon-center/index?...`
- `homeMemberBenefits`
  - 返回 `/pkg-member/pages/index/index?...`
- 详情投放位 `mallProductDetail/ticketDetail/hotelDetail`
  - 由于当前还没有结构化目标对象字段，后端暂不伪造详情入口
  - 响应返回 `entryStatus=notGenerated`

### 3. 创建响应补回入口生成结果

- 创建响应和后续活动详情/列表读取同一套入口字段：
  - `activityCode`
  - `pagePath`
  - `sharePath`
  - `scene`
  - `envVersion`
  - `entryGeneratedAt`
  - `entryStatus`
- 没有真实入口时，前端应展示“未生成”，而不是继续用 `activityId` 伪造二维码

## 前端影响

### hkp-admin

- 新建领券活动弹窗继续不展示 `pagePath/sharePath` 输入框。
- 旧前端或手工请求继续传这两个字段时，后端会直接忽略。
- 活动详情“活动入口码”现在只应以响应里的 `pagePath/sharePath` 为准：
  - `entryStatus=generated` 时展示真实入口
  - `entryStatus=notGenerated` 时展示未生成阻断态

## 鉴权

- `/api/admin-config/marketing/**`
  - 管理端控制台登录态
  - 不使用小程序 JWT

## 本地验证

- `git diff --check`
- `mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MarketingAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- `mvn -q -pl hellokitty-park-admin-config-service -am -DskipTests compile`

## UAT 发布结果

- 运行时代码提交：`9c12a27 fix(admin-config): 收口领券活动入口生成职责`
- 发布模块：`admin-config`
- 发布方式：服务器侧 Jenkins job shell fallback
- 发布命令：
  - `python3 ~/.codex/skills/hellokitty-jenkins-deploy/scripts/run_server_job_shell.py --branch uat --module admin-config --build-number codex-claim-activity-entry-9c12a27`
- 服务健康：
  - 部署脚本内 `127.0.0.1:8086/actuator/health` 返回 `{"groups":["liveness","readiness"],"status":"UP"}`
- 外部匿名探针：
  - `GET /api/admin-config/marketing/claim-activities?page=1&size=1` -> `401 ADMIN_AUTH_TOKEN_MISSING`
  - `POST /api/admin-config/marketing/claim-activities` -> `401 ADMIN_AUTH_TOKEN_MISSING`

## 仍待业务联调

1. 管理端登录态创建 `couponCenter/homeMemberBenefits` 活动时，确认创建响应直接返回 canonical `pagePath/sharePath`。
2. 管理端创建 `mallProductDetail/ticketDetail/hotelDetail` 活动时，确认当前返回 `entryStatus=notGenerated`，页面展示未生成而不是伪造二维码。
3. 后续若前端补结构化目标对象字段，再继续把详情投放位入口生成补成真实可跳转路径。
