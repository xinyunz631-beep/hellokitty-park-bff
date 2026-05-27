# 2026-05-27 购票模块发布记录

本次变更围绕“购票模块”补齐了代码边界、接口文档、SQL 和发布归档。

## 1. 模块职责

| 模块 | 职责 |
| --- | --- |
| `menu-service` | 购票列表、票种详情 |
| `admin-config-service` | CMS 资源位配置、后台发布和查询 |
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

### 3.2 后台配置接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/cms/resources` | 查询 CMS 资源位全量列表 |
| `GET` | `/api/admin-config/cms/resources/active` | 查询 CMS 资源位前台可见列表 |
| `GET` | `/api/admin-config/cms/resources/{slotCode}` | 查询单个 CMS 资源位 |
| `POST` | `/api/admin-config/cms/resources` | 新增或更新 CMS 资源位 |
| `DELETE` | `/api/admin-config/cms/resources/{slotCode}` | 删除 CMS 资源位 |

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
| `hellokitty:purchase:menu:item:{menuNo}` | 单个购票项缓存 |
| `hellokitty:purchase:cms:list:ACTIVE:{sceneType}:{pageCode}` | CMS 前台可见列表缓存 |
| `hellokitty:purchase:cms:list:ALL:{sceneType}:{pageCode}` | CMS 后台全量列表缓存 |
| `hellokitty:purchase:cms:item:{slotCode}` | 单个 CMS 资源位缓存 |

## 6. SQL 存档

| 文件 | 用途 |
| --- | --- |
| `release-records/uploads/2026-05-27-purchase-module/menu_purchase_item.sql` | 购票列表表结构和种子数据 |
| `release-records/uploads/2026-05-27-purchase-module/admin_cms_resource_slot.sql` | CMS 资源位表结构和种子数据 |

## 7. 测试入口

| 类型 | 地址 |
| --- | --- |
| BFF 公网入口 | `https://hellokitty-uat.yoursite.xin` |
| 购票列表 | `https://hellokitty-uat.yoursite.xin/api/bff/purchase/menus` |
| 购票资源位 | `https://hellokitty-uat.yoursite.xin/api/bff/purchase/resources` |

## 8. 归档要求

以后每次涉及接口、SQL、资源位、发布记录的变更，都要继续追加到：

- `release-records/upload-log.md`
- `release-records/commit-log.md`
- `release-records/uploads/YYYY-MM-DD-主题/`

