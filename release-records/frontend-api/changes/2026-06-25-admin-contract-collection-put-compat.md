# 管理端 collection PUT 和 operation POST 兼容

## 基本信息

- 日期：2026-06-25
- 分支：release/prod-20260625
- 提交：待提交
- 发布环境：未发布（本轮按要求只改代码和记录，不发布）
- 影响端：后端管理平台、hkp-admin
- 变更类型：路径兼容 / 无字段新增

## 变更摘要

按 `hkp-admin@feature/admin-business-platform:docs/codex` 全量匹配结果，补齐管理端部分文档仍使用的 collection PUT 和 operation POST 兼容路径。新增路径都复用现有保存/状态机逻辑，不新增业务字段。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PUT | `/api/admin-config/mall/products` | 只支持 `POST /products` 和 `PUT /products/{id}` | 兼容 collection PUT，按请求体 `spuId/productCode` 进入同一套商品 upsert | 现有 `{id}` 路径无需调整；旧 collection PUT 可继续使用 |
| POST | `/api/admin-config/mall/products/{id}/operation` | 只支持 `PATCH /products/{id}/operation` | 兼容 POST，业务语义与 PATCH 完全一致 | 推荐继续使用 PATCH；旧 POST 不再 404 |
| PUT | `/api/admin-config/mall/categories` | 只支持 `POST /categories` 和 `PUT /categories/{id}` | 兼容 collection PUT，进入同一套分类 upsert | 无需新增字段 |
| PUT | `/api/admin-config/mall/recommendations` | 只支持 `POST /recommendations` 和 `PUT /recommendations/{id}` | 兼容 collection PUT，进入同一套推荐位 upsert | 无需新增字段 |
| PUT | `/api/admin-config/mall/gifts` | 只支持 `POST /gifts` 和 `PUT /gifts/{id}` | 兼容 collection PUT，进入同一套赠品规则 upsert | 无需新增字段 |
| PUT | `/api/admin-config/marketing/mutex-schemes` | 只支持 `PUT /mutex-schemes/{id}` | 兼容 collection PUT，按请求体 `schemeId/id/recordId` 定位共享互斥方案 | collection PUT 请求体必须带 `schemeId/id/recordId` 任一字段 |

## 请求变化

- 无新增业务字段。
- `PUT /api/admin-config/marketing/mutex-schemes` 如果缺少 `schemeId/id/recordId`，返回 `400 ADMIN_MARKETING_PARAM_INVALID`。

## 响应变化

- 成功响应沿用各模块既有 `ProductView`、`CategoryView`、`RecommendationView`、`GiftRuleView`、`MarketingRecord`。
- 商品发布动作仍复用发布检查；检查失败返回 `ADMIN_MALL_PRODUCT_PUBLISH_CHECK_FAILED`。

## 前端改造建议

- 是否需要改造：否。
- 推荐路径：新代码优先使用规范 `{id}` 路径和 `PATCH /operation`。
- 兼容策略：历史 collection PUT / operation POST 调用不再因路径不匹配返回 404。

## 验证记录

- 环境：本地编译（未发布）
- 请求：`/Users/zhangxinyun/.local/bin/mvn -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`
- 结果：`hellokitty-park-admin-config-service` 编译通过，`BUILD SUCCESS`
