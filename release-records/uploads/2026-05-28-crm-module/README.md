# 2026-05-28 CRM 会员中心模块交付包

本目录存放 CRM 会员中心本次交付的接口文档和 SQL 存档。

| 文件 | 说明 |
| --- | --- |
| `crm-module-api.md` | 小程序 BFF 接口、后台配置接口、内部 member-service 接口说明 |
| `crm-member-module.sql` | CRM 会员等级、会员档案、会员权益、会员地址、会员统计表结构和默认数据 |

本次模块边界：

| 模块 | 职责 |
| --- | --- |
| `member-service` | 会员档案、会员中心聚合、等级规则读取、权益读取、地址读取 |
| `admin-config-service` | CRM 等级规则和会员权益后台配置 |
| `bff-service` | 小程序会员中心接口聚合、登录态透传 |

查询接口统一遵守 Redis -> PostgreSQL -> 回填 Redis。写接口完成后必须清理对应 Redis 缓存。
