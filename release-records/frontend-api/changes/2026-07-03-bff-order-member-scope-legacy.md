# 小程序订单按会员身份与历史迁移订单合并查询

## 基本信息

- 日期：2026-07-03
- 分支：uat -> prod
- 提交：本轮提交
- 发布环境：待发布
- 影响端：小程序、hkp-mp
- 变更类型：行为变更 / 无新增路径

## 变更摘要

小程序订单列表、分页、角标和详情按当前会员身份限定会员订单，同时保留同一微信 openId 下的非会员订单，并在登录会员后合并展示该手机号归属的老系统历史迁移订单。

## 涉及接口

| 方法 | Path | 变更前 | 变更后 | 前端动作 |
| --- | --- | --- | --- | --- |
| GET | `/api/bff/orders` | 已登录会员只按 `openId + 登录手机号` 查询，可能看不到此前非会员订单 | 未登录会员只看当前 `openId` 下非会员订单；已登录会员看当前会员订单 + 当前 `openId` 下非会员订单 + 当前手机号历史迁移订单 | 无需改入参 |
| GET | `/api/bff/orders/page` | 同上 | 同上，`statusCounts/tabCounts/sceneCounts` 与列表同口径 | 无需改入参 |
| GET | `/api/bff/orders/status-counts` | 同上 | 角标计数与订单列表同口径 | 无需改入参 |
| GET | `/api/bff/orders/{orderNo}` | 历史迁移订单因 `user_id != openId` 可能打不开；历史票务单无票码时可能报错 | 详情按同一可见范围校验；`LEGACY_IMPORT` 历史票务单无票码时返回空票码列表，不阻断详情 | 无需改入参 |

## 请求变化

- 新增字段：无
- 删除字段：无
- 必填变化：无
- Header/鉴权变化：无

## 响应变化

- 新增字段：无
- 删除字段：无
- 业务码/错误码：无新增
- 数据行为：
  - 非会员态订单列表只展示 `memberCheckout=false` 或无会员等级的当前 `openId` 订单。
  - 会员态订单列表展示当前会员订单、同 `openId` 非会员订单，以及 `app_id=LEGACY_IMPORT` 且手机号匹配当前会员的历史迁移订单。
  - 新下单会在订单 `context` 中写入 `memberNo/memberPhone/memberCheckout/memberIdentitySource`，用于后续精确隔离。

## 前端改造

- 是否需要改造：否
- 改造点：继续使用原订单接口即可
- 兼容策略：老会员历史迁移订单按 `LEGACY_IMPORT + legacyImported=true + contact_phone` 匹配当前会员手机号；历史会员订单若缺少 `memberNo/memberPhone`，保留 `contact_phone` 兼容。

## 验证记录

- 环境：本地
- 请求：定向单测覆盖 BFF 订单列表/分页/详情、order-service scoped list/detail、Mapper XML
- 结果：
  - `mvn -pl hellokitty-park-bff-service -Dtest=BffOrderControllerTest test` 通过，14/14
  - `mvn -pl hellokitty-park-order-service -Dtest=UnifiedOrderServiceTest,OrderLifecycleMapperXmlTest test` 通过，48/48
- 备注：待发布 `bff,order` 后用已登录会员验证 `/api/bff/orders/page?sceneType=ALL&page=1&pageSize=10` 同时返回非会员订单和老系统历史迁移订单。
