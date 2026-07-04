# 管理后台首页场景渠道与核销排行口径修正

## 基本信息

- 日期：2026-07-04
- 分支：uat
- 影响端：后端管理平台、hkp-admin
- 变更类型：响应口径修正 / 展示口径修正 / 无新增路径

## 变更摘要

管理后台首页 `GET /api/admin-config/dashboard/overview` 继续保持原路径和顶层字段，但修正两类误导展示：

- `channelOrders` 不再按小程序、微信、OTA 等原始来源渠道展示，改为门票、酒店、商城、餐饮、POS线下、后台录入等场景渠道固定维度。
- `attractionRanks` 的真实来源是当日票务核销数据，不存在访问、喜欢、等待和拥挤状态闭环；本次改为返回核销次数、核销票码数和最近核销时间，前端同步展示为“票务项目核销排行”。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/dashboard/overview` | `channelOrders` 返回小程序/微信/OTA/后台/线下渠道；`attractionRanks` 以 `accessCount/likeCount/waitingMinutes/status` 展示成实时热度 | `channelOrders` 返回场景渠道；`attractionRanks` 返回真实核销排行字段 `verificationCount/verifiedTickets/lastVerifiedAt`，保留 `accessCount=verificationCount` 兼容旧消费 | hkp-admin 首页标题和表格列已同步，不再展示 OTA 和伪实时热度 |
| GET | `/api/dashboard/overview` | 兼容旧路径，同旧口径 | 兼容旧路径，同新口径 | 旧调用可继续使用，但正式后台仍走 `/api/admin-config/**` |

## 响应变化

- 新增字段：
  - `attractionRanks[].verificationCount`：当日该票务项目核销次数。
  - `attractionRanks[].verifiedTickets`：当日该票务项目被核销的票码数量。
  - `attractionRanks[].lastVerifiedAt`：当日该票务项目最近核销时间。
- 兼容字段：
  - `attractionRanks[].accessCount` 暂保留，值等于 `verificationCount`。
- 语义废弃：
  - `attractionRanks[].likeCount`、`waitingMinutes`、`status` 不再作为后端事实输出。
- 数据行为：
  - `channelOrders` 固定补齐门票、酒店、商城、餐饮、POS线下、后台录入，缺失维度补 `0`。
  - 后台录入和 POS/线下按 `park_order.channel` 优先归类；其余订单按 `park_order.scene_type` 归类到门票、酒店、商城或餐饮。
  - `attractionRanks` 继续来自 `admin_ticket_instance.last_verified_at` 当日窗口，按核销次数 Top 5 排序；当日无核销时为空数组。

## 验证记录

- 本地通过：`~/.local/bin/mvn -q -DskipTests -pl hellokitty-park-admin-config-service -am compile`
- 本地通过：`PATH=/opt/homebrew/opt/node@22/bin:$PATH corepack yarn typecheck`
- 本地通过：`PATH=/opt/homebrew/opt/node@22/bin:$PATH corepack yarn build`
