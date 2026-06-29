# 小程序园区导览地图和分区展示语义修正

日期：2026-06-29

## 背景

小程序“乐园导览”页接入真实 `parkGuide` 配置后，导览地图配置会同时出现在页面主图和 `sections[]`，导致页面下方“服务分区”重复展示同一张地图。超宽地图图也不适合按普通卡片图渲染。

## 变更

- `GET /api/bff/content/mini-program/park-guide` 路径、鉴权和字段名不变。
- 后端把 `placement=导览地图` 或 `targetType=miniProgramRoute,targetValue=/pkg-ticket/pages/park-guide/index` 的记录作为页面主地图来源。
- `sections[]` 只返回服务分区、服务点或带业务 query 的导览入口，不再返回主地图自身。
- 页面 `imageSrc/description` 优先取主地图记录；无主地图时再从服务分区兜底。

## 前端影响

- 小程序主地图使用 `data.imageSrc` 渲染。
- “服务分区”只按 `data.sections[]` 渲染；当 `sections` 为空时应隐藏该模块，不要把主地图补成分区卡片。
- 已发布旧接口若仍返回自跳转地图 section，前端可按 `targetType=miniProgramRoute,targetValue=/pkg-ticket/pages/park-guide/index` 防御性过滤。

## 发布

待发布后端模块：`menu`、`bff`。本记录只提交代码和契约，不执行 Jenkins 发布。

## 验证

- 本地 `ParkGuideRuntimeViewsTest` 覆盖主地图不进入 `sections[]`，带 `?route=rainy` 的导览入口仍保留为 section。
