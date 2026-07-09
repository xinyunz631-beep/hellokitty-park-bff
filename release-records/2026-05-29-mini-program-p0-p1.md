# 2026-05-29 小程序 P0/P1 接口巡检和 P0 补齐记录

## 1. 本次目标

基于小程序页面巡检，按 P0/P1 拆分接口缺口，并补齐影响当前页面闭环的 CRM 能力。

## 2. 本次已交付

| 类型 | 内容 |
| --- | --- |
| P0 接口 | 地址新增/编辑、删除、默认地址、会员码、老会员绑定 |
| P1 接口 | 商城、领券、兑换、酒店、服务工具配置查询和后台配置 |
| P0 SQL | 新增 `crm_legacy_member_bind` 老会员绑定表 |
| P1 SQL | 新增 `crm_p1_config_item` P1 功能配置表 |
| 文档 | 更新 P0/P1 接口补齐记录和 CRM 接口文档 |
| 缓存 | 查询走 Redis -> PostgreSQL -> 回填 Redis；写接口清理相关缓存 |

## 3. 不纳入范围

分销模块已按要求剔除，本次不规划也不实现分销收益、提现、推广客户、分享收益。

## 4. 文件清单

| 文件 | 说明 |
| --- | --- |
| `release-records/uploads/2026-05-29-mini-program-p0-p1/mini-program-p0-p1-api-plan.md` | 小程序 P0/P1 接口计划 |
| `release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p0-extension.sql` | 测试环境手工 SQL |
| `release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p1-config-item.sql` | P1 功能配置表 SQL |
| `hellokitty-park-admin-config-service/src/main/resources/db/migration/V4__extend_crm_member_bind.sql` | Flyway 迁移 |
| `hellokitty-park-admin-config-service/src/main/resources/db/migration/V5__create_crm_p1_config_item.sql` | Flyway 迁移 |

## 5. 测试环境 SQL

已执行：

```bash
release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p0-extension.sql
```

执行后验证结果：

```sql
SELECT COUNT(*)
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name = 'crm_legacy_member_bind';
-- 1
```

已执行：

```bash
release-records/uploads/2026-05-29-mini-program-p0-p1/crm-p1-config-item.sql
```

执行后验证：

```sql
SELECT COUNT(*)
FROM information_schema.tables
WHERE table_schema = 'public'
  AND table_name = 'crm_p1_config_item';
-- 1
```

默认测试数据：

```text
COUPON=2
EXCHANGE=2
HOTEL=1
MALL=1
SERVICE=5
```

## 6. UAT 发布验证

代码提交：

```text
027908e feat(crm): 补齐小程序 P0/P1 接口
```

Jenkins 发布：

| 项目 | 结果 |
| --- | --- |
| Job | `hellokitty-park-deploy` |
| Build | `#8` |
| 分支 | `uat` |
| 模块 | `member`、`admin-config`、`bff` |
| 结果 | `SUCCESS` |

部署后验证：

```text
GET https://hellokitty-uat.yoursite.xin/bff/actuator/health
HTTP 200
{"groups":["liveness","readiness"],"status":"UP"}
```

```text
GET http://47.99.149.184:8086/api/admin-config/crm/p1/items/active?itemType=MALL
HTTP 200
data[0].itemNo = MALL_OFFICIAL
```
