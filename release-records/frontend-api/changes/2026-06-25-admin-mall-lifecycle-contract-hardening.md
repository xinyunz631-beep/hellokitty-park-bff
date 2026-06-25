# 管理端商城生命周期契约硬化

## 基本信息

- 日期：2026-06-25
- 分支：uat / prod
- 提交：待本轮提交后以 Git 为准
- 发布环境：未发布（本轮按要求只改代码和记录，不发布）
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为修复 / 状态流约束 / 错误码补齐 / 无新增路径

## 变更摘要

按 `hkp-admin@feature/admin-business-platform:docs/codex` 的商城 Admin API P0 契约复核，补齐商品发布检查、商品运营状态流、分类父级防环和分类删除/归档引用阻断。路径不变，前端可继续使用现有 service 调用。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PATCH/POST | `/api/admin-config/mall/products/{id}/operation` | 主要按动作直接落状态，来源状态和引用阻断不足 | 校验动作来源状态；`archive/deleteDraft` 阻断已售/锁定库存、推荐位和赠品引用 | 展示业务错误即可；推荐按状态禁用不可用按钮 |
| POST | `/api/admin-config/mall/products/{id}/publish-check` | 检查项覆盖不完整，部分 `targetPath` 不能直接定位表单区块 | 返回 `baseInfo/category/mainImage/detail/sku/stock/delivery/afterSale/channel/recommendGiftConflict`，并补齐 `targetPath/severity/actionHint` | 可按 `targetPath` 跳转表单区块并展示 `actionHint` |
| POST/PUT | `/api/admin-config/mall/categories`、`/api/admin-config/mall/categories/{id}` | 父级存在性和防环校验不足 | `parentId` 必须存在且不能指向自身或子孙分类 | 树选择器提交前也可做同口径本地拦截 |
| PATCH | `/api/admin-config/mall/categories/{id}/operation` | `deleteDraft` 未软删除，归档/删除引用阻断不足 | `deleteDraft` 仅允许草稿并软删除；`archive/deleteDraft` 阻断子分类、商品、推荐位引用 | 展示业务错误即可；有引用时不要乐观移除节点 |

## 请求变化

- 无新增请求字段。
- `operation`、`operationType`、`action` 仍保持兼容。

## 响应变化

- `PublishCheckItem` 继续返回既有字段，检查项和定位口径补齐：
  - `baseInfo` -> `basic`
  - `category` -> `basic.categoryIds`
  - `mainImage` -> `media.mainImageUrl`
  - `detail` -> `media.detail`
  - `sku` -> `sku`
  - `stock` -> `sku.stock`
  - `delivery` -> `trade.shippingRule.deliveryTemplateId`
  - `afterSale` -> `trade.afterSaleRule`
  - `channel` -> `marketing.channels`
  - `recommendGiftConflict` -> `marketing`
- 新增或补齐业务错误码：`ADMIN_MALL_PRODUCT_STATUS_TRANSITION_INVALID`、`ADMIN_MALL_PRODUCT_DELETE_DRAFT_REFERENCED`、`ADMIN_MALL_CATEGORY_PARENT_NOT_FOUND`、`ADMIN_MALL_CATEGORY_PARENT_SELF_INVALID`、`ADMIN_MALL_CATEGORY_PARENT_DESCENDANT_INVALID`、`ADMIN_MALL_CATEGORY_DELETE_DRAFT_REFERENCED`。

## 前端改造建议

- 是否需要改造：建议增强交互，但不强制。
- 商品操作按钮可按当前状态提前置灰；后端仍作为最终状态机约束。
- 发布检查页建议优先使用 `targetPath` 定位表单步骤，并展示 `actionHint`。
- 分类树选择器建议隐藏当前节点和子孙节点，避免提交后返回防环错误。

## 验证记录

- 环境：本地编译（未发布）
- 请求：`/Users/zhangxinyun/.local/bin/mvn -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`
- 结果：待本轮验证后补充
