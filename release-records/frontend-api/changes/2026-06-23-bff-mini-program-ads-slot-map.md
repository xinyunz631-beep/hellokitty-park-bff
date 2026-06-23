# 小程序首页广告聚合改为资源位 slot map

更新时间：2026-06-23

## 变更摘要

- 保持 `GET /api/bff/content/mini-program/ads` 路径不变。
- `data` 从旧的 `MiniProgramAdPageAdsResponse(page + slots[])` 改为直接返回 `Map<String, List<BffMiniProgramAdConfigView>>`。
- 兼容查询参数 `pagecode` 和 `pageCode`。
- 当广告页不存在、停用、没有启用资源位或当前无可见广告时，BFF 返回 `200 + {}`，不再把内部广告页不存在透成前台 500。

## 接口影响

| 方法 | 路径 | 变更前 | 变更后 |
| --- | --- | --- | --- |
| GET | `/api/bff/content/mini-program/ads?pagecode=index` | `data.page + data.slots[]` | `data[slotCode] = ads[]` |

## 前端影响

- 首页广告位、导航位等聚合读取方不能再依赖 `data.page`、`data.slots`。
- 前端需要直接按 `data.index_top_banner`、`data.index_nav_grid` 这类资源位编码读取数组。
- `slots/{slotCode}/ads` 和 `ads/{id}` 两条接口本次没有路径和响应结构变更。

## 响应字段

- map key：稳定 `slotCode`
- map value：`BffMiniProgramAdConfigView[]`
- 单条广告保留小程序当前消费所需的标题、图片、跳转、富文本和详情标识字段，同时移除管理端 `page/slot/operator/status/createdAt/updatedAt` 这类后台包装

## 验证要点

1. `GET /api/bff/content/mini-program/ads?pagecode=index` 返回 200。
2. `data.page === undefined` 且 `data.slots === undefined`。
3. 资源位启用但暂无广告时，`data[slotCode]` 返回空数组。
4. 整页无可见资源位时，返回 `data: {}`。
5. 匿名访问仍返回 `401 AUTH_TOKEN_MISSING`，说明登录鉴权边界未放开。

## 发布验证

- 运行时代码提交：`68f4f69 fix(bff): 调整小程序首页广告聚合返回结构`
- 本次统一发布提交：`ca99181 fix(bff): 统一小程序广告读取 DTO`
- 发布方式：服务器侧 Jenkins job shell fallback 发布 `bff`
- UAT 健康：`GET /bff/actuator/health` 返回 `200 UP`，`traceId=bf6cb2f7674b4ce494cfde878f0cd611`
- 匿名聚合路由：`GET /api/bff/content/mini-program/ads?pagecode=index` 返回 `401 AUTH_TOKEN_MISSING`，`traceId=3570da358f454374a05bb9c6bf359322`
- OpenAPI：UAT 已包含 `ApiResponseMapStringListBffMiniProgramAdConfigView`，证明首页聚合响应模型已经是 slot map
