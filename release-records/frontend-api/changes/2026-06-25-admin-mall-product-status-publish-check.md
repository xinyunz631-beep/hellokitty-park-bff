# 管理端商城状态接口强制发布检查

## 基本信息

- 日期：2026-06-25
- 分支：release/prod-20260625
- 提交：待提交
- 发布环境：未发布（本轮按要求只改代码和记录，不发布）
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为修复 / 错误码复用 / 无新增路径

## 变更摘要

`PATCH /api/admin-config/mall/products/{id}/status` 进入 `published` 或 `onSale` 时复用发布检查，防止旧状态接口绕过 `/publish-check` 或 `/operation` 直接上架配置不完整的商品。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| PATCH | `/api/admin-config/mall/products/{id}/status` | 可直接写入 `publishStatus=published` 或 `saleStatus=onSale` | 当目标状态进入 `published` 或 `onSale` 且原状态未处于该状态时，后端先执行发布检查；失败返回 `ADMIN_MALL_PRODUCT_PUBLISH_CHECK_FAILED` 和首个阻断原因 | 无需新增字段；展示现有业务错误，推荐继续优先使用 `/operation` 和 `/publish-check` |

## 请求变化

- 无新增字段。
- 草稿保存、下架、归档等非发布/上架方向状态变更不受影响。

## 响应变化

- 错误码：复用 `ADMIN_MALL_PRODUCT_PUBLISH_CHECK_FAILED`。
- 数据行为：发布/上架状态变更必须通过主图、分类、SKU、库存、配送、票务关联等发布检查。

## 前端改造建议

- 是否需要改造：否。
- 改造点：保持现有业务错误提示；不要使用旧 `/status` 接口绕过发布检查。
- 兼容策略：旧接口路径继续可用，只有进入 `published` 或 `onSale` 时收紧校验。

## 验证记录

- 环境：本地编译（未发布）
- 请求：`/Users/zhangxinyun/.local/bin/mvn -pl hellokitty-park-admin-config-service -am -DskipTests -Dcode.quality.skip=true compile`
- 结果：`hellokitty-park-admin-config-service` 编译通过，`BUILD SUCCESS`
