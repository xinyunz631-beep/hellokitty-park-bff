# 小程序广告按资源位直查

## 基本信息

- 日期：2026-06-08
- 分支：`uat`
- 提交：`b77d398 feat(multi): 补齐后台治理和广告直查`
- 发布环境：UAT
- 影响端：小程序
- 变更类型：新增接口、行为补齐

## 变更摘要

新增小程序 BFF 按资源位直接查询可见广告列表接口，用于“热玩项目查看更多”等列表页。前端不再必须先调用首页广告聚合接口再按 `slotCode` 本地过滤。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/content/mini-program/slots/{slotCode}/ads` | 无，只能通过 `/api/bff/content/mini-program/ads?pagecode=index` 拉取页面聚合后过滤 | 返回指定启用资源位下启用且在有效期内的广告列表 | “查看更多”列表页直接传 `slotCode=index_hot_project` 调用 |

## 请求变化

- 新增 path 参数：`slotCode`，示例 `index_hot_project`。
- Header/鉴权变化：接口为登录态 GET，必须携带 `Authorization: Bearer <accessToken>`；GET 不需要 `X-Timestamp`、`X-Nonce`、`X-Body-Sha256`、`X-Signature`。

## 响应变化

- 响应对象：`List<MiniProgramAdView>`。
- 数据行为：只返回启用页面、启用资源位、启用广告，并过滤未到生效时间或已过期广告。
- 资源位存在但当前没有可见广告时返回空数组。
- 资源位不存在、资源位停用或所属页面停用时返回业务码 `MINI_PROGRAM_AD_SLOT_NOT_VISIBLE`。

## 前端改造

- 是否需要改造：是。
- 改造点：“热玩项目查看更多”等按资源位展开的列表页改调 `/api/bff/content/mini-program/slots/{slotCode}/ads`。
- 兼容策略：原 `/api/bff/content/mini-program/ads?pagecode=index` 保留，首页仍可按页面聚合读取所有启用资源位及广告。

## 验证记录

- 环境：本地
- 请求：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`
- 结果：编译通过
- 请求：`~/.local/bin/mvn -q -pl hellokitty-park-bff-service -am -Dtest=JwtAuthenticationFilterTest -DfailIfNoTests=false -Dsurefire.failIfNoSpecifiedTests=false test`
- 结果：鉴权测试通过，新接口匿名访问仍按登录接口处理
- 请求：`xmllint --noout hellokitty-park-admin-config-service/src/main/resources/mapper/MiniProgramAdMapper.xml`
- 结果：Mapper XML 解析通过
- 环境：UAT
- 发布：Jenkins job shell fallback，`hellokitty-park-deploy`，`codex-admin-config-bff-b77d398`，分支 `uat`，模块 `admin-config,bff`
- 结果：admin-config 和 BFF 均重启成功，`supervisorctl status` 显示 `hellokitty-admin-config`、`hellokitty-bff` 为 `RUNNING`
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/actuator/health`
- 结果：`200 OK`，`status=UP`
- 请求：`GET https://hellokitty-uat.yoursite.xin/api/bff/content/mini-program/slots/index_hot_project/ads`，不带 Token
- 结果：`401 AUTH_TOKEN_MISSING`，新接口保持登录校验
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/v3/api-docs`
- 结果：OpenAPI 已包含 `/api/bff/content/mini-program/slots/{slotCode}/ads`，响应模型为 `ApiResponseListMiniProgramAdView`
- 请求：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/content/mini-program/slots/index_hot_project/ads`
- 结果：`200 OK`，返回 2 条 `slotCode=index_hot_project` 可见广告
- 请求：`GET https://hellokitty-uat.yoursite.xin/api/admin-config/content/mini-program/slots/not_exists_for_codex/ads`
- 结果：`400 MINI_PROGRAM_AD_SLOT_NOT_VISIBLE`
- 备注：UAT 微信登录不接受伪造 code，本次未用测试 token 调 BFF 200；已用 OpenAPI 确认 BFF 路由发布，用 admin-config 内部只读路径验证数据链路。
