# 门票预订套餐分区排到标准门票前

## 基本信息

- 日期：2026-07-21
- 影响端：小程序、hkp-mp
- 变更类型：行为变更 / Tab 分区顺序调整

## 变更摘要

`displaySection.sortOrder` 调整为：

| key | 原顺序 | 新顺序 |
| --- | --- | --- |
| combo（暑期套餐） | 20 | **10** |
| ticket（标准门票） | 10 | **20** |
| annualPass（年卡） | 30 | 30 |
| fastPass（快速通） | 40 | 40 |

小程序按 `displaySection.sortOrder` 渲染 Tab 后，「暑期套餐」会出现在「标准门票」前面。控制台仍不能配置分区顺序，仅商品列表 `sortOrder` 可拖拽。

## 接口影响

| 方法 | Path | 变更 |
| --- | --- | --- |
| GET | `/api/bff/tickets/products**` | `displaySection.sortOrder`：combo=10，ticket=20 |

## 前端动作

- hkp-mp 零改造（已按 sortOrder 排序即可）

## 发布与验证

- 需发布：`order`（BFF 透传，通常无需单独发）
- 定向：`TicketProductDisplaySectionTest`
