# 管理后台工作台概览接入当日真实聚合

## 基本信息

- 日期：2026-06-21
- 分支：uat
- 提交：6a8101a、c13ab2b
- 发布环境：UAT
- 影响端：后端管理平台、hkp-admin
- 变更类型：行为变更 / 响应数据来源修复 / 无新增路径

## 变更摘要

`GET /api/admin-config/dashboard/overview` 原先只返回空数组结构，导致工作台接口 200 但图表无数据；本次改为从真实订单、票务核销、售后、物流、评价、风控和会员表按当日窗口聚合，并对前端图表必要维度做零填充。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/admin-config/dashboard/overview` | `metrics`、`trafficTrend`、`channelOrders`、`businessRevenue`、`attractionRanks`、`moduleHealth`、`todos` 均为空数组 | 返回当日真实聚合数据；无订单或无收入时，趋势、渠道、业态和健康度仍返回固定维度零值数据 | 不需要改路径或字段；前端刷新即可展示真实空态或真实聚合值 |
| GET | `/api/dashboard/overview` | 兼容旧路径，同样为空数组 | 兼容旧路径，同样返回当日真实聚合数据 | 旧调用可继续使用，但 hkp-admin 应优先走 `/api/admin-config/**` |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无，仍由管理端网关或 admin-config 鉴权链路控制

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无变化，成功仍为 `success=true`、`code=OK`
- 数据行为：
  - `metrics` 固定返回工作台指标卡，包含今日订单、支付订单、支付金额、待入园、今日入园、售后待审、待发货、评价待审、会员新增。
  - `trafficTrend` 固定返回 `00:00` 到 `23:00` 的 `线上订单` 和 `入园人次` 两类折线点，缺失小时补 `0`。
  - `channelOrders` 固定返回小程序、微信渠道、OTA、后台录入、线下渠道，缺失渠道补 `0`。
  - `businessRevenue` 固定返回票务、酒店、商城、餐饮，金额单位保持“分”，前端继续按现有逻辑除以 100 展示人民币。
  - `attractionRanks` 返回当日已核销票务项目 Top 5；当日无核销时可为空数组。
  - `moduleHealth` 固定返回票务中心、订单中心、在线商城、售后服务、会员中心。
  - `todos` 仅在有待处理事项时返回，否则为空数组。

## 前端改造

- 是否需要改造：否。
- 改造点：无，响应字段结构与 hkp-admin 当前 `DashboardOverview` 类型保持一致。
- 兼容策略：后端保留 `/api/dashboard/overview` 旧路径兼容，但管理端正式路径仍为 `/api/admin-config/dashboard/overview`。

## 验证记录

- 环境：本地
- 请求：`~/.local/bin/mvn -q -DskipTests -Dcode.quality.skip=true -pl hellokitty-park-admin-config-service -am compile`
- 结果：通过
- 备注：`git diff --check` 通过。

- 环境：UAT
- 请求：登录态 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/dashboard/overview`
- 结果：`200 success=true`，`metrics=9`、`trafficTrend=48`、`channelOrders=5`、`businessRevenue=4`、`attractionRanks=0`、`moduleHealth=5`、`todos=2`；当前当日事实数据为今日订单 `7`、支付订单 `0`、支付金额 `0`、售后待审 `3`。
- 备注：后端 `6a8101a` 已通过服务器侧 Jenkins job shell fallback 发布 `admin-config`，进程 `hellokitty-admin-config` 重启后健康检查返回 `UP`。

- 环境：UAT 性能复测
- 请求：登录态 `GET https://hellokitty-uat.yoursite.xin/api/admin-config/dashboard/overview`
- 结果：定位到 `dashboardSummary` 中 `crm_member_profile` 今日新增会员统计对约 49 万行会员档案做 Parallel Seq Scan，单子查询优化前 `Execution Time 1559ms`；`c13ab2b` 新增 `idx_crm_member_profile_created` 后改为 Index Only Scan，单子查询 `Execution Time 0.065ms`。
- 备注：UAT 当前未启用 Flyway schema history 自动迁移，已将 `V46__optimize_dashboard_member_created_index.sql` 同内容索引直接执行到 UAT 并 `ANALYZE crm_member_profile`；接口公网连续复测 `total=0.491s/0.206s/0.091s/0.095s/0.106s`，稳定请求约 100ms。
