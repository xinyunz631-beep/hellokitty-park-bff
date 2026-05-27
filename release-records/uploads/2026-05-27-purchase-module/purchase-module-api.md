# 购票模块接口说明

本文档给小程序前端和后台控制台使用，所有查询类接口遵守 Redis -> PostgreSQL -> 回填 Redis 的规则。

## 1. 公网测试入口

```text
https://hellokitty-uat.yoursite.xin
```

如服务器 Nginx 使用 `/bff` 前缀，也可访问：

```text
https://hellokitty-uat.yoursite.xin/bff
```

## 2. 小程序前端接口

购票列表和 CMS 资源位属于页面展示数据，BFF 已配置为免登录 GET 接口。

### 2.1 查询购票列表

```http
GET /api/bff/purchase/menus?sceneType=TICKET
```

返回 `data` 为购票卡片列表：

```json
{
  "success": true,
  "code": "SUCCESS",
  "message": "ok",
  "data": [
    {
      "menuNo": "MENU_TICKET_ADULT_1DAY",
      "sceneType": "TICKET",
      "menuName": "单日成人票",
      "subtitle": "一票畅玩 HelloKitty 乐园",
      "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
      "linkType": "PAGE",
      "linkTarget": "/pages/ticket/detail?menuNo=MENU_TICKET_ADULT_1DAY",
      "priceCent": 9800,
      "originalPriceCent": 12800,
      "badgeText": "早鸟",
      "sortOrder": 100,
      "status": "ENABLED",
      "holidayAvailable": true
    }
  ]
}
```

### 2.2 查询购票详情

```http
GET /api/bff/purchase/menus/{menuNo}
```

示例：

```text
GET /api/bff/purchase/menus/MENU_TICKET_ADULT_1DAY
```

### 2.3 查询 CMS 资源位

```http
GET /api/bff/cms/resources?sceneType=TICKET&pageCode=PURCHASE_HOME
```

该接口是小程序 CMS 图片位主入口，只返回启用且在有效期内的资源位。

### 2.4 查询单个 CMS 资源位

```http
GET /api/bff/cms/resources/{slotCode}
```

示例：

```text
GET /api/bff/cms/resources/PURCHASE_BANNER_01
```

## 3. 后台控制台接口

后台控制台直接调用 `admin-config-service` 暴露的配置接口。

### 3.1 CMS 资源位配置

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/cms/resources?sceneType=TICKET&pageCode=PURCHASE_HOME` | 查询后台 CMS 全量配置 |
| `GET` | `/api/admin-config/cms/resources/active?sceneType=TICKET&pageCode=PURCHASE_HOME` | 查询前台可见 CMS 配置 |
| `GET` | `/api/admin-config/cms/resources/{slotCode}` | 查询单个 CMS 配置 |
| `POST` | `/api/admin-config/cms/resources` | 新增或更新 CMS 配置 |
| `DELETE` | `/api/admin-config/cms/resources/{slotCode}` | 软删除 CMS 配置 |

保存 CMS 配置请求示例：

```json
{
  "slotNo": "CMS_PURCHASE_BANNER_01",
  "sceneType": "TICKET",
  "pageCode": "PURCHASE_HOME",
  "slotCode": "PURCHASE_BANNER_01",
  "slotName": "购票页首屏 Banner",
  "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
  "mobileImageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
  "linkType": "PAGE",
  "linkTarget": "/pages/ticket/index",
  "sortOrder": 100,
  "status": "ENABLED",
  "holidayAvailable": true,
  "description": "购票页首屏资源位",
  "updatedBy": "admin"
}
```

### 3.2 购买列表配置

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/purchase/menus?sceneType=TICKET` | 查询后台购买列表全量配置 |
| `GET` | `/api/admin-config/purchase/menus/{menuNo}` | 查询单个购买列表配置 |
| `POST` | `/api/admin-config/purchase/menus` | 新增或更新购买列表配置 |
| `DELETE` | `/api/admin-config/purchase/menus/{menuNo}` | 软删除购买列表配置 |

保存购买列表配置请求示例：

```json
{
  "menuNo": "MENU_TICKET_ADULT_1DAY",
  "sceneType": "TICKET",
  "menuName": "单日成人票",
  "subtitle": "一票畅玩 HelloKitty 乐园",
  "imageUrl": "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg",
  "linkType": "PAGE",
  "linkTarget": "/pages/ticket/detail?menuNo=MENU_TICKET_ADULT_1DAY",
  "priceCent": 9800,
  "originalPriceCent": 12800,
  "badgeText": "早鸟",
  "sortOrder": 100,
  "status": "ENABLED",
  "holidayAvailable": true,
  "description": "测试环境购票列表默认票种",
  "updatedBy": "admin"
}
```

## 4. 数据表和 SQL

| 表 | SQL 文件 |
| --- | --- |
| `menu_purchase_item` | `release-records/uploads/2026-05-27-purchase-module/menu_purchase_item.sql` |
| `admin_cms_resource_slot` | `release-records/uploads/2026-05-27-purchase-module/admin_cms_resource_slot.sql` |

## 5. Redis Key

| Key | 说明 |
| --- | --- |
| `hellokitty:purchase:menu:list:{sceneType}` | 小程序购票列表缓存 |
| `hellokitty:purchase:menu:item:{menuNo}` | 小程序购票详情缓存 |
| `hellokitty:purchase:menu:list:ALL:{sceneType}` | 后台购买列表全量缓存 |
| `hellokitty:purchase:menu:config:item:{menuNo}` | 后台购买列表详情缓存 |
| `hellokitty:purchase:cms:list:ACTIVE:{sceneType}:{pageCode}` | 小程序 CMS 可见列表缓存 |
| `hellokitty:purchase:cms:list:ALL:{sceneType}:{pageCode}` | 后台 CMS 全量列表缓存 |
| `hellokitty:purchase:cms:item:{slotCode}` | CMS 资源位详情缓存 |
