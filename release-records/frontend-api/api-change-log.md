# 前端 API 变更总表

这个文件只记录前端可见 API 变化。每一行必须对应 `changes/` 下的一条详细记录。

| 日期 | 记录 | 影响端 | 类型 | 涉及接口 | 前端影响 | 发布/验证 |
| --- | --- | --- | --- | --- | --- | --- |
| 2026-06-08 | [小程序广告按资源位直查](changes/2026-06-08-mini-program-slot-ads.md) | 小程序 | 新增/行为补齐 | `/api/bff/content/mini-program/slots/{slotCode}/ads` | “热玩项目查看更多”等列表页可直接按 `slotCode` 拉取广告列表，不再先拉首页全量资源位后过滤 | UAT 已通过服务器侧 Jenkins job shell fallback 发布 admin-config、BFF；health、OpenAPI、匿名鉴权和内部直查验证通过 |
| 2026-06-08 | [管理后台治理能力补齐](changes/2026-06-08-admin-governance.md) | 后端管理平台 | 新增/权限数据/错误码/行为变更 | `/api/admin-config/auth/password/change`、`/api/admin-config/auth/me/profile`、`/api/admin-config/access/governance/**`、`/api/admin-config/access/accounts/**`、`/api/admin-config/access/permissions` | 个人中心可本人改密和编辑资料；新增操作审计、登录日志；账号和治理日志查询按 dataScope 过滤；权限父级不能形成循环 | 本地编译和测试通过，待提交和 UAT 发布 |
| 2026-06-07 | [BFF 小程序接口恢复统一鉴权](changes/2026-06-07-bff-mini-program-auth-restore.md) | 小程序 | 鉴权 | `/api/bff/purchase/**`、`/api/bff/content/mini-program/ads/**`、其他 `/api/bff/**` 业务接口 | 除登录/刷新外，小程序 BFF 业务接口全部需要 `Authorization: Bearer <accessToken>`；GET 不需要签名，写接口仍需签名 | UAT 已通过服务器侧 Jenkins job shell fallback 发布 BFF；health 200 UP，匿名购票和广告接口均返回 `401 AUTH_TOKEN_MISSING` |
| 2026-06-07 | [商米核销 App 接入智游宝](changes/2026-06-07-verifier-zhiyoubao-integration.md) | 商米核销 App | 新增/鉴权/权限数据 | `/api/admin-config/verifier/auth/login`、`/api/admin-config/coupon-verifications/**` | APK 改为真实账号密码登录，服务端代理智游宝核销并返回本人核销记录 | Jenkins #20 已发布 admin-config、thirdparty；服务健康和鉴权边界验证通过，待智游宝参数和真实券联调 |
| 2026-06-07 | [CMS 小程序广告接口新增](changes/2026-06-07-mini-program-ads.md) | 小程序、后端管理平台 | 新增/权限数据/鉴权白名单/字段补齐 | `/api/content/mini-program/**`、`/api/bff/content/mini-program/ads/**` | 管理平台可配置小程序广告；补齐前端 PRD 所需 `id/pageId/slotId/operator/fieldConfig/adName/backgroundImage` 等字段；小程序可匿名读取启用且在有效期内的页面广告 | 首版 UAT 已发布并验证；前端 PRD 字段补齐待重新发布验证 |
| 2026-06-07 | [管理后台图片上传接口新增](changes/2026-06-07-admin-image-upload.md) | 后端管理平台 | 新增/权限数据 | `POST /api/admin-config/files/images` | CMS、购票和 CRM 配置页可上传图片并回填响应 URL | Jenkins #19 已发 UAT；登录上传、匿名 401、非法类型 400、静态 URL 回读验证通过 |
| 2026-06-06 | [管理后台登录图形验证码新增](changes/2026-06-06-admin-login-captcha.md) | 后端管理平台 | 鉴权/新增 | `/api/admin-config/auth/captcha`、`/api/admin-config/auth/login` | 登录页需先获取图形验证码，登录时提交 `captchaKey` 和 `captchaCode`；UAT 新增简单管理员账号 | 本地编译通过；待 UAT 发布验证 |
| 2026-06-06 | [管理后台菜单按钮权限资源补齐](changes/2026-06-06-admin-menu-permissions.md) | 后端管理平台 | 权限数据 | `/api/admin-config/access/permissions/tree`、`/api/admin-config/auth/login`、`/api/admin-config/auth/me` | 前端可按返回权限生成工作台、内容配置、CRM 配置、促销配置、账号权限管理的一级/二级菜单和按钮权限 | 已应用 UAT；权限总数 69，一级菜单 5 个，`SUPER_ADMIN` 权限 69 |
| 2026-06-06 | [管理后台控制台鉴权流程新增](changes/2026-06-06-admin-console-auth.md) | 后端管理平台 | 鉴权/新增 | `/api/admin-config/auth/**`、`/api/admin-config/**` | 前端必须先登录并在管理端接口携带 `Authorization: Bearer <accessToken>`；账号权限接口会校验 API 权限 | 已发 UAT；匿名 401、登录后 200、未授权 403、登出后 401 |
| 2026-06-06 | [管理后台账号权限管理 API 新增](changes/2026-06-06-admin-access-rbac-api.md) | 后端管理平台 | 新增 | `/api/admin-config/access/**` | 前端可接入账号、角色、权限资源、账号授权、角色授权页面 | 已发 UAT；8086 直连读写验证通过 |
| 2026-06-06 | [BFF CMS 资源位接口收紧鉴权](changes/2026-06-06-bff-cms-auth.md) | 小程序 | 鉴权 | `GET /api/bff/cms/resources`、`GET /api/bff/cms/resources/{slotCode}` | CMS 资源位接口必须带 `Authorization: Bearer <accessToken>`；GET 不需要签名；`purchase/resources` 仍可匿名访问 | 已发 UAT；无 Token 返回 `401 AUTH_TOKEN_MISSING` |
