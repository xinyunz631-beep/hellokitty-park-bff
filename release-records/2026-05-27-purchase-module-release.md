# 2026-05-27 购票模块发布记录

本次变更围绕“购票模块”补齐了代码边界、接口文档、SQL 和发布归档。

## 1. 模块职责

| 模块 | 职责 |
| --- | --- |
| `menu-service` | 小程序购票列表、票种详情 |
| `admin-config-service` | CMS 资源位配置、后台购买列表配置、后台发布和查询 |
| `bff-service` | 小程序前端聚合入口 |

## 2. 编码原则

本次开始强制执行：

1. 查询接口统一遵守 Redis -> PostgreSQL 的顺序。
2. 查询结果必须回填 Redis。
3. 写接口完成后必须刷新相关 Redis 缓存。
4. `menu-service` 只管购票列表，不直接承载 CMS 配置。
5. `admin-config-service` 只管后台配置，不直接暴露数据库。
6. 小程序前端统一走 BFF，后台配置类接口直接走 `admin-config-service`。

详细规则见：[docs/coding-standards.md](../docs/coding-standards.md)。

## 3. 对外接口

### 3.1 小程序前端接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/bff/purchase/menus` | 查询购票列表 |
| `GET` | `/api/bff/purchase/menus/{menuNo}` | 查询购票详情 |
| `GET` | `/api/bff/purchase/resources` | 查询购票页 CMS 资源位 |
| `GET` | `/api/bff/cms/resources` | 查询小程序 CMS 资源位 |
| `GET` | `/api/bff/cms/resources/{slotCode}` | 查询小程序单个 CMS 资源位 |

### 3.2 后台配置接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/cms/resources` | 查询 CMS 资源位全量列表 |
| `GET` | `/api/admin-config/cms/resources/active` | 查询 CMS 资源位前台可见列表 |
| `GET` | `/api/admin-config/cms/resources/{slotCode}` | 查询单个 CMS 资源位 |
| `POST` | `/api/admin-config/cms/resources` | 新增或更新 CMS 资源位 |
| `DELETE` | `/api/admin-config/cms/resources/{slotCode}` | 删除 CMS 资源位 |
| `GET` | `/api/admin-config/purchase/menus` | 查询控制台购票列表配置 |
| `GET` | `/api/admin-config/purchase/menus/{menuNo}` | 查询控制台购票配置详情 |
| `POST` | `/api/admin-config/purchase/menus` | 新增或更新控制台购票配置 |
| `DELETE` | `/api/admin-config/purchase/menus/{menuNo}` | 删除控制台购票配置 |

### 3.3 内部菜单接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/menu/purchase/list` | Redis 先查，未命中再查数据库 |
| `GET` | `/api/menu/purchase/{menuNo}` | Redis 先查，未命中再查数据库 |

## 4. 数据表

| 表 | 说明 |
| --- | --- |
| `menu_purchase_item` | 购票列表配置表 |
| `admin_cms_resource_slot` | CMS 资源位配置表 |

## 5. Redis Key

| Key | 说明 |
| --- | --- |
| `hellokitty:purchase:menu:list:{sceneType}` | 购票列表缓存 |
| `hellokitty:purchase:menu:list:ALL:{sceneType}` | 后台购票列表全量配置缓存 |
| `hellokitty:purchase:menu:item:{menuNo}` | 单个购票项缓存 |
| `hellokitty:purchase:menu:config:item:{menuNo}` | 后台单个购票配置缓存 |
| `hellokitty:purchase:cms:list:ACTIVE:{sceneType}:{pageCode}` | CMS 前台可见列表缓存 |
| `hellokitty:purchase:cms:list:ALL:{sceneType}:{pageCode}` | CMS 后台全量列表缓存 |
| `hellokitty:purchase:cms:item:{slotCode}` | 单个 CMS 资源位缓存 |

## 6. SQL 存档

| 文件 | 用途 |
| --- | --- |
| `release-records/uploads/2026-05-27-purchase-module/menu_purchase_item.sql` | 购票列表表结构和种子数据 |
| `release-records/uploads/2026-05-27-purchase-module/admin_cms_resource_slot.sql` | CMS 资源位表结构和种子数据 |
| `release-records/uploads/2026-05-27-purchase-module/purchase-module-api.md` | 购票和 CMS 接口调用说明 |

## 7. 测试入口

| 类型 | 地址 |
| --- | --- |
| BFF 公网入口 | `https://hellokitty-uat.yoursite.xin` |
| 购票列表 | `https://hellokitty-uat.yoursite.xin/api/bff/purchase/menus` |
| 购票资源位 | `https://hellokitty-uat.yoursite.xin/api/bff/cms/resources` |

## 8. 测试环境执行结果

2026-05-28 已在测试环境 PostgreSQL `hellokitty_park` 执行本次 SQL：

| 表 | 验证结果 |
| --- | --- |
| `menu_purchase_item` | `3` 条种子数据 |
| `admin_cms_resource_slot` | `3` 条种子数据 |

2026-05-28 已部署测试服务器并验证：

| 服务 | 端口 | 状态 |
| --- | --- | --- |
| `hellokitty-menu` | `8085` | `/actuator/health` 返回 `UP` |
| `hellokitty-admin-config` | `8086` | `/actuator/health` 返回 `UP` |
| `hellokitty-bff` | `8080` | `/actuator/health` 返回 `UP` |

公网验证通过：

```text
GET https://hellokitty-uat.yoursite.xin/api/bff/purchase/menus?sceneType=TICKET
GET https://hellokitty-uat.yoursite.xin/api/bff/cms/resources?sceneType=TICKET&pageCode=PURCHASE_HOME
```

## 9. 归档要求

以后每次涉及接口、SQL、资源位、发布记录的变更，都要继续追加到：

- `release-records/upload-log.md`
- `release-records/commit-log.md`
- `release-records/uploads/YYYY-MM-DD-主题/`
