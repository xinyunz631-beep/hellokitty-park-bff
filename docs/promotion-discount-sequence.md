# Promotion 促销规则引擎时序图

本文档描述 `hellokitty-park-promotion-service` 在乐园买票、乐园商城、园区餐饮三个场景下的统一促销链路。当前只作为方案文档，不包含代码实现。

相关技术设计见：[Promotion 通用促销引擎技术设计](promotion-engine-technical-design.md)。

核心原则：

- 使用一套通用促销引擎，通过 `sceneType=TICKET/MALL/DINING` 适配门票、商城、餐饮。
- 规则引擎只负责判断“哪些活动命中”。
- 促销服务负责互斥过滤、组合枚举、最优折扣计算、优惠分摊、锁券、核销和释放。
- 自动折扣和优惠券统一进入最优折扣计算，最终返回一个可锁定、可追溯的优惠快照。

## 通用促销引擎总流程

这张图是三个业务场景的公共流程。门票、商城、餐饮都走 `quote -> lock -> confirm/release` 的快照生命周期。

![通用促销引擎总流程](images/promotion-common-engine-sequence.png)

图片文件：

- PNG: `docs/images/promotion-common-engine-sequence.png`
- SVG: `docs/images/promotion-common-engine-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-common-engine-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户/小程序
    participant BFF as hellokitty-park-bff-service
    participant PROMO as hellokitty-park-promotion-service
    participant RULE as Drools 规则引擎
    participant EX as 互斥过滤器
    participant CALC as 最优折扣计算器
    participant DB as Postgres 促销/券/快照表
    participant ORDER as hellokitty-park-order-service

    U->>BFF: 门票/商城/餐饮结算试算
    BFF->>PROMO: POST /api/promotion/quote
    Note over BFF,PROMO: sceneType=TICKET/MALL/DINING<br/>商品明细、会员、渠道、优惠券、业务上下文

    PROMO->>DB: 查询场景可用活动、券、叠加规则、互斥规则
    DB-->>PROMO: 返回规则配置和用户可用券

    PROMO->>RULE: 构建 PromotionContext 并执行规则
    RULE-->>PROMO: 返回自动促销候选和可用券候选

    PROMO->>EX: 执行互斥过滤
    Note over EX: 活动互斥组、商品占用、券叠加、会员价/特价互斥、预算库存
    EX-->>PROMO: 返回合法候选集合

    PROMO->>CALC: 枚举合法组合并计算最优折扣
    CALC-->>PROMO: 返回最优方案、优惠明细、分摊结果

    PROMO->>DB: 保存 QUOTED 试算快照
    DB-->>PROMO: 返回 quoteSnapshotId
    PROMO-->>BFF: 返回试算结果
    BFF-->>U: 展示最终应付、优惠明细、推荐券

    U->>BFF: 提交订单
    BFF->>PROMO: POST /api/promotion/lock
    PROMO->>DB: 复核规则有效性、库存、券状态、互斥快照
    PROMO->>DB: 锁券并保存 LOCKED 优惠快照
    DB-->>PROMO: 返回 promotionSnapshotId
    PROMO-->>BFF: 返回锁定结果

    BFF->>ORDER: 创建订单，携带 promotionSnapshotId
    ORDER-->>BFF: 返回待支付订单
    BFF-->>U: 返回下单结果
```

## 乐园门票促销

覆盖早鸟价、亲子套票、会员折扣、生日券、渠道券、满减券。门票场景最重要的是入园日期、票种库存、游客类型和实名限制。

![乐园门票促销时序图](images/promotion-ticket-discount-sequence.png)

图片文件：

- PNG: `docs/images/promotion-ticket-discount-sequence.png`
- SVG: `docs/images/promotion-ticket-discount-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-ticket-discount-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户/小程序
    participant BFF as hellokitty-park-bff-service
    participant TICKET as 门票/订单服务
    participant MEMBER as hellokitty-park-member-service
    participant PROMO as hellokitty-park-promotion-service
    participant RULE as Drools 规则引擎
    participant DB as Postgres 促销/券/库存表

    U->>BFF: 选择票种、入园日期、游客信息
    BFF->>TICKET: 查询票种基础价、日历库存、实名限制
    TICKET-->>BFF: 成人票、儿童票、亲子票、年卡、库存
    BFF->>MEMBER: 查询会员等级、生日、权益标签
    MEMBER-->>BFF: 返回会员信息

    BFF->>PROMO: POST /api/promotion/quote<br/>sceneType=TICKET
    Note over BFF,PROMO: 票种、入园日期、游客类型、会员、渠道、指定券

    PROMO->>DB: 查询门票活动和用户可用券
    DB-->>PROMO: 早鸟价、亲子套票、会员折扣、生日券、渠道券、满减券

    PROMO->>RULE: 构建门票促销上下文并执行规则
    Note over PROMO,RULE: 日期、节假日、票种、游客年龄、会员等级、购票数量、渠道
    RULE-->>PROMO: 返回门票优惠候选

    PROMO->>PROMO: 执行门票互斥过滤
    Note over PROMO: 早鸟价/会员价/特价互斥<br/>亲子套票占用成人票+儿童票<br/>门票券与平台券按配置叠加
    PROMO->>PROMO: 计算门票最优折扣和分摊
    PROMO->>DB: 保存门票试算快照
    PROMO-->>BFF: 返回门票优惠明细、最终应付、推荐券

    U->>BFF: 提交门票订单
    BFF->>PROMO: POST /api/promotion/lock
    PROMO->>DB: 锁券、校验活动和票种上下文
    PROMO-->>BFF: 返回 promotionSnapshotId

    BFF->>TICKET: 创建门票订单，携带优惠快照ID
    TICKET-->>BFF: 返回待支付门票订单
    BFF-->>U: 返回下单结果
```

## 乐园商城促销

覆盖商品直降、满减、满折、N 件折扣、满赠、包邮、商品券、品类券、平台券、运费券。乐园商城可以复用电商促销能力，但命名和上下文按乐园自营商城收口。

![乐园商城促销时序图](images/promotion-park-mall-discount-sequence.png)

图片文件：

- PNG: `docs/images/promotion-park-mall-discount-sequence.png`
- SVG: `docs/images/promotion-park-mall-discount-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-park-mall-discount-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    actor U as 用户/小程序
    participant BFF as hellokitty-park-bff-service
    participant MALL as 乐园商城/订单服务
    participant MEMBER as hellokitty-park-member-service
    participant PROMO as hellokitty-park-promotion-service
    participant RULE as Drools 规则引擎
    participant DB as Postgres 促销/券/库存表

    U->>BFF: 乐园商城购物车结算
    BFF->>MALL: 查询 SKU 价格、库存、运费模板
    MALL-->>BFF: 返回商品、类目、品牌、库存、运费
    BFF->>MEMBER: 查询会员等级/标签/权益
    MEMBER-->>BFF: 返回会员信息

    BFF->>PROMO: POST /api/promotion/quote<br/>sceneType=MALL
    Note over BFF,PROMO: SKU、类目、品牌、店铺/自营、数量、运费、会员、指定券

    PROMO->>DB: 查询商城活动和用户可用券
    DB-->>PROMO: 商品直降、满减、满折、N件折扣、满赠、包邮、商品券、平台券

    PROMO->>RULE: 构建商城促销上下文并执行规则
    Note over PROMO,RULE: 商品、类目、品牌、会员、收货地、渠道、支付方式
    RULE-->>PROMO: 返回商城优惠候选

    PROMO->>PROMO: 执行商城互斥过滤
    Note over PROMO: 秒杀价/会员价/特价互斥<br/>商品券/店铺券/平台券叠加规则<br/>满赠与满减是否同享
    PROMO->>PROMO: 计算商城最优折扣、赠品和运费优惠
    PROMO->>DB: 保存商城试算快照
    PROMO-->>BFF: 返回商品优惠、券优惠、赠品、运费优惠、最终应付

    U->>BFF: 提交商城订单
    BFF->>PROMO: POST /api/promotion/lock
    PROMO->>DB: 锁券、校验活动库存/预算/使用次数
    PROMO-->>BFF: 返回 promotionSnapshotId

    BFF->>MALL: 创建商城订单，携带优惠快照ID
    MALL-->>BFF: 返回待支付商城订单
    BFF-->>U: 返回下单结果
```

## 园区餐饮促销

覆盖单品促销、整单满减、A+B 组合促销、第二份半价、配送费减免、商品券、品类券、整单券、配送券。

![园区餐饮促销时序图](images/promotion-dining-discount-sequence.png)

图片文件：

- PNG: `docs/images/promotion-dining-discount-sequence.png`
- SVG: `docs/images/promotion-dining-discount-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-dining-discount-sequence.mmd`

## 互斥与最优折扣计算

这张图是后续实现最优折扣算法的核心边界：规则引擎只输出候选，互斥过滤器剔除非法组合，最优折扣计算器再选择最低应付金额的方案。

![互斥与最优折扣计算时序图](images/promotion-discount-optimizer-mutual-exclusion-sequence.png)

图片文件：

- PNG: `docs/images/promotion-discount-optimizer-mutual-exclusion-sequence.png`
- SVG: `docs/images/promotion-discount-optimizer-mutual-exclusion-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-discount-optimizer-mutual-exclusion-sequence.mmd`

## 快照生命周期

优惠快照需要支持支付成功核销，也需要支持订单取消或支付超时释放。

![促销快照生命周期时序图](images/promotion-snapshot-lifecycle-sequence.png)

图片文件：

- PNG: `docs/images/promotion-snapshot-lifecycle-sequence.png`
- SVG: `docs/images/promotion-snapshot-lifecycle-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-snapshot-lifecycle-sequence.mmd`

## 支付成功后核销

支付成功后由订单服务触发促销核销。促销服务只核销已锁定的优惠快照，避免试算结果被重复使用。

![支付成功后优惠核销时序图](images/promotion-coupon-confirm-sequence.png)

图片文件：

- PNG: `docs/images/promotion-coupon-confirm-sequence.png`
- SVG: `docs/images/promotion-coupon-confirm-sequence.svg`
- Mermaid 源文件: `docs/diagrams/promotion-coupon-confirm-sequence.mmd`

## 互斥规则分类

后续实现时建议至少支持这些互斥维度：

- 活动互斥组：同一互斥组内只能选一个活动。
- 优惠类型互斥：会员价、秒杀价、特价、早鸟价、第二份半价这类商品价优惠通常互斥。
- 商品占用互斥：一件商品、票项或菜品被套票、A+B、第二份半价占用后，不能再参与另一条商品级改价活动。
- 券互斥：商品券、品类券、门票券、餐饮券、平台券、运费券是否可叠加，由活动配置控制。
- 场景互斥：门票券不能用于商城 SKU，餐饮券不能用于门票，除非配置为平台通用券。
- 预算互斥：活动预算、券库存、用户使用次数不足时，候选优惠直接剔除。
- 结果互斥：同金额方案按优先级选择，避免每次试算返回不同组合。
