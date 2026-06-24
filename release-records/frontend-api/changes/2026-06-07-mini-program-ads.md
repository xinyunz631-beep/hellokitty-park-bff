# CMS 小程序广告接口新增

## 基本信息

- 日期：2026-06-07
- 分支：`uat`
- 提交：`6a3cd7d` 接口实现；`8dfaf6b` UAT BFF 只读白名单修复
- 发布环境：UAT
- 影响端：小程序、后端管理平台
- 变更类型：新增接口、权限数据、鉴权白名单

## 变更摘要

新增独立的小程序广告管理模型和小程序公开读取接口，管理平台负责配置页面、资源位和广告，小程序通过 BFF 读取启用且在有效期内的广告。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET/POST | `/api/content/mini-program/ad-pages` | 无 | 管理平台可分页查询、新增广告页面 | 管理平台接入页面配置 |
| GET/PUT/PATCH | `/api/content/mini-program/ad-pages/{id}`、`/status` | 无 | 管理平台可查详情、编辑、启停页面 | `id` 使用 `pageCode` |
| GET/POST | `/api/content/mini-program/ad-slots` | 无 | 管理平台可分页查询、新增广告资源位 | 管理平台接入资源位配置 |
| GET/PUT/PATCH | `/api/content/mini-program/ad-slots/{id}`、`/status` | 无 | 管理平台可查详情、编辑、启停资源位 | `id` 使用 `slotCode` |
| GET/POST | `/api/content/mini-program/ads` | 无 | 不带 `pagecode` 返回广告分页；带 `pagecode` 返回页面广告聚合 | 管理平台按当前服务定义调用 |
| GET/PUT/PATCH | `/api/content/mini-program/ads/{id}`、`/status` | 无 | 管理平台可查详情、编辑、启停广告 | `id` 使用 `adNo` |
| POST | `/api/content/mini-program/ads/sort` | 无 | 管理平台可调整同一页面和资源位内广告排序 | 拖拽排序后提交 `adNos` |
| GET | `/api/bff/content/mini-program/ads?pagecode=index` | 无 | 小程序公开读取页面广告聚合 | 小程序可匿名读取首页等页面广告 |
| GET | `/api/bff/content/mini-program/ads/{id}` | 无 | 小程序公开读取单个可见广告 | 不可见广告返回业务错误 |

## 请求变化

- 新增字段：`id`、`pageId`、`slotId`、`pageName`、`slotName`、`operator`、`pageCode`、`slotCode`、`adNo`、`adCode`、`adName`、`fieldConfig`、`title`、`subtitle`、`content`、`badgeText`、`richText`、`richTextHtml`、`imageUrl`、`mobileImageUrl`、`backgroundImage`、`materialImage`、`iconImage`、`jumpType`、`jumpTarget`、`jumpPath`、`jumpAppId`、`jumpUrl`、`jumpCustomValue`、`jumpMiniProgramAppId`、`effectiveAt`、`expiredAt`、`adNos`、`orderedIds`
- 删除字段：无
- 必填变化：新增页面必填 `pageCode`、`pageName`；新增资源位必填 `pageCode`、`slotCode`、`slotName`；新增广告必填 `pageCode`、`slotCode`、`title`、`jumpType`
- Header/鉴权变化：管理端 `/api/content/mini-program/**` 必须携带控制台 `Authorization: Bearer <accessToken>`；BFF `/api/bff/content/mini-program/ads/**` 为公开 GET，不需要 Authorization 和签名；BFF 内部依赖的 admin-config 只读路径 `/api/admin-config/cms/resources/**`、`GET /api/admin-config/crm/entries/items/**`、`/api/admin-config/defaults`、`/api/admin-config/status` 允许匿名读取以保持 BFF 转发链路

## 响应变化

- 新增字段：`MiniProgramAdPageView`、`MiniProgramAdSlotView`、`MiniProgramAdView`、`MiniProgramAdPageAdsResponse`；补齐前端 PRD 所需 `id/pageId/slotId/operator/pageName/slotName` 和广告素材、跳转兼容字段
- 字段映射：前端 `adName` 映射 `title` 兜底，`badgeText` 映射旧 `content`，`backgroundImage/iconImage` 映射旧 `imageUrl`，`materialImage` 映射旧 `mobileImageUrl`，`richTextHtml` 映射旧 `richText`，`jumpPath/jumpUrl/jumpCustomValue` 按 `jumpType` 映射旧 `jumpTarget`
- 删除字段：无
- 业务码/错误码：新增 `ADMIN_MINI_PROGRAM_PAGE_NOT_FOUND`、`ADMIN_MINI_PROGRAM_SLOT_NOT_FOUND`、`ADMIN_MINI_PROGRAM_AD_NOT_FOUND`、`ADMIN_MINI_PROGRAM_PARAM_INVALID`、`ADMIN_MINI_PROGRAM_STATUS_INVALID`、`ADMIN_MINI_PROGRAM_JUMP_TYPE_INVALID`、`ADMIN_MINI_PROGRAM_TIME_INVALID`、`MINI_PROGRAM_AD_NOT_VISIBLE`
- 数据行为：BFF 只返回启用页面、启用资源位、启用广告，并过滤未到生效时间或已过期广告

## 前端改造

- 是否需要改造：是
- 改造点：管理平台接入小程序广告页面、资源位和广告配置；小程序页面改为读取 `/api/bff/content/mini-program/ads?pagecode=index`
- 兼容策略：旧 CMS 资源位接口保留，`/api/admin-config/cms/resources`、`/api/bff/cms/resources`、`/api/bff/purchase/resources` 不改路径和响应结构

## 验证记录

- 环境：本地
- 请求：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service,hellokitty-park-bff-service -am compile`
- 结果：编译通过
- 环境：UAT
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/api/bff/content/mini-program/ads?pagecode=index`
- 结果：`200 OK`，返回 `index` 页面、2 个资源位、1 条默认广告
- 请求：`GET https://hellokitty-uat.yoursite.xin/bff/api/bff/purchase/resources`
- 结果：`200 OK`，旧购票 CMS 资源位接口回归通过
- 请求：`GET https://hellokitty-uat.yoursite.xin/api/content/mini-program/ad-pages`，不带控制台 Token
- 结果：`401 ADMIN_AUTH_TOKEN_MISSING`，管理端接口仍要求控制台登录
- 备注：UAT 库已应用 `V10__create_admin_mini_program_ads.sql` 幂等迁移；UAT Nginx 已增加 `/api/content/mini-program/` 到 admin-config 的精确路由
