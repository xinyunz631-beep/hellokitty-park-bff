# 编码规范

本项目新增或修改业务查询时，统一遵守以下规则：

## 1. 查询顺序

所有查询接口必须先查 Redis，再查数据库，最后把数据库结果回填 Redis。

- 先读缓存，避免重复打库
- 缓存缺失时再查 PostgreSQL
- 数据库返回后必须回填缓存
- 写接口完成后要同步失效或刷新相关缓存

## 2. 模块边界

- `menu-service` 负责购票列表、票种列表、页面菜单类前台读接口
- `admin-config-service` 负责 CMS 资源位、后台购票列表配置、后台配置、发布类接口
- `member-service` 负责 CRM 会员档案、等级、权益、地址等会员中心业务读写
- `bff-service` 只做聚合和鉴权，不直接访问业务数据库

## 3. 接口分层

- 小程序前端优先调用 `BFF`
- 后台配置类接口直接走 `admin-config-service`
- 内部服务之间通过 HTTP/Feign 调用，不跨模块直接读库

## 4. 发布记录

每次交付都要同时维护：

- `release-records/upload-log.md`
- `release-records/commit-log.md`
- `release-records/uploads/YYYY-MM-DD-主题/`

新的接口文档、SQL、补丁、截图都要归档到 `release-records/uploads/`。

## 5. SQL 管理

- 数据库表定义放到服务自己的 Flyway migration 中
- 对外交付时，再同步一份到 `release-records/uploads/`
- 先交付 SQL，再交付接口文档，再交付代码
