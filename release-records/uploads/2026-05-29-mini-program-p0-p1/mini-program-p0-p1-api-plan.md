# 小程序 P0/P1 接口补齐记录

本文件来自 2026-05-29 小程序页面巡检。已按要求剔除分销模块，不再规划分销收益、提现、推广客户、分享收益等接口。

## 1. 已落地的 P0 缺口

| 页面 | 能力 | 小程序 BFF 接口 | 内部接口 | 缓存策略 |
| --- | --- | --- | --- | --- |
| 我的地址 | 查询地址 | `GET /api/bff/crm/addresses` | `POST /api/member/crm/addresses` | Redis -> PostgreSQL -> 回填 Redis |
| 我的地址 | 新增/编辑地址 | `POST /api/bff/crm/addresses` | `POST /api/member/crm/addresses/save` | 写入 PostgreSQL 后删除地址列表缓存 |
| 我的地址 | 删除地址 | `POST /api/bff/crm/addresses/delete` | `POST /api/member/crm/addresses/delete` | 逻辑删除后删除地址列表缓存 |
| 我的地址 | 设置默认地址 | `POST /api/bff/crm/addresses/default` | `POST /api/member/crm/addresses/default` | 更新后删除地址列表缓存 |
| 中间会员码 | 查询会员码 | `GET /api/bff/crm/member-code` | `POST /api/member/crm/member-code` | Redis -> PostgreSQL -> 回填 Redis |
| 老会员绑定 | 绑定手机号 | `POST /api/bff/crm/legacy-bind` | `POST /api/member/crm/legacy-bind` | 写入绑定表后删除会员码/绑定缓存 |

### 1.1 保存地址

```http
POST /api/bff/crm/addresses
Authorization: Bearer <accessToken>
Content-Type: application/json
```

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

新增时 `addressNo` 可为空；编辑时必须传已有 `addressNo`。

### 1.2 删除地址

```http
POST /api/bff/crm/addresses/delete
```

```json
{
  "addressNo": "ADDR_001"
}
```

### 1.3 设置默认地址

```http
POST /api/bff/crm/addresses/default
```

```json
{
  "addressNo": "ADDR_001"
}
```

### 1.4 查询会员码

```http
GET /api/bff/crm/member-code
```

返回示例：

```json
{
  "memberNo": "MBR_5D2C8A2B6B2C4A8F",
  "qrContent": "HKP_MEMBER:MBR_5D2C8A2B6B2C4A8F",
  "legacyBound": false,
  "legacyMemberNo": null,
  "updatedAt": "2026-05-29T10:00:00+08:00"
}
```

### 1.5 老会员绑定

```http
POST /api/bff/crm/legacy-bind
```

```json
{
  "phone": "13451896732"
}
```

返回示例：

```json
{
  "memberNo": "MBR_5D2C8A2B6B2C4A8F",
  "legacyMemberNo": "LEGACY_13451896732",
  "phone": "13451896732",
  "bound": true,
  "message": "绑定成功",
  "updatedAt": "2026-05-29T10:00:00+08:00"
}
```

## 2. P0 已有能力确认

| 页面 | 现有接口 | 说明 |
| --- | --- | --- |
| 会员中心 | `GET /api/bff/crm/center` | 已返回会员资料、等级规则、当前等级权益 |
| 个人资料 | `GET /api/bff/crm/profile` / `POST /api/bff/crm/profile` | 已支持资料查询和局部更新 |
| 购票列表 | `GET /api/bff/purchase/menus` | 已走 menu-service，底层 Redis 先查 |
| CMS 图片位 | `GET /api/bff/cms/resources` | 已走 admin-config-service，支持页面资源位 |
| 后台 CRM 配置 | `/api/admin-config/crm/levels`、`/api/admin-config/crm/benefits` | 已支持等级和权益配置 |
| 后台 CMS 配置 | `/api/admin-config/cms/resources` | 已支持资源位配置 |
| 后台购票配置 | `/api/admin-config/purchase/menus` | 已支持购票列表配置 |

## 3. 已落地的 P1 能力

P1 采用一个配置表承载商城、领券、兑换、酒店和服务工具入口。配置查询统一 Redis -> PostgreSQL -> 回填 Redis，后台保存/删除后清理相关缓存。

### 3.1 小程序 BFF 接口

| 模块 | 方法 | 地址 | 说明 |
| --- | --- | --- | --- |
| 官方商城 | `GET` | `/api/bff/crm/p1/mall` | 返回官方商城入口配置 |
| 领券中心 | `GET` | `/api/bff/crm/p1/coupons` | 返回领券中心配置列表 |
| 兑换专区 | `GET` | `/api/bff/crm/p1/exchanges` | 返回成长值/K 币兑换配置列表 |
| 酒店服务 | `GET` | `/api/bff/crm/p1/hotels` | 返回酒店入口和房型入口配置 |
| 服务工具 | `GET` | `/api/bff/crm/p1/services` | 返回会员权益、我的地址、老会员绑定、开发票、联系客服等入口 |
| 配置详情 | `GET` | `/api/bff/crm/p1/items/{itemNo}` | 按配置编号查询详情 |

返回模型统一为 `CrmP1ConfigItemView`：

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
  "extraPayload": "{\"couponType\":\"PACKAGE\",\"buttonText\":\"立即领取\"}"
}
```

### 3.2 后台配置接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/crm/p1/items?itemType=COUPON` | 后台查询全量 P1 配置 |
| `GET` | `/api/admin-config/crm/p1/items/active?itemType=COUPON` | 查询启用且在有效期内的配置 |
| `GET` | `/api/admin-config/crm/p1/items/{itemNo}` | 查询单个配置 |
| `POST` | `/api/admin-config/crm/p1/items` | 新增或更新配置 |
| `DELETE` | `/api/admin-config/crm/p1/items/{itemNo}` | 软删除配置 |

保存配置请求：

```json
{
  "itemNo": "HOTEL_HELLOKITTY_ROOM",
  "itemType": "HOTEL",
  "itemName": "Hello Kitty Park 酒店",
  "subtitle": "园区主题房测试入口",
  "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
  "linkType": "PAGE",
  "linkTarget": "/pages/hotel/index",
  "priceCent": 39900,
  "originalPriceCent": 59900,
  "pointsCost": null,
  "stockTotal": 20,
  "stockAvailable": 20,
  "badgeText": "限时",
  "tagText": "主题酒店",
  "sortOrder": 100,
  "status": "ENABLED",
  "extraPayload": "{\"priceUnit\":\"night\",\"buttonText\":\"查看房型\"}",
  "description": "酒店服务默认配置",
  "updatedBy": "admin"
}
```

`itemType` 当前支持：

```text
MALL, COUPON, EXCHANGE, HOTEL, SERVICE
```

### 3.3 P1 SQL

SQL 存档：

```text
release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p1-config-item.sql
```

Flyway migration：

```text
hellokitty-park-admin-config-service/src/main/resources/db/migration/V5__create_crm_p1_config_item.sql
```

## 4. 执行状态

1. P0 已补 CRM 地址写接口、会员码、老会员绑定。
2. P0 SQL 已在测试环境执行 `crm-p0-extension.sql`。
3. P1 已补商城、领券、兑换、酒店、服务工具配置接口。
4. P1 SQL 已归档为 `crm-p1-config-item.sql`，待随本次变更执行到测试环境。
