# 小程序广告三条读取接口统一 C 端 DTO

更新时间：2026-06-23

## 变更摘要

- 保持三条小程序广告读取路径不变：
  - `GET /api/bff/content/mini-program/ads?pagecode=index`
  - `GET /api/bff/content/mini-program/slots/{slotCode}/ads`
  - `GET /api/bff/content/mini-program/ads/{id}`
- 首页聚合继续返回 `slotCode -> ads[]` 的资源位 map。
- 单资源位列表由旧 `List<MiniProgramAdView>` 改为 `Map<String, List<BffMiniProgramAdConfigView>>`。
- 广告详情由旧 `MiniProgramAdView` 改为 `BffMiniProgramAdConfigDetailView`。
- 资源位不存在、停用或暂无可见广告时，列表接口返回 `200 + { slotCode: [] }`，不再把 C 端列表页打成 500。
- 广告详情不可见时，BFF 统一返回稳定业务码 `BFF_MINI_PROGRAM_AD_NOT_VISIBLE`，不再向前台透出内部管理端错误码。

## 接口影响

| 方法 | 路径 | 变更前 | 变更后 |
| --- | --- | --- | --- |
| GET | `/api/bff/content/mini-program/ads?pagecode=index` | `data[slotCode] = ads[]` | 保持 `data[slotCode] = ads[]` |
| GET | `/api/bff/content/mini-program/slots/{slotCode}/ads` | `data = MiniProgramAdView[]` | `data[slotCode] = BffMiniProgramAdConfigView[]` |
| GET | `/api/bff/content/mini-program/ads/{id}` | `data = MiniProgramAdView` | `data = BffMiniProgramAdConfigDetailView` |

## 前端影响

- 首页聚合继续按 `data[slotCode]` 读取，不再有新增适配。
- “热玩项目查看更多”等资源位列表页不能再把响应当作裸数组，必须改为读取 `data[slotCode]`。
- 活动详情、项目详情、节目单详情等广告详情页需要按统一详情 DTO 读取，不再依赖旧 `MiniProgramAdView` 的后台包装字段。
- 本次不改 `hkp-admin`、`hkp-mp` 仓库代码；这里只回填后端契约和发布记录。

## 统一响应对象

### `BffMiniProgramAdConfigView`

- 面向首页聚合和单资源位列表的统一广告卡片 DTO。
- 关键字段：
  - `adNo`
  - `slotCode`
  - `slotName`
  - `title`
  - `subTitle/subtitle`
  - `content`
  - `badgeText`
  - `imageUrl`
  - `imageUrls`
  - `jumpType`
  - `jumpUrl`
  - `jumpParams`
  - `detailAdNo`
  - `sortOrder`
  - `extraPayload`

### `BffMiniProgramAdConfigDetailView`

- 面向详情页的统一广告 DTO。
- 与 `BffMiniProgramAdConfigView` 保持同口径字段，并补齐：
  - `richText`
  - `richTextHtml`

## 行为规则

1. `GET /api/bff/content/mini-program/ads?pagecode=index` 继续只返回启用页面、启用资源位、启用且在有效期内的广告。
2. `GET /api/bff/content/mini-program/slots/{slotCode}/ads` 只返回目标资源位下的可见广告，按 `sortOrder` 升序；资源位不可见时返回 `200 + {slotCode: []}`。
3. `GET /api/bff/content/mini-program/ads/{id}` 兼容 `ad.id/adNo/detailAdNo`，但响应固定返回稳定 `adNo`；广告不可见时统一返回 `BFF_MINI_PROGRAM_AD_NOT_VISIBLE`。
4. 三条接口匿名访问都仍应返回 `401 AUTH_TOKEN_MISSING`，本次不放开广告读取鉴权边界。

## 验证要点

1. `GET /api/bff/content/mini-program/ads?pagecode=index` 的 OpenAPI 继续显示 `Map<String, List<BffMiniProgramAdConfigView>>`。
2. `GET /api/bff/content/mini-program/slots/{slotCode}/ads` 的 OpenAPI 改为 `Map<String, List<BffMiniProgramAdConfigView>>`。
3. `GET /api/bff/content/mini-program/ads/{id}` 的 OpenAPI 改为 `BffMiniProgramAdConfigDetailView`。
4. 资源位不可见时，`slots/{slotCode}/ads` 返回 `200` 且 `data[slotCode]=[]`。
5. 匿名访问三条路由均返回 `401 AUTH_TOKEN_MISSING`，说明鉴权边界未被放开。

## 发布验证

- 代码提交：`ca99181 fix(bff): 统一小程序广告读取 DTO`
- 发布方式：服务器侧 Jenkins job shell fallback 发布 `bff`
- UAT 健康：`GET /bff/actuator/health` 返回 `200 UP`，`traceId=bf6cb2f7674b4ce494cfde878f0cd611`
- 匿名首页聚合：`GET /api/bff/content/mini-program/ads?pagecode=index` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=3570da358f454374a05bb9c6bf359322`
- 匿名资源位列表：`GET /api/bff/content/mini-program/slots/index_hot_project/ads` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=459e1231748642aabb4008f6f2bb0e64`
- 匿名广告详情：`GET /api/bff/content/mini-program/ads/SMOKE` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=ec14a509d7ca4668bef4cfcbdafeafeb`
- OpenAPI：UAT 已包含 `ApiResponseMapStringListBffMiniProgramAdConfigView` 和 `ApiResponseBffMiniProgramAdConfigDetailView`
