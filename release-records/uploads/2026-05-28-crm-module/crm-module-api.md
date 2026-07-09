# CRM 会员中心接口说明

本文档给小程序前端和后台控制台使用。CRM 查询类接口统一遵守 Redis -> PostgreSQL -> 回填 Redis，配置类写接口保存后清理相关 Redis 缓存。

## 1. 公网测试入口

```text
https://hellokitty-uat.yoursite.xin
```

当前 Nginx 对 BFF 支持 `/bff` 前缀，前端可优先使用：

```text
https://hellokitty-uat.yoursite.xin/bff
```

例如小程序会员中心：

```http
GET https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/center
```

## 2. 小程序前端接口

CRM 小程序接口都需要登录态：

```http
Authorization: Bearer <accessToken>
```

`POST /api/bff/crm/profile` 属于写接口，还需要现有 BFF 签名头：

```text
X-Timestamp
X-Nonce
X-Body-Sha256
X-Signature
```

### 2.1 查询会员中心

```http
GET /api/bff/crm/center
```

用途：会员中心首页，返回用户资料、等级规则、当前等级权益。

返回 `data` 示例：

```json
{
  "profile": {
    "memberNo": "MBR_5D2C8A2B6B2C4A8F",
    "platform": "WECHAT",
    "appId": "wx72b9e08ce45d3e79",
    "externalUserId": "openid_xxx",
    "nickName": "微信用户",
    "avatarUrl": "",
    "phone": "13451896732",
    "levelCode": "L1",
    "levelName": "初级会员",
    "levelNo": 1,
    "badgeColor": "#FFC23D",
    "growthValue": 0,
    "nextLevelCode": "L2",
    "nextLevelName": "中级会员",
    "nextLevelGrowth": 6000,
    "couponCount": 5,
    "favoriteCount": 0,
    "distributionAmountCent": 0
  },
  "levels": [
    {
      "levelCode": "L1",
      "levelName": "初级会员",
      "levelNo": 1,
      "growthThreshold": 0,
      "badgeColor": "#FFC23D"
    }
  ],
  "benefits": [
    {
      "benefitNo": "BENEFIT_L1_SHOPPING",
      "levelCode": "L1",
      "benefitType": "SHOPPING",
      "benefitTitle": "购物特权",
      "benefitSummary": "线上官方商城及园内商店消费享 9.8 折",
      "highlightText": "9.8折"
    }
  ]
}
```

### 2.2 查询会员资料

```http
GET /api/bff/crm/profile
```

用途：个人资料页，包含头像、姓名、手机、身份证、生日、性别、地区、车牌号、线上商城地址。

### 2.3 保存会员资料

```http
POST /api/bff/crm/profile
Content-Type: application/json
```

请求体：

```json
{
  "nickName": "微信用户",
  "avatarUrl": "https://hellokitty-uat.yoursite.xin/ng/avatar.png",
  "phone": "13451896732",
  "idCardNo": "330000199001010000",
  "birthday": "1990-01-01",
  "gender": "UNKNOWN",
  "regionCode": "330523",
  "regionName": "浙江省湖州市安吉县",
  "carPlateNo": "浙A12345",
  "onlineStoreUrl": "https://shop.example.com/member"
}
```

字段允许局部更新，空字段不会覆盖已有值。

### 2.4 查询我的地址

```http
GET /api/bff/crm/addresses
```

用途：服务与工具里的“我的地址”入口。

### 2.5 保存我的地址

```http
POST /api/bff/crm/addresses
Content-Type: application/json
```

请求体：

```json
{
  "addressNo": "ADDR_001",
  "contactName": "张三",
  "phone": "13451896732",
  "provinceCode": "330000",
  "provinceName": "浙江省",
  "cityCode": "330500",
  "cityName": "湖州市",
  "districtCode": "330523",
  "districtName": "安吉县",
  "detailAddress": "Hello Kitty 乐园",
  "defaultAddress": true
}
```

新增时 `addressNo` 可为空；编辑时传已有 `addressNo`。

### 2.6 删除我的地址

```http
POST /api/bff/crm/addresses/delete
```

```json
{
  "addressNo": "ADDR_001"
}
```

### 2.7 设置默认地址

```http
POST /api/bff/crm/addresses/default
```

```json
{
  "addressNo": "ADDR_001"
}
```

### 2.8 查询会员码

```http
GET /api/bff/crm/member-code
```

用途：底部中间会员码入口。

### 2.9 老会员绑定

```http
POST /api/bff/crm/legacy-bind
Content-Type: application/json
```

```json
{
  "phone": "13451896732"
}
```

### 2.10 P1 商城、领券、兑换、酒店和服务工具

这些接口用于小程序会员中心的后续功能入口。返回配置统一从 `admin-config-service` 读取，底层查询顺序固定为 Redis -> PostgreSQL -> 回填 Redis。

| 模块 | 方法 | 地址 | 说明 |
| --- | --- | --- | --- |
| 官方商城 | `GET` | `/api/bff/crm/p1/mall` | onlineStore/官方商城入口 |
| 领券中心 | `GET` | `/api/bff/crm/p1/coupons` | 优惠券入口和券包配置 |
| 兑换专区 | `GET` | `/api/bff/crm/p1/exchanges` | K 币/成长值兑换入口和服务兑换券 |
| 酒店服务 | `GET` | `/api/bff/crm/p1/hotels` | 酒店入口和房型入口 |
| 服务工具 | `GET` | `/api/bff/crm/p1/services` | 会员权益、我的地址、老会员绑定、开发票、联系客服等入口 |
| 配置详情 | `GET` | `/api/bff/crm/p1/items/{itemNo}` | 单个 P1 配置详情 |

返回 `data` 示例：

```json
[
  {
    "itemNo": "EXCHANGE_KCOIN_GIFT",
    "itemType": "EXCHANGE",
    "itemName": "K 币礼品兑换",
    "subtitle": "6000 成长值可兑换测试礼品",
    "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
    "linkType": "PAGE",
    "linkTarget": "/pages/exchange/detail?itemNo=EXCHANGE_KCOIN_GIFT",
    "priceCent": 0,
    "originalPriceCent": 0,
    "pointsCost": 6000,
    "stockTotal": 100,
    "stockAvailable": 100,
    "badgeText": "可兑换",
    "tagText": "成长值兑换",
    "sortOrder": 100,
    "status": "ENABLED",
    "extraPayload": "{\"exchangeType\":\"GIFT\",\"buttonText\":\"立即兑换\"}"
  }
]
```

## 3. 后台配置接口

后台控制台直接调用 `admin-config-service`。

### 3.1 会员等级配置

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/crm/levels` | 查询后台全量等级配置 |
| `GET` | `/api/admin-config/crm/levels/active` | 查询启用等级配置 |
| `GET` | `/api/admin-config/crm/levels/{levelCode}` | 查询单个等级配置 |
| `POST` | `/api/admin-config/crm/levels` | 新增或更新等级配置 |
| `DELETE` | `/api/admin-config/crm/levels/{levelCode}` | 软删除等级配置 |

保存等级配置请求：

```json
{
  "levelCode": "L2",
  "levelName": "中级会员",
  "levelNo": 2,
  "growthThreshold": 6000,
  "badgeColor": "#27C8D8",
  "iconUrl": "",
  "sortOrder": 90,
  "status": "ENABLED",
  "description": "成长值达到 6000 自动升级",
  "updatedBy": "admin"
}
```

### 3.2 会员权益配置

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/crm/benefits?levelCode=L1` | 查询后台全量权益配置 |
| `GET` | `/api/admin-config/crm/benefits/active?levelCode=L1` | 查询启用权益配置 |
| `GET` | `/api/admin-config/crm/benefits/{benefitNo}` | 查询单个权益配置 |
| `POST` | `/api/admin-config/crm/benefits` | 新增或更新权益配置 |
| `DELETE` | `/api/admin-config/crm/benefits/{benefitNo}` | 软删除权益配置 |

保存权益配置请求：

```json
{
  "benefitNo": "BENEFIT_L1_DINING",
  "levelCode": "L1",
  "benefitType": "DINING",
  "benefitTitle": "美食特权",
  "benefitSummary": "园内餐厅及小食店铺消费享 9.5 折",
  "iconUrl": "",
  "highlightText": "9.5折",
  "sortOrder": 90,
  "status": "ENABLED",
  "startAt": null,
  "endAt": null,
  "description": "部分餐厅不享受权益：竹间日本料理餐厅、风铃餐厅",
  "updatedBy": "admin"
}
```

`benefitType` 当前支持：

```text
SHOPPING, DINING, BIRTHDAY, ACTIVITY, SERVICE
```

### 3.3 P1 功能配置

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/crm/p1/items?itemType=COUPON` | 查询后台全量 P1 配置 |
| `GET` | `/api/admin-config/crm/p1/items/active?itemType=COUPON` | 查询启用且在有效期内的配置 |
| `GET` | `/api/admin-config/crm/p1/items/{itemNo}` | 查询单个配置 |
| `POST` | `/api/admin-config/crm/p1/items` | 新增或更新配置 |
| `DELETE` | `/api/admin-config/crm/p1/items/{itemNo}` | 软删除配置 |

`itemType` 当前支持：

```text
MALL, COUPON, EXCHANGE, HOTEL, SERVICE
```

保存配置请求：

```json
{
  "itemNo": "COUPON_NEW_USER",
  "itemType": "COUPON",
  "itemName": "新人礼券包",
  "subtitle": "注册会员可领取测试券包",
  "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
  "linkType": "PAGE",
  "linkTarget": "/pages/coupon/index",
  "priceCent": 0,
  "originalPriceCent": 0,
  "pointsCost": null,
  "stockTotal": 9999,
  "stockAvailable": 9999,
  "badgeText": "可领取",
  "tagText": "新人专享",
  "sortOrder": 100,
  "status": "ENABLED",
  "extraPayload": "{\"couponType\":\"PACKAGE\",\"buttonText\":\"立即领取\"}",
  "description": "领券中心默认测试券包",
  "updatedBy": "admin"
}
```

## 4. 内部 member-service 接口

BFF 调用，不建议前端直接访问。

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `POST` | `/api/member/crm/profile` | 按当前小程序身份查询或首次创建会员档案 |
| `POST` | `/api/member/crm/profile/save` | 保存会员资料 |
| `POST` | `/api/member/crm/center` | 查询会员中心聚合数据 |
| `POST` | `/api/member/crm/addresses` | 查询会员地址列表 |
| `POST` | `/api/member/crm/addresses/save` | 新增或编辑会员地址 |
| `POST` | `/api/member/crm/addresses/delete` | 删除会员地址 |
| `POST` | `/api/member/crm/addresses/default` | 设置默认地址 |
| `POST` | `/api/member/crm/member-code` | 查询会员码 |
| `POST` | `/api/member/crm/legacy-bind` | 老会员绑定 |

内部身份参数：

```json
{
  "platform": "WECHAT",
  "appId": "wx72b9e08ce45d3e79",
  "externalUserId": "openid_xxx"
}
```

## 5. 数据表和 SQL

| 表 | 说明 |
| --- | --- |
| `crm_member_level_rule` | 会员等级规则，含成长值门槛 |
| `crm_member_profile` | 会员档案 |
| `crm_member_benefit` | 会员权益配置 |
| `crm_member_address` | 会员地址 |
| `crm_member_stat` | 会员轻量统计，收藏数、优惠券数、分销收益 |
| `crm_legacy_member_bind` | 老会员绑定关系 |
| `crm_p1_config_item` | P1 功能配置，商城、领券、兑换、酒店、服务入口 |

SQL 存档：

```text
release-records/uploads/2026-05-28-crm-module/crm-member-module.sql
```

Flyway migration：

```text
hellokitty-park-admin-config-service/src/main/resources/db/migration/V3__create_crm_member_tables.sql
```

## 6. Redis Key

| Key | 说明 |
| --- | --- |
| `hellokitty:crm:member:profile:{platform}:{appId}:{externalUserId}` | 会员资料缓存 |
| `hellokitty:crm:member:addresses:{memberNo}` | 会员地址列表缓存 |
| `hellokitty:crm:member:code:{memberNo}` | 会员码缓存 |
| `hellokitty:crm:member:legacy-bind:{memberNo}` | 老会员绑定缓存 |
| `hellokitty:crm:level:list:ACTIVE` | 启用等级列表缓存 |
| `hellokitty:crm:level:list:ALL` | 后台等级全量列表缓存 |
| `hellokitty:crm:level:item:{levelCode}` | 单个等级缓存 |
| `hellokitty:crm:benefit:list:ACTIVE:{levelCode}` | 当前等级启用权益列表缓存 |
| `hellokitty:crm:benefit:list:ALL:{levelCode}` | 后台权益全量列表缓存 |
| `hellokitty:crm:benefit:item:{benefitNo}` | 单个权益缓存 |
| `hellokitty:crm:p1:config:list:ACTIVE:{itemType}` | 启用 P1 配置列表缓存 |
| `hellokitty:crm:p1:config:list:ALL:{itemType}` | 后台 P1 全量配置列表缓存 |
| `hellokitty:crm:p1:config:item:{itemNo}` | 单个 P1 配置缓存 |
