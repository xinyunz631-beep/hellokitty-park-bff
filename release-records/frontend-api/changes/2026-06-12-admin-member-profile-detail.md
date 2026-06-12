# admin-config 会员档案详情接口

- 日期：2026-06-12
- 影响端：后端管理平台
- 后端模块：`hellokitty-park-admin-config-service`
- 前端仓库处理：只读，未修改 `hkp-admin`

## 变更摘要

从 `hkp-admin/src/services/member.ts` 和会员中心页面/表单组件重新盘点全量真实调用后，补齐会员档案详情兼容路径：

- `GET /api/admin-config/members/profiles/{memberNo}` 查询单个会员档案。
- 响应使用现有 `ProfileView`，字段与 `GET /api/admin-config/members/profiles` 列表项一致。
- 会员不存在返回稳定业务错误 `ADMIN_MEMBER_PROFILE_NOT_FOUND`。

## 前端影响

- 管理端如果从详情页、弹窗或后续补充 service 直接调用 `/admin-config/members/profiles/{memberNo}`，后端不再 404。
- 继续使用管理端 `Authorization: Bearer <accessToken>`；鉴权由 admin gateway/console 权限层处理。
- `platform/appId/externalUserId` 仍按后台安全约束返回脱敏占位，不暴露真实 openId、externalUserId 或 memberId。

## 数据库与权限

- 未新增表结构，复用 `crm_member_profile` 读取。
- 未新增权限 migration，既有 `API_ADMIN_MEMBER_READ` 已覆盖 `GET /api/admin-config/members/**` 并授权 `SUPER_ADMIN`。
- SQL 仍在 `MemberAdminMapper.xml`；本次 Java 仅新增 controller/service/repository 路由和编排。

## 本地验证

- `xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/MemberAdminMapper.xml`：通过。
- Java SQL leak scan 覆盖本次触达的 Controller/Service/Repository：无业务 SQL 命中。
- `~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`：通过。

## 发布状态

- 按用户要求不部署、不提交，交给发布工程师后续发布验证。
