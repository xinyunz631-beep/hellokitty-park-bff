# 管理端订单渠道筛选收敛为三项

## 基本信息

- 日期：2026-07-17
- 分支：fix/pos-order-sync（后端）/ feature/admin-business-platform（hkp-admin）
- 提交：见提交历史
- 发布环境：uat -> prod
- 影响端：后端管理平台 / hkp-admin
- 变更类型：筛选项调整 / 文案调整

## 变更摘要

订单明细列表和订单指挥中心的"渠道"筛选收敛为三项：微信小程序（miniProgram）、管理控制台（admin）、线下POS（offline）。微信生态、OTA 渠道仅为老系统导入数据（`WECHAT_CHANNEL_LEGACY_IMPORT` 1,731 单），不再提供筛选项；列表渲染和导出仍走 `CHANNEL_LABELS` 全量映射，历史订单正常显示"微信生态"。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/orders` | channel 支持 miniProgram/admin/wechat/ota/offline | 不变；前端只传三项 | 下拉只显示三项 |
| GET | `/api/admin-config/orders/workbench` | 同上 | 不变；前端只传三项 | 下拉只显示三项 |

## 请求变化

- 无（前端不再发送 `channel=wechat/ota`；后端白名单保持不变）。

## 响应变化

- 无字段变化；`channel` 渲染文案：`miniProgram→微信小程序`、`admin→管理控制台`、`offline→线下POS`。

## 前端改造

- 是否需要改造：是（本次同步改造）。
- 改造点：`src/constants/content.ts` 的 `CHANNEL_LABELS` 文案三项更名；`OrderWorkspace` 的 `channelValueEnum`、`OrderCommandCenterWorkspace` 的 `channelOptions` 收敛为三项。
- 兼容策略：`wechat/ota` 键保留在 `CHANNEL_LABELS`，历史订单列表、导出、详情仍正常渲染。

## 验证

- 本地：`npx tsc --noEmit` 通过。
- 发布后：订单明细列表渠道下拉应只显示 微信小程序/管理控制台/线下POS；含 `WECHAT_CHANNEL_LEGACY_IMPORT` 的历史订单在全量列表显示"微信生态"。
