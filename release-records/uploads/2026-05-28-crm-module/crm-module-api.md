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

## 4. 内部 member-service 接口

BFF 调用，不建议前端直接访问。

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `POST` | `/api/member/crm/profile` | 按当前小程序身份查询或首次创建会员档案 |
| `POST` | `/api/member/crm/profile/save` | 保存会员资料 |
| `POST` | `/api/member/crm/center` | 查询会员中心聚合数据 |
| `POST` | `/api/member/crm/addresses` | 查询会员地址列表 |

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
| `hellokitty:crm:level:list:ACTIVE` | 启用等级列表缓存 |
| `hellokitty:crm:level:list:ALL` | 后台等级全量列表缓存 |
| `hellokitty:crm:level:item:{levelCode}` | 单个等级缓存 |
| `hellokitty:crm:benefit:list:ACTIVE:{levelCode}` | 当前等级启用权益列表缓存 |
| `hellokitty:crm:benefit:list:ALL:{levelCode}` | 后台权益全量列表缓存 |
| `hellokitty:crm:benefit:item:{benefitNo}` | 单个权益缓存 |
