# 2026-05-28 CRM 会员中心模块发布记录

本次变更围绕小程序“我的/会员权益/个人资料”新增 CRM 会员中心能力，补齐数据库设计、小程序 BFF 接口、后台配置接口、Redis 缓存和 SQL 归档。

## 1. 模块职责

| 模块 | 职责 |
| --- | --- |
| `member-service` | 会员档案、会员中心聚合、等级规则读取、权益读取、地址读取 |
| `admin-config-service` | CRM 会员等级规则、会员权益配置、P1 商城/领券/兑换/酒店/服务工具配置 |
| `bff-service` | 小程序会员中心接口聚合和登录态识别 |

## 2. 编码原则

本次 CRM 模块继续强制执行：

1. 查询接口统一遵守 Redis -> PostgreSQL -> 回填 Redis。
2. 写接口完成后必须清理相关 Redis 缓存。
3. 小程序前端统一走 BFF。
4. 后台配置类接口直接走 `admin-config-service`。
5. BFF 不直接读业务数据库，只通过 Feign 聚合内部服务。

详细规则见：[docs/coding-standards.md](../docs/coding-standards.md)。

## 3. 对外接口

### 3.1 小程序前端接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/bff/crm/center` | 查询会员中心聚合数据 |
| `GET` | `/api/bff/crm/profile` | 查询会员资料 |
| `POST` | `/api/bff/crm/profile` | 保存会员资料 |
| `GET` | `/api/bff/crm/addresses` | 查询我的地址列表 |
| `POST` | `/api/bff/crm/addresses` | 新增或编辑我的地址 |
| `POST` | `/api/bff/crm/addresses/delete` | 删除我的地址 |
| `POST` | `/api/bff/crm/addresses/default` | 设置默认地址 |
| `GET` | `/api/bff/crm/member-code` | 查询会员码 |
| `POST` | `/api/bff/crm/legacy-bind` | 老会员绑定 |
| `GET` | `/api/bff/crm/p1/mall` | 查询官方商城入口 |
| `GET` | `/api/bff/crm/p1/coupons` | 查询领券中心 |
| `GET` | `/api/bff/crm/p1/exchanges` | 查询兑换专区 |
| `GET` | `/api/bff/crm/p1/hotels` | 查询酒店服务 |
| `GET` | `/api/bff/crm/p1/services` | 查询服务工具入口 |
| `GET` | `/api/bff/crm/p1/items/{itemNo}` | 查询 P1 配置详情 |

CRM 小程序接口需要 `Authorization: Bearer <accessToken>`。`POST /api/bff/crm/profile` 还需要现有 BFF 签名头。

### 3.2 后台配置接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `GET` | `/api/admin-config/crm/levels` | 查询会员等级全量配置 |
| `GET` | `/api/admin-config/crm/levels/active` | 查询启用会员等级 |
| `GET` | `/api/admin-config/crm/levels/{levelCode}` | 查询会员等级详情 |
| `POST` | `/api/admin-config/crm/levels` | 新增或更新会员等级 |
| `DELETE` | `/api/admin-config/crm/levels/{levelCode}` | 删除会员等级 |
| `GET` | `/api/admin-config/crm/benefits?levelCode=L1` | 查询会员权益全量配置 |
| `GET` | `/api/admin-config/crm/benefits/active?levelCode=L1` | 查询启用会员权益 |
| `GET` | `/api/admin-config/crm/benefits/{benefitNo}` | 查询会员权益详情 |
| `POST` | `/api/admin-config/crm/benefits` | 新增或更新会员权益 |
| `DELETE` | `/api/admin-config/crm/benefits/{benefitNo}` | 删除会员权益 |
| `GET` | `/api/admin-config/crm/p1/items?itemType=COUPON` | 查询 P1 全量配置 |
| `GET` | `/api/admin-config/crm/p1/items/active?itemType=COUPON` | 查询启用 P1 配置 |
| `GET` | `/api/admin-config/crm/p1/items/{itemNo}` | 查询 P1 配置详情 |
| `POST` | `/api/admin-config/crm/p1/items` | 新增或更新 P1 配置 |
| `DELETE` | `/api/admin-config/crm/p1/items/{itemNo}` | 删除 P1 配置 |

### 3.3 内部会员接口

| 方法 | 地址 | 说明 |
| --- | --- | --- |
| `POST` | `/api/member/crm/profile` | 查询或创建会员档案 |
| `POST` | `/api/member/crm/profile/save` | 保存会员资料 |
| `POST` | `/api/member/crm/center` | 查询会员中心聚合数据 |
| `POST` | `/api/member/crm/addresses` | 查询会员地址列表 |

## 4. 数据表

| 表 | 说明 |
| --- | --- |
| `crm_member_level_rule` | 会员等级规则，包含成长值门槛 |
| `crm_member_profile` | 会员档案 |
| `crm_member_benefit` | 会员权益配置 |
| `crm_member_address` | 会员地址 |
| `crm_member_stat` | 会员中心轻量统计 |
| `crm_legacy_member_bind` | 老会员绑定关系 |
| `crm_p1_config_item` | P1 功能配置，商城、领券、兑换、酒店、服务工具入口 |

## 5. Redis Key

| Key | 说明 |
| --- | --- |
| `hellokitty:crm:member:profile:{platform}:{appId}:{externalUserId}` | 会员资料缓存 |
| `hellokitty:crm:member:addresses:{memberNo}` | 会员地址缓存 |
| `hellokitty:crm:member:code:{memberNo}` | 会员码缓存 |
| `hellokitty:crm:member:legacy-bind:{memberNo}` | 老会员绑定缓存 |
| `hellokitty:crm:level:list:ACTIVE` | 启用等级列表缓存 |
| `hellokitty:crm:level:list:ALL` | 后台等级全量列表缓存 |
| `hellokitty:crm:level:item:{levelCode}` | 单个等级缓存 |
| `hellokitty:crm:benefit:list:ACTIVE:{levelCode}` | 启用权益列表缓存 |
| `hellokitty:crm:benefit:list:ALL:{levelCode}` | 后台权益全量列表缓存 |
| `hellokitty:crm:benefit:item:{benefitNo}` | 单个权益缓存 |
| `hellokitty:crm:p1:config:list:ACTIVE:{itemType}` | 启用 P1 配置列表缓存 |
| `hellokitty:crm:p1:config:list:ALL:{itemType}` | 后台 P1 全量配置列表缓存 |
| `hellokitty:crm:p1:config:item:{itemNo}` | 单个 P1 配置缓存 |

## 6. SQL 存档

| 文件 | 用途 |
| --- | --- |
| `release-records/uploads/2026-05-28-crm-module/crm-member-module.sql` | CRM 会员中心表结构和默认等级、权益种子数据 |
| `release-records/uploads/2026-05-28-crm-module/crm-module-api.md` | CRM 小程序和后台接口调用说明 |
| `release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p1-config-item.sql` | P1 功能配置表和默认测试数据 |

## 7. 测试入口

| 类型 | 地址 |
| --- | --- |
| BFF 公网入口 | `https://hellokitty-uat.yoursite.xin/bff` |
| 会员中心 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/center` |
| 会员资料 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/profile` |
| P1 商城 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/p1/mall` |
| P1 领券 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/p1/coupons` |
| P1 兑换 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/p1/exchanges` |
| P1 酒店 | `https://hellokitty-uat.yoursite.xin/bff/api/bff/crm/p1/hotels` |

## 8. 测试环境执行结果

2026-05-28 已在测试环境 PostgreSQL `hellokitty_park` 执行本次 CRM SQL：

| 表 | 验证结果 |
| --- | --- |
| `crm_member_level_rule` | `3` 条默认等级 |
| `crm_member_benefit` | `4` 条 L1 默认权益 |
| `crm_member_profile` | `0` 条，等待小程序登录后首次建档 |
| `crm_member_address` | `0` 条，等待用户维护地址 |
| `crm_member_stat` | `0` 条，等待小程序登录后首次建档 |

2026-05-29 已补充执行 P1 SQL：

| 表 | 验证结果 |
| --- | --- |
| `crm_p1_config_item` | `11` 条默认测试数据，含 `MALL=1`、`COUPON=2`、`EXCHANGE=2`、`HOTEL=1`、`SERVICE=5` |

## 9. 归档要求

以后每次涉及接口、SQL、资源位、发布记录的变更，都要继续追加到：

- `release-records/upload-log.md`
- `release-records/commit-log.md`
- `release-records/uploads/YYYY-MM-DD-主题/`
