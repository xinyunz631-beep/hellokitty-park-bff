# 管理端会员补录手机号区号查重对齐

## 影响端

- 后端管理平台
- hkp-admin

## 类型

- 请求语义补齐
- 查重口径收紧
- 无新增路径

## 涉及接口

- `GET /api/admin-config/members/profiles/lookup`
- `POST /api/admin-config/members/profiles`

## 背景

会员补录前置查询和补录落库前的重复会员判断都收了 `phoneCountryCode`，但后台实际 SQL 只按 `phone` 匹配，没有把 `phone_country_code` 带进查重条件。

这会导致一个明确的口径问题：跨区号同号手机号可能被误判成同一会员。

## 变更概览

| 接口 | 变更前 | 变更后 |
| --- | --- | --- |
| `GET /api/admin-config/members/profiles/lookup` | `phoneCountryCode` 只停留在 controller/service 签名，实际 SQL 只按 `phone` 匹配 | 当前端传 `phoneCountryCode` 时，后台按 `phoneCountryCode + phone` 一起匹配 |
| `POST /api/admin-config/members/profiles` | 补录前重复会员判断只按 `memberNo/phone/cardNo` 查重 | 当前端传 `phoneCountryCode` 时，重复会员判断也按 `phoneCountryCode + phone` 一起匹配 |

## 前端影响

- 当前端显式传 `phoneCountryCode` 时，会员补录页的“已存在会员”判断口径会更严格。
- 这次没有新增前端路径，也没有新增请求字段。
- 如果前端不传 `phoneCountryCode`，后台继续兼容旧口径，只按 `phone` 匹配。

## 后端实现

- `MemberAdminMapper.findProfileRowForLookup(...)` 新增 `phoneCountryCode` 参数。
- `MemberAdminMapper.xml` 的手机号分支改成：
  - `p.phone = #{phone}`
  - 且 `#{phoneCountryCode} IS NULL OR p.phone_country_code = #{phoneCountryCode}`
- `MemberAdminRepository.lookupProfile(...)` 会在手机号存在时规范化区号并透传给 mapper。
- `MemberAdminRepository.createProfile(...)` 的重复会员判断也会透传规范化后的区号。

## 验证

- 定向测试：`mvn -q -pl hellokitty-park-admin-config-service -am -Dtest=MemberAdminRepositoryTest -Dsurefire.failIfNoSpecifiedTests=false test`
- 本地编译：`mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 运行时代码提交：`b2a8a37 fix(admin-config): 对齐会员补录手机号区号查重`
- 已推送 `origin/uat`
- 通过服务器侧 Jenkins job shell fallback 发布 `admin-config`
- UAT 健康检查：`GET http://47.99.149.184:8086/actuator/health -> 200 UP`
- UAT 匿名探针：
  - `GET http://47.99.149.184:8086/api/admin-config/members/profiles/lookup?phoneCountryCode=86&phone=13800138000 -> 401 ADMIN_AUTH_TOKEN_MISSING`
  - `GET https://hellokitty-uat.yoursite.xin/api/admin-config/members/profiles/lookup?phoneCountryCode=86&phone=13800138000 -> 401 ADMIN_AUTH_TOKEN_MISSING`
- 说明：当前没有控制台登录态样本，仍待带真实登录态继续复验 “不再 500” 的运行时结果。

