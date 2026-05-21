# Promotion 通用促销引擎技术设计

本文档描述乐园买票、乐园商城、园区餐饮统一使用的促销引擎方案。当前是技术方案，不包含代码实现。

## 设计结论

促销能力不按“门票一套、商城一套、餐饮一套”分别实现，而是抽象为：

```text
通用促销引擎
  ├── TICKET 门票场景
  ├── MALL 乐园商城场景
  └── DINING 园区餐饮场景
```

通用部分负责规则命中、互斥过滤、最优折扣计算、优惠分摊、锁券、核销和释放。场景部分只负责补充业务上下文和专属规则。

## 场景划分

| 场景 | 适用业务 | 关键上下文 | 常见优惠 |
| --- | --- | --- | --- |
| `TICKET` | 乐园门票、年卡、套票 | 票种、入园日期、游客类型、日历库存、实名限制、会员等级、渠道 | 早鸟价、亲子套票、会员折扣、生日券、渠道券、满减券 |
| `MALL` | 乐园商城、周边商品 | SKU、类目、品牌、库存、收货地、运费、会员等级、支付渠道 | 商品直降、满减、满折、N 件折扣、满赠、包邮、商品券、平台券 |
| `DINING` | 园区餐饮、外卖配送 | 门店、菜品、分类、套餐、堂食/外卖、配送费、时段 | 单品促销、第二份半价、A+B 套餐、整单满减、配送费减免、餐饮券 |

## 核心模型

| 模型 | 说明 |
| --- | --- |
| `PromotionContext` | 一次试算的完整上下文，包含 `sceneType`、会员、渠道、商品/票/菜品明细、业务扩展字段 |
| `PromotionItem` | 可参与优惠的明细行，门票、SKU、菜品都统一抽象为 item |
| `PromotionCandidate` | 规则引擎命中的自动优惠候选 |
| `CouponCandidate` | 用户可使用的优惠券候选 |
| `MutualExclusionPolicy` | 互斥规则，包含活动互斥组、优惠类型互斥、商品占用、券叠加规则 |
| `PromotionPlan` | 计算出的一个合法优惠组合 |
| `DiscountAllocation` | 优惠分摊结果，记录优惠金额落到订单、商品、运费或票项上的明细 |
| `PromotionSnapshot` | 试算/锁定/核销快照，用于下单、支付、退款、对账追溯 |

## 统一处理流程

1. BFF 按业务场景组装 `PromotionContext`。
2. promotion-service 先按业务日期读取节假日促销配置，Redis 命中优先，未命中再查数据库。
3. promotion-service 通过 MyBatis 查询有效活动、用户券、互斥配置和叠加配置。
4. Drools 只判断“哪些活动命中”，返回候选列表。
5. 互斥过滤器剔除非法候选，例如商品占用冲突、活动互斥组冲突、券不可叠加、预算库存不足。
6. 最优折扣计算器枚举合法组合，计算每个组合的最终应付金额。
7. 同金额方案按优先级稳定排序，避免同一个订单每次试算返回不同优惠。
8. 返回最优方案，并保存可追溯的试算快照。
9. 用户提交订单时锁定优惠方案，支付成功后核销，取消或超时释放。

## 互斥规则

建议第一版至少支持这些互斥维度：

- 活动互斥组：同一互斥组内只能选一个活动。
- 优惠类型互斥：会员价、秒杀价、特价、早鸟价通常互斥。
- 商品占用互斥：一个 item 被套票、A+B、第二份半价占用后，不能再参与另一个商品级改价活动。
- 券叠加互斥：商品券、品类券、店铺券、平台券、门票券、运费券是否可叠加由配置决定。
- 场景互斥：门票券不能用于商城 SKU，餐饮券不能用于门票，除非配置为平台通用券。
- 预算库存互斥：活动预算、券库存、用户使用次数不足时直接剔除。
- 结果稳定互斥：优惠金额相同的方案按用户券优先、临期券优先、平台成本低优先、活动优先级高优先排序。

## 优惠计算顺序

建议使用固定计算顺序，方便解释、退款和对账：

1. 商品/票项/菜品级价格优惠：早鸟价、会员价、特价、单品折扣、第二份半价。
2. 组合优惠：亲子套票、A+B 套餐、N 件折扣。
3. 订单级自动优惠：满减、满折、满赠。
4. 优惠券：商品券、品类券、门票券、餐饮券、店铺券、平台券。
5. 配送费/运费优惠：配送费减免、包邮券。
6. 分摊和抹零：按金额比例分摊，最后一项补差，确保总优惠金额一致。

## 接口草案

| 接口 | 说明 |
| --- | --- |
| `POST /api/promotion/quote` | 促销试算，返回最优优惠方案、推荐券、优惠分摊、`quoteSnapshotId` |
| `POST /api/promotion/lock` | 下单前锁定优惠方案，返回 `promotionSnapshotId` |
| `POST /api/promotion/confirm` | 支付成功后核销优惠快照和优惠券 |
| `POST /api/promotion/release` | 订单取消或支付超时释放锁定的券和快照 |
| `GET /api/promotion/coupons/available` | 查询某个场景下用户可用券 |
| `POST /api/admin-config/promotion/publish/incremental` | 后台控制台增量发布促销活动、优惠券模板、节假日配置，并同步 Redis |

## Mock 数据

当前接口实现保留一份 mock 数据用于本地测试；真实服务可通过 `PROMOTION_MOCK_ENABLED=false` 切换到 MyBatis/Postgres 查询。Flyway `V2__insert_promotion_mock_data.sql` 会写入同样语义的种子数据，便于直接联调数据库模式。

| 场景 | Mock 活动 | Mock 优惠券 |
| --- | --- | --- |
| `TICKET` | 门票早鸟九折、亲子套票立减30元 | `CP_TICKET_BIRTHDAY_50` 门票生日券50元 |
| `MALL` | 乐园商城满200减30、满99包邮 | `CP_MALL_PLATFORM_20` 商城平台券20元 |
| `DINING` | 主食每份立减5元、主食加饮品立减10元、餐饮满100减10、配送费减免 | `CP_DINING_10` 餐饮券10元 |

默认 mock 用户为 `USER10001`。

## 节假日促销可用

促销活动和券模板都增加 `holiday_available` 字段，用于控制节假日是否可参与该活动或使用该券。`promotion_holiday_calendar` 维护日期维度的总开关，例如劳动节促销可用、园区闭园日促销不可用、餐饮高峰日关闭促销等。

试算时业务日期按以下顺序解析：

1. 订单上下文 `context.visitDate`、`context.bizDate`、`context.orderDate`、`context.useDate`。
2. 明细属性 `attributes.visitDate`、`attributes.bizDate`、`attributes.orderDate`、`attributes.useDate`。
3. 未传日期时使用服务当前日期。

Redis key 规范：

| Key | 说明 |
| --- | --- |
| `hellokitty:promotion:holiday:{sceneType}:{holidayDate}` | 节假日促销开关缓存 |
| `hellokitty:promotion:config:{publishType}:{sceneType}:{targetNo}` | 控制台增量发布后的目标配置快照 |
| `hellokitty:promotion:sync:incremental` | 增量发布事件队列 |

控制台发布节假日配置时，admin-config-service 会同时写入发布流水表和 Redis；promotion-service 试算时优先读取 Redis，未命中再通过 MyBatis 查询 `promotion_holiday_calendar`。

### XXL-JOB 节假日同步

`hellokitty-park-xxl-job-service` 提供 `holidaySyncJobHandler`，用于定时从外部节假日接口拉取节假日、调休工作日，并在本地补齐普通周末。

推荐在 XXL-JOB Admin 中配置：

| 配置项 | 建议值 |
| --- | --- |
| JobHandler | `holidaySyncJobHandler` |
| Cron | `0 30 2 * * ?` |
| 路由策略 | 第一个 |
| 阻塞处理策略 | 单机串行 |
| 任务参数 | 空表示同步当前年和下一年；也支持 `2026`、`2026,2027`、`2026-2028` |

选择每天凌晨 02:30 的原因是避开白天购票、商城和餐饮高峰，同时可以及时覆盖节假日、调休或外部数据修正。同步后会写入 `promotion_holiday_calendar`，并刷新：

| Redis Key | 说明 |
| --- | --- |
| `hellokitty:promotion:holiday:ALL:{holidayDate}` | 日期级节假日促销缓存 |
| `hellokitty:promotion:config:HOLIDAY:ALL:{holidayNo}` | 节假日配置快照 |
| `hellokitty:promotion:sync:incremental` | 增量发布事件队列 |

运维也可以调用 `POST /api/xxl-job/holiday/sync?years=2026,2027` 手动触发同步。

## 数据表草案

| 表 | 说明 |
| --- | --- |
| `promotion_activity` | 活动主表，记录场景、类型、时间、优先级、互斥组、预算、节假日可用开关 |
| `promotion_rule` | 活动规则配置，可存 JSON 条件或 Drools 规则引用 |
| `promotion_coupon_template` | 优惠券模板，记录券类型、适用场景、门槛、叠加规则、节假日可用开关 |
| `promotion_member_coupon` | 用户券实例，记录可用、锁定、已使用、已过期状态 |
| `promotion_holiday_calendar` | 节假日促销日历，维护日期级促销可用开关 |
| `promotion_snapshot` | 试算、锁定、核销快照 |
| `promotion_snapshot_detail` | 优惠分摊明细，支持退款、售后和对账 |
| `promotion_budget_log` | 活动预算和使用次数流水 |
| `admin_promotion_publish_log` | 后台控制台促销增量发布流水 |

## 控制台增量发布

控制台保存活动、券模板、节假日配置后调用 `POST /api/admin-config/promotion/publish/incremental`。发布请求只包含单个目标的增量配置，避免全量刷新。

发布类型：

| publishType | 说明 |
| --- | --- |
| `ACTIVITY` | 发布促销活动配置 |
| `COUPON_TEMPLATE` | 发布优惠券模板配置 |
| `HOLIDAY` | 发布节假日促销可用配置 |

节假日发布 payload 必填字段：

| 字段 | 说明 |
| --- | --- |
| `holidayDate` | 日期，格式 `yyyy-MM-dd` |
| `holidayName` | 日期名称 |
| `holidayType` | 日期类型，例如 `LEGAL_HOLIDAY`、`BLACKOUT_DAY` |
| `promotionAvailable` | 当天是否允许使用促销 |

时序图见 `docs/diagrams/promotion-admin-incremental-publish-sequence.mmd`。

## 实现拆分建议

第一阶段建议只实现基础闭环：

- `TICKET` 门票试算：早鸟价、亲子套票、满减券、生日券。
- `MALL` 商城试算：商品直降、满减、平台券、包邮。
- `DINING` 餐饮试算：单品立减、A+B、整单满减、配送费减免。
- 通用互斥过滤和最优折扣计算。
- 锁券、核销、释放快照。

第二阶段再扩展满赠、预算精细化、跨订单用券限制、退款反算和活动成本归因。
