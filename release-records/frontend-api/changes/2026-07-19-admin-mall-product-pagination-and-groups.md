# 管理端商城商品列表分页与业务分组修复

## 基本信息

- 日期：2026-07-19
- 分支：fix/pos-gift-coupon-display-value（后端）/ feature/admin-business-platform（hkp-admin）
- 提交：见提交历史
- 发布环境：uat -> prod
- 影响端：后端管理平台 / hkp-admin
- 变更类型：缺陷修复

## 变更摘要

- 商品管理列表此前不传分页参数，永远只拉第一页 20 条，第 3 页起显示"暂无数据"；现在按 ProTable 的 current/pageSize 做服务端分页。
- 业务分组（实物商品/积分兑换/虚拟赠品/待完善）此前是只对当前页生效的前端过滤，多页数据下计数和结果都不对；现在改为服务端过滤，并给后端补了多值类型和"待完善"过滤能力。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/mall/products` | productType 仅单值；healthFlag 仅枚举值 | productType 支持逗号多值（如 `virtual,gift`）；healthFlag 新增 `notReady`（健康标记不含 ready） | 分组下拉改传 productType/healthFlag 参数，并透传 page/pageSize |

## 请求变化

- `productType`：新增逗号分隔多值（后端逐个归一校验，非法值仍报 `ADMIN_MALL_PRODUCT_TYPE_INVALID`）。
- `healthFlag`：新增 `notReady` 取值。
- 无既有取值语义变化。

## 响应变化

- 无字段变化；分页 total/list 与各分组过滤结果现在一致。

## 前端改造

- 是否需要改造：是（本次同步改造）。
- 改造点：`MallWorkspace.requestRecords` 透传 page/pageSize；`views` 业务分组由 client filter 改为 server params。
- 兼容策略：旧前端不传新参数时后端行为不变。

## 验证

- 后端：干净 worktree `mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile` 通过；新过滤 SQL 在生产库实测：实物 225、积分兑换 0、虚拟/赠品 0、待完善 100。
- 前端：`npx tsc --noEmit` 无新增错误（OrderWorkspace sceneTypeDisplay 为存量问题）。
- 发布后：商品管理第 3 页起有数据；业务分组各 tab 计数=服务端过滤总数。
