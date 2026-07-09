# 当前系统接口调用链路时序图

> 基于当前仓库 controller、Feign client、service、MQ/Redis/XXL-JOB 入口梳理。用于审核接口链路是否缺环节。

## 图片导出

PNG 和 `.mmd` 源文件已导出到 `docs/diagrams/current-system-interface-call-chain/`：

- `01-security-entry.png`：总入口与安全前置
- `02-auth-login-refresh-logout.png`：登录、刷新、登出链路
- `03-bff-page-read.png`：BFF 聚合与页面读接口
- `04-member-crm.png`：会员 CRM 链路
- `05-promotion-lifecycle.png`：促销试算、锁定、核销、释放链路
- `06-order-submit.png`：下单主链路
- `07-pay-prepay-query-callback.png`：支付拉起、查询、回调链路
- `08-order-thirdparty.png`：订单三方对接链路
- `09-admin-config-publish.png`：后台配置与发布链路
- `10-xxl-job-holiday-sync.png`：XXL-JOB 节假日同步链路

## 1. 总入口与安全前置

覆盖接口：
- 公开：`POST /api/bff/auth/mini-program/login`、`POST /api/bff/auth/refresh`、`GET /api/bff/purchase/**`、`GET /api/bff/cms/**`
- 需登录：除公开路径外的 `/api/bff/**`
- 需签名：非公开路径下的 `POST/PUT/PATCH/DELETE /api/bff/**`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序/前端
    participant BFF as bff-service
    participant JWT as JwtAuthenticationFilter
    participant SIG as ApiSignatureFilter
    participant Redis as Redis
    participant Biz as 下游业务服务

    MP->>BFF: 请求 /api/bff/**
    alt publicPaths
        BFF->>Biz: 直接进入业务转发/查询
        Biz-->>BFF: 业务响应
        BFF-->>MP: ApiResponse
    else 需登录
        BFF->>JWT: 校验 Authorization Bearer JWT
        JWT->>Redis: 查 token 黑名单
        Redis-->>JWT: token 状态
        JWT->>SIG: 建立 AuthenticatedUser
        alt POST/PUT/PATCH/DELETE 且命中签名保护
            SIG->>Redis: 查 signSecret + 写 nonce
            Redis-->>SIG: 签名密钥/nonce 结果
            SIG->>SIG: 校验 X-Timestamp/X-Nonce/X-Body-Sha256/X-Signature
        end
        SIG->>Biz: 进入 BFF controller
        Biz-->>BFF: 业务响应
        BFF-->>MP: ApiResponse
    end
```

## 2. 登录、刷新、登出链路

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BFF as bff-service AuthController
    participant Auth as MiniProgramAuthService
    participant WxAli as 微信/支付宝登录接口
    participant JWT as JwtTokenService
    participant Redis as AuthTokenStore(Redis)

    MP->>BFF: POST /api/bff/auth/mini-program/login(code, platform, appId)
    BFF->>Auth: login()
    Auth->>WxAli: exchangeCode()
    WxAli-->>Auth: openId/unionId/userId
    Auth->>JWT: 签发 accessToken
    Auth->>Redis: 保存 refreshToken + signSecret
    Auth-->>BFF: AuthTokenResponse
    BFF-->>MP: accessToken/refreshToken/signSecret

    MP->>BFF: POST /api/bff/auth/refresh(refreshToken)
    BFF->>Redis: 校验并删除旧 refreshToken
    BFF->>JWT: 签发新 accessToken
    BFF->>Redis: 保存新 refreshToken + signSecret
    BFF-->>MP: 新令牌

    MP->>BFF: POST /api/bff/auth/logout
    BFF->>Redis: 删除 refreshToken/signSecret，拉黑 accessToken jti
    BFF-->>MP: OK
```

## 3. BFF 聚合与页面读接口

覆盖接口：
- `GET /api/bff/modules`
- `GET /api/bff/purchase/menus`、`GET /api/bff/purchase/menus/{menuNo}`、`GET /api/bff/purchase/resources`
- `GET /api/bff/cms/resources`、`GET /api/bff/cms/resources/{slotCode}`
- `GET /api/bff/crm/entries/mall|coupons|exchanges|hotels|services`、`GET /api/bff/crm/entries/items/{itemNo}`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序/前端
    participant BFF as bff-service
    participant Order as order-service
    participant Promo as promotion-service
    participant Member as member-service
    participant Pay as pay-service
    participant Menu as menu-service
    participant Admin as admin-config-service
    participant Job as xxl-job-service
    participant Redis as Redis
    participant DB as PostgreSQL

    MP->>BFF: GET /api/bff/modules
    par 聚合模块状态
        BFF->>Order: GET /api/order/status
        BFF->>Promo: GET /api/promotion/status
        BFF->>Member: GET /api/member/status
        BFF->>Pay: GET /api/pay/status
        BFF->>Menu: GET /api/menu/status
        BFF->>Admin: GET /api/admin-config/status
        BFF->>Job: GET /api/xxl-job/status
    end
    BFF-->>MP: services[]

    MP->>BFF: GET purchase/cms/crm-entry/admin defaults
    alt 购票菜单
        BFF->>Menu: GET /api/menu/purchase/list 或 /{menuNo}
        Menu->>Redis: 读菜单缓存
        alt 未命中
            Menu->>DB: 查 purchase menu
            Menu->>Redis: 写缓存
        end
    else CMS/CRM 入口/默认配置
        BFF->>Admin: GET /api/admin-config/**
        Admin->>Redis: 读配置缓存
        alt 未命中
            Admin->>DB: 查配置表
            Admin->>Redis: 写缓存
        end
    end
    BFF-->>MP: 页面数据
```

## 4. 会员 CRM 链路

覆盖接口：
- `GET /api/bff/crm/center`、`GET/POST /api/bff/crm/profile`
- `GET/POST /api/bff/crm/addresses`、`POST /api/bff/crm/addresses/delete`、`POST /api/bff/crm/addresses/default`
- `GET /api/bff/crm/member-code`、`POST /api/bff/crm/legacy-bind`
- 内部：`/api/member/crm/**`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BFF as bff-service
    participant Member as member-service
    participant Repo as CrmMemberRepository
    participant DB as PostgreSQL
    participant Redis as Redis

    MP->>BFF: /api/bff/crm/**
    BFF->>BFF: 从 JWT 解析 platform/appId/externalUserId
    BFF->>Member: POST /api/member/crm/**
    alt profile/center/member-code
        Member->>Repo: findOrCreateProfile / center / memberCode
        Repo->>DB: 查/建会员档案、等级、权益
    else address save/delete/default
        Member->>Repo: 地址增删改查
        Repo->>DB: 写会员地址
        Repo->>Redis: 清理地址缓存
    else legacy-bind
        Member->>Repo: 按手机号绑定老会员
        Repo->>DB: 更新绑定关系
    end
    Member-->>BFF: CRM 数据
    BFF-->>MP: ApiResponse
```

## 5. 促销试算、锁定、核销、释放链路

覆盖接口：
- `POST /api/bff/promotion/quote|lock|confirm|release`
- `GET /api/bff/promotion/coupons/available`
- 内部：`/api/promotion/**`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序/前端
    participant BFF as bff-service
    participant Promo as promotion-service
    participant Repo as PromotionDataRepository
    participant Holiday as PromotionHolidayCache
    participant Redis as Redis
    participant DB as PostgreSQL
    participant Engine as PromotionRuleEngine/Optimizer

    MP->>BFF: /api/bff/promotion/quote
    BFF->>Promo: POST /api/promotion/quote
    Promo->>Holiday: 查节假日促销可用性
    Holiday->>Redis: 查 holiday cache
    Promo->>Repo: 查活动、券
    Repo->>DB: promotion_activity/member_coupon/holiday
    Promo->>Engine: 规则计算 + 互斥最优
    Promo->>Promo: 内存 snapshots 保存 QUOTED
    Promo-->>BFF: quoteSnapshotNo/金额/优惠明细

    MP->>BFF: /api/bff/promotion/lock
    BFF->>Promo: POST /api/promotion/lock
    Promo->>Promo: QUOTED -> LOCKED，生成 promotionSnapshotNo
    Promo->>Repo: lockCoupon(couponNo, snapshotNo, orderNo)
    Repo->>DB: 锁券
    Promo-->>BFF: lock 结果

    MP->>BFF: /api/bff/promotion/confirm 或 release
    BFF->>Promo: POST /api/promotion/confirm|release
    alt confirm
        Promo->>Repo: useCoupon()
        Repo->>DB: 券状态 USED
        Promo->>Promo: snapshot -> USED
    else release
        Promo->>Repo: releaseCoupon()
        Repo->>DB: 券状态释放
        Promo->>Promo: snapshot -> RELEASED
    end
    Promo-->>BFF: snapshot 结果
```

## 6. 下单主链路

覆盖接口：
- `POST /api/bff/orders/submit`
- `GET /api/bff/orders/{orderNo}`、`GET /api/bff/orders`
- 内部：`POST /api/order/orders`、`GET /api/order/orders/**`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BFF as bff-service BffOrderController
    participant Promo as promotion-service
    participant Order as order-service
    participant Pay as pay-service
    participant DB as PostgreSQL
    participant Redis as Redis
    participant Channel as 微信/支付宝

    MP->>BFF: POST /api/bff/orders/submit
    BFF->>BFF: 生成 orderNo，组装场景/渠道
    BFF->>Promo: POST /api/promotion/quote
    Promo-->>BFF: quoteSnapshotNo/应付金额
    BFF->>Promo: POST /api/promotion/lock
    Promo-->>BFF: promotionSnapshotNo
    BFF->>Order: POST /api/order/orders
    Order->>DB: insert park_order + park_order_item(PENDING_PAYMENT)
    Order->>Redis: 清理订单详情/列表缓存
    Order-->>BFF: OrderView
    alt 订单创建失败
        BFF->>Promo: POST /api/promotion/release
        Promo-->>BFF: release
    end
    opt createPayment=true 且 payableAmountCent > 0
        BFF->>Pay: POST /api/pay/prepay
        Pay->>DB: insert pay_payment_record(INIT)
        Pay->>Channel: 发起预支付
        Channel-->>Pay: prepayId/paymentParams
        Pay->>DB: update pay_payment_record(PAYING)
        Pay->>DB: insert pay_payment_operation_log(PREPAY)
        Pay-->>BFF: payNo/paymentParams
    end
    BFF-->>MP: order + quote + lock + prepay

    MP->>BFF: GET /api/bff/orders 或 /{orderNo}
    BFF->>Order: GET /api/order/orders/**
    Order->>Redis: 查订单缓存
    alt 未命中
        Order->>DB: 查 park_order/park_order_item
        Order->>Redis: 写缓存
    end
    Order-->>BFF: OrderView/list
    BFF-->>MP: ApiResponse
```

## 7. 支付拉起、查询、回调链路

覆盖接口：
- `POST /api/bff/pay/prepay`、`GET /api/bff/pay/payments/{payNo}`
- 内部：`POST /api/pay/prepay`、`GET /api/pay/payments/{payNo}`
- 渠道回调：`POST /api/pay/callback/wechat`、`POST /api/pay/callback/alipay`

```mermaid
sequenceDiagram
    autonumber
    participant MP as 小程序
    participant BFF as bff-service
    participant Pay as pay-service
    participant DB as PostgreSQL
    participant Channel as 微信/支付宝
    participant MQ as RabbitMQ
    participant Order as order-service
    participant Promo as promotion-service
    participant Third as thirdparty-service
    participant ZYB as 智游宝网关

    MP->>BFF: POST /api/bff/pay/prepay
    BFF->>Pay: POST /api/pay/prepay
    Pay->>DB: insert pay_payment_record
    Pay->>Channel: prepay(record)
    Channel-->>Pay: paymentParams
    Pay->>DB: update record PAYING
    Pay->>DB: insert operation_log PREPAY SUCCESS/FAILED
    Pay-->>BFF: PrepayResponse
    BFF-->>MP: 拉起支付参数

    MP->>BFF: GET /api/bff/pay/payments/{payNo}
    BFF->>Pay: GET /api/pay/payments/{payNo}
    Pay->>DB: 查支付流水
    alt 本地已 PAID
        Pay->>DB: insert operation_log QUERY IGNORED
    else 未支付/处理中
        Pay->>Channel: queryStatus(record)
        Channel-->>Pay: 支付状态
        Pay->>DB: insert operation_log QUERY SUCCESS/FAILED
        opt 渠道返回 PAID
            Pay->>DB: update record PAID
            Pay->>MQ: afterCommit publish order.payment.paid
        end
    end
    Pay-->>BFF: PaymentStatusResponse
    BFF-->>MP: 支付状态

    Channel->>Pay: POST /api/pay/callback/wechat|alipay
    Pay->>Pay: parseCallback + 验签/解析
    Pay->>DB: 查支付流水，校验渠道/金额/幂等
    Pay->>DB: update record PAID
    Pay->>DB: insert operation_log CALLBACK SUCCESS/FAILED/IGNORED
    Pay->>MQ: afterCommit publish order.payment.paid
    MQ->>Order: OrderPaymentListener 消费 order.payment.paid
    Order->>Promo: POST http://127.0.0.1:8082/api/promotion/confirm
    opt 票务订单
        Order->>Third: POST http://127.0.0.1:8089/api/thirdparty/order/zhiyoubao/orders/send-code
        Third->>ZYB: XML 发码
        ZYB-->>Third: 出票结果
        Third-->>Order: 票码/履约结果
    end
    Order->>Order: 更新订单履约状态
```

## 8. 订单三方对接链路

覆盖接口：
- `GET /api/order/thirdparty/status`
- 深大：`POST /api/order/thirdparty/shenda/orders/try-calc|confirm`、`POST /api/order/thirdparty/shenda/returns/try-calc|confirm`
- 智游宝：`POST /api/order/thirdparty/zhiyoubao/orders/send-code`、`GET /api/order/thirdparty/zhiyoubao/orders/{orderCode}/check-status|code-image|{orderCode}`、`POST /api/order/thirdparty/zhiyoubao/orders/{orderCode}/cancel`、`POST /api/order/thirdparty/zhiyoubao/tickets/return|batch-return`、`GET /api/order/thirdparty/zhiyoubao/tickets/retreat-status/{retreatBatchNo}`、`GET /api/order/thirdparty/zhiyoubao/sub-orders/{subOrderCode}/check-records`、`POST /api/order/thirdparty/zhiyoubao/spot-orders/{orderCode}/cancel`
- 智游宝回调：`GET|POST /api/thirdparty/zhiyoubao/callback/order-status` → MQ `order.zhiyoubao.status.callback` → `hellokitty.order.zhiyoubao-status.queue`

```mermaid
sequenceDiagram
    autonumber
    participant Caller as 内部调用方/控制台
    participant Order as order-service OrderThirdPartyController
    participant Third as thirdparty-service
    participant MQ as RabbitMQ
    participant Log as thirdparty_api_call_log
    participant Shenda as 深大移动平台
    participant ZYB as 智游宝网关

    Caller->>Order: /api/order/thirdparty/**
    Order->>Third: http://127.0.0.1:8089/api/thirdparty/order/**
    alt 深大订单/退货
        Third->>Shenda: login/token 缓存必要时刷新
        Third->>Shenda: tryCalc/confirm/return form POST
        Shenda-->>Third: JSON
        Third->>Log: 保存脱敏请求/响应/耗时
    else 智游宝主动调用
        Third->>ZYB: XML + sign POST
        ZYB-->>Third: XML
        Third->>Log: 保存脱敏请求/响应/耗时
    end
    Third-->>Order: 三方结果
    Order-->>Caller: ApiResponse

    Note over ZYB,Order: 智游宝订单状态回调改走 MQ，不再 Feign 回环
    ZYB->>Third: GET/POST /api/thirdparty/zhiyoubao/callback/order-status
    Third->>Third: 验签并标准化回调字段
    Third->>MQ: publish hellokitty.order.exchange / order.zhiyoubao.status.callback
    MQ->>Order: ZhiyoubaoOrderStatusCallbackListener
    Order->>Order: handleZhiyoubaoOrderStatusCallback()
```

## 9. 后台配置与发布链路

覆盖接口：
- `GET /api/admin-config/status|defaults`
- CMS：`GET/POST/DELETE /api/admin-config/cms/resources/**`
- 购票配置：`GET/POST/DELETE /api/admin-config/purchase/menus/**`
- CRM 配置：`GET/POST/DELETE /api/admin-config/crm/levels/**|benefits/**|entries/items/**`
- 促销发布：`POST /api/admin-config/promotion/publish/incremental`

```mermaid
sequenceDiagram
    autonumber
    participant AdminUI as 后台/控制台
    participant Admin as admin-config-service
    participant DB as PostgreSQL
    participant Redis as Redis
    participant Promo as promotion-service

    AdminUI->>Admin: CMS/购票/CRM 配置增删改查
    Admin->>DB: upsert/delete/list 配置表
    Admin->>Redis: 写/删/清理相关缓存
    Admin-->>AdminUI: 配置结果

    AdminUI->>Admin: POST /api/admin-config/promotion/publish/incremental
    Admin->>Redis: SET promotion config key
    opt publishType=HOLIDAY
        Admin->>Redis: SET holiday cache
    end
    Admin->>Redis: LPUSH promotion incrementalQueue
    Admin->>DB: insert admin_promotion_publish_log
    Admin-->>AdminUI: publishNo/status
    Redis--xPromo: 当前仓库未发现增量队列消费端
```

## 10. XXL-JOB 节假日同步链路

覆盖接口：
- `GET /api/xxl-job/status`
- `POST /api/xxl-job/holiday/sync`
- `POST /api/bff/xxl-job/holiday/sync`
- 定时任务：`holidaySyncJobHandler`

```mermaid
sequenceDiagram
    autonumber
    participant Trigger as BFF/控制台/XXL-JOB Admin
    participant Job as xxl-job-service
    participant Provider as TimorHolidayProvider
    participant DB as PostgreSQL
    participant Redis as Redis

    alt 手动触发
        Trigger->>Job: POST /api/xxl-job/holiday/sync?years=
    else 定时触发
        Trigger->>Job: holidaySyncJobHandler(jobParam)
    end
    Job->>Job: 解析年份，默认今年+明年
    loop 每个年份
        Job->>Provider: fetchYear(year)
        Provider-->>Job: 节假日列表
        loop 每个节假日
            Job->>DB: upsert promotion_holiday_calendar
            Job->>Redis: SET holiday cache
            Job->>Redis: SET promotion config key
            Job->>Redis: LPUSH promotion incrementalQueue
        end
    end
    Job-->>Trigger: fetched/saved/cache 统计
```

## 当前明显待补/待确认环节

1. 支付成功后订单状态推进缺口：pay-service 会发布 `order.payment.paid`，但当前仓库未发现 order-service 的 RabbitMQ 消费者，也未看到 `park_order` 从 `PENDING_PAYMENT` 改为已支付/待履约的实现。
2. 支付成功后促销核销缺口：promotion-service 有 `confirm`，BFF 也能转发，但支付回调/MQ 链路当前未自动调用 `promotion.confirm`。
3. 支付超时/取消释放优惠缺口：promotion-service 有 `release`，订单创建失败会释放，但未看到支付超时、订单取消、库存释放等统一补偿链路。
4. 促销增量队列消费缺口：admin-config 和 xxl-job 都会 `LPUSH promotion incrementalQueue`，但当前仓库未发现消费该队列并刷新 promotion 本地/缓存状态的代码。
5. 履约发码链路未串进主下单链路：order-service 有三方代理接口，thirdparty-service 能发智游宝码/调深大，但支付成功后未看到自动发码或外部订单确认编排。
6. 退款/退票闭环缺口：三方退货/退票接口存在，但当前未看到从订单售后、支付退款、优惠回滚到三方退票的完整业务入口。
7. 接口留痕不一致：thirdparty 有 `thirdparty_api_call_log`，pay 有 `pay_payment_operation_log`，但 BFF/order/member/promotion/admin-config 的普通业务接口目前主要靠日志/DB 状态，没有统一接口调用审计表。
8. 内存促销快照风险：promotion 的 quote/lock/confirm/release 当前依赖服务内 `snapshots` 内存态；服务重启、扩容多实例时，锁定快照可能丢失或跨实例不可见，需要审核是否要落库/Redis。
