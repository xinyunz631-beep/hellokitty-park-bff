# 前端 API 变更总表

这个文件只记录前端可见 API 变化。每一行必须对应 `changes/` 下的一条详细记录。

| 日期 | 记录 | 影响端 | 类型 | 涉及接口 | 前端影响 | 发布/验证 |
| --- | --- | --- | --- | --- | --- | --- |
| 2026-06-06 | [管理后台账号权限管理 API 新增](changes/2026-06-06-admin-access-rbac-api.md) | 后端管理平台 | 新增 | `/api/admin-config/access/**` | 前端可接入账号、角色、权限资源、账号授权、角色授权页面 | 已发 UAT；8086 直连读写验证通过 |
| 2026-06-06 | [BFF CMS 资源位接口收紧鉴权](changes/2026-06-06-bff-cms-auth.md) | 小程序 | 鉴权 | `GET /api/bff/cms/resources`、`GET /api/bff/cms/resources/{slotCode}` | CMS 资源位接口必须带 `Authorization: Bearer <accessToken>`；GET 不需要签名；`purchase/resources` 仍可匿名访问 | 已发 UAT；无 Token 返回 `401 AUTH_TOKEN_MISSING` |
